package com.restaurant.app.modules.compensation.internal.application;

import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.common.exception.UnauthorizedOperationException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.modules.compensation.internal.domain.Attribution;
import com.restaurant.app.modules.compensation.internal.domain.AttributionPipeline;
import com.restaurant.app.modules.compensation.internal.domain.AttributionRule;
import com.restaurant.app.modules.compensation.internal.domain.AttributionStep;
import com.restaurant.app.modules.compensation.internal.domain.CheckIn;
import com.restaurant.app.modules.compensation.internal.domain.ClassShift;
import com.restaurant.app.modules.compensation.internal.domain.PaidPeriods;
import com.restaurant.app.modules.compensation.internal.domain.DisciplineShare;
import com.restaurant.app.modules.compensation.internal.domain.DisciplineShares;
import com.restaurant.app.modules.compensation.internal.domain.DisciplineWarnings;
import com.restaurant.app.modules.compensation.internal.domain.HabitualSchedule;
import com.restaurant.app.modules.compensation.internal.domain.PlanDiscipline;
import com.restaurant.app.modules.compensation.internal.domain.ShareKey;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/** Casos de uso de la atribución de ingresos a disciplinas. */
@Service
@Transactional
public class AttributionService {

    private static final int WARNING_DAYS = 14;
    private static final int REVIEW_DAYS = 31;

    private final BranchActivity activity;
    private final ContractSource contracts;
    private final VisitLookup visitLookup;
    private final AttributionRuleStore rules;
    private final OperatorAttributionStore adjustments;
    private final CoachPay coachPay;

    public AttributionService(
        BranchActivity activity,
        ContractSource contracts,
        VisitLookup visitLookup,
        AttributionRuleStore rules,
        OperatorAttributionStore adjustments,
        CoachPay coachPay
    ) {
        this.activity = activity;
        this.contracts = contracts;
        this.visitLookup = visitLookup;
        this.rules = rules;
        this.adjustments = adjustments;
        this.coachPay = coachPay;
    }

    /**
     * @param byVisit solo los ingresos de planes con disciplinas
     * @param shares  reparto de cada contrato entre sus disciplinas
     */
    public record Result(Map<UUID, Attribution> byVisit, Map<ShareKey, DisciplineShare> shares) {
    }

    @Transactional(readOnly = true)
    public Result attribute(UUID tenantId, UUID branchId, List<Visit> visits, List<ClassShift> shifts) {
        Map<UUID, List<PlanDiscipline>> plans = plansOf(tenantId, visits);
        if (plans.isEmpty()) {
            return new Result(Map.of(), Map.of());
        }
        List<CheckIn> checkIns = checkIns(tenantId, branchId, visits, plans);
        Map<UUID, Attribution> attributions = AttributionPipeline.resolve(
            checkIns, shifts, rule(tenantId, branchId), activity.dedupMinutes(tenantId, branchId));
        return new Result(attributions, DisciplineShares.of(checkIns, attributions));
    }

    @Transactional(readOnly = true)
    public List<VisitReview> review(UUID tenantId, UUID branchId, LocalDate from, LocalDate to, Actor actor) {
        if (from.isAfter(to) || ChronoUnit.DAYS.between(from, to) >= REVIEW_DAYS) {
            throw new ValidationException("Consulta un rango de hasta " + REVIEW_DAYS + " días.");
        }
        List<Visit> visits = activity.visits(tenantId, branchId, from, to);
        Map<UUID, Attribution> attributions = attribute(
            tenantId, branchId, visits, activity.workedShifts(tenantId, branchId, from, to)).byVisit();
        Map<UUID, List<PlanDiscipline>> plans = plansOf(tenantId, visits);
        Map<UUID, OperatorAttributionStore.Adjustment> manual = adjustments.find(tenantId, attributions.keySet());
        Map<UUID, String> names = activity.disciplineNames(tenantId);
        AttributionRule rule = rule(tenantId, branchId);
        boolean adjustable = rule.chain().contains(AttributionStep.OPERATOR_OVERRIDE) && mayAdjust(actor, rule);
        Predicate<Visit> paid = alreadyPaid(tenantId, branchId, from, to, plans);
        return visits.stream()
            .filter(visit -> attributions.containsKey(visit.attendanceId()))
            .map(visit -> {
                Attribution attribution = attributions.get(visit.attendanceId());
                OperatorAttributionStore.Adjustment adjustment = manual.get(visit.attendanceId());
                return new VisitReview(
                    visit.attendanceId(), visit.checkedInAt(), visit.customerId(), attribution.source(),
                    attribution.credits().stream().map(Attribution.Credit::disciplineId).toList(),
                    plans.get(visit.planId()).stream()
                        .map(p -> new VisitReview.Option(p.disciplineId(), names.getOrDefault(p.disciplineId(), "Disciplina")))
                        .toList(),
                    adjustment != null ? adjustment.notes() : null,
                    adjustable,
                    paid.test(visit));
            })
            .toList();
    }

    public void adjust(UUID tenantId, UUID attendanceId, List<UUID> disciplineIds, String notes, Actor actor) {
        VisitLookup.Moment moment = visitLookup.find(tenantId, attendanceId)
            .orElseThrow(() -> new EntityNotFoundException("Ingreso no encontrado"));
        AttributionRule rule = rule(tenantId, moment.branchId());
        if (!rule.chain().contains(AttributionStep.OPERATOR_OVERRIDE)) {
            throw new BusinessRuleException("La regla de esta sucursal no admite asignación manual.");
        }
        if (!mayAdjust(actor, rule)) {
            throw new UnauthorizedOperationException("No tienes permiso para ajustar la disciplina de un ingreso.");
        }
        List<UUID> chosen = disciplineIds == null ? List.of() : disciplineIds.stream().distinct().toList();
        LocalDate day = moment.checkedInAt().atZone(activity.zone(moment.branchId())).toLocalDate();
        List<Visit> own = activity.visits(tenantId, moment.branchId(), day, day).stream()
            .filter(visit -> visit.attendanceId().equals(attendanceId))
            .toList();
        Map<UUID, List<PlanDiscipline>> plans = plansOf(tenantId, own);
        if (own.stream().anyMatch(alreadyPaid(tenantId, moment.branchId(), day, day, plans))) {
            throw new BusinessRuleException("Este ingreso ya está en un período pagado y no se puede ajustar.");
        }
        if (!chosen.isEmpty()) {
            List<UUID> allowed = own.stream()
                .flatMap(visit -> plans.getOrDefault(visit.planId(), List.of()).stream())
                .map(PlanDiscipline::disciplineId)
                .toList();
            if (!allowed.containsAll(chosen)) {
                throw new ValidationException("Elige disciplinas incluidas en el plan del socio.");
            }
        }
        adjustments.replace(tenantId, attendanceId, new OperatorAttributionStore.Adjustment(chosen, notes), actor.userId());
    }

    @Transactional(readOnly = true)
    public AttributionRule rule(UUID tenantId, UUID branchId) {
        return rules.find(tenantId, branchId).orElseGet(AttributionRule::defaults);
    }

    public AttributionRule saveRule(UUID tenantId, UUID branchId, AttributionRule rule, UUID updatedBy) {
        activity.zone(branchId);
        rules.save(tenantId, branchId, rule, updatedBy);
        return rule;
    }

    @Transactional(readOnly = true)
    public List<String> warnings(UUID tenantId, UUID branchId, Map<UUID, BigDecimal> weights) {
        LocalDate today = LocalDate.now(activity.zone(branchId));
        Map<UUID, Set<UUID>> coaches = activity.coachesByDiscipline(tenantId, branchId, today, today.plusDays(WARNING_DAYS - 1L));
        Set<UUID> staff = coaches.values().stream().flatMap(Set::stream).collect(Collectors.toSet());
        return DisciplineWarnings.of(
            weights, activity.disciplineNames(tenantId), coaches, coachPay.paidBySessionValue(tenantId, staff));
    }

    /** Un ingreso está pagado si algún colaborador de las disciplinas del plan cobró ese día. */
    private Predicate<Visit> alreadyPaid(
        UUID tenantId, UUID branchId, LocalDate from, LocalDate to, Map<UUID, List<PlanDiscipline>> plans
    ) {
        PaidPeriods paid = coachPay.paidPeriods(tenantId, branchId, from, to);
        ZoneId zone = activity.zone(branchId);
        Map<LocalDate, Map<UUID, Set<UUID>>> coaches = new HashMap<>();
        return visit -> {
            LocalDate day = visit.checkedInAt().atZone(zone).toLocalDate();
            if (!paid.anyOn(day)) {
                return false;
            }
            Map<UUID, Set<UUID>> ofDay = coaches.computeIfAbsent(
                day, d -> activity.coachesByDiscipline(tenantId, branchId, d, d));
            List<UUID> staff = plans.getOrDefault(visit.planId(), List.of()).stream()
                .flatMap(plan -> ofDay.getOrDefault(plan.disciplineId(), Set.of()).stream())
                .toList();
            return paid.covers(staff, day);
        };
    }

    /** Doble control: el permiso y, fuera de administración, que la regla de la sucursal lo admita. */
    private static boolean mayAdjust(Actor actor, AttributionRule rule) {
        return actor.admin() || (actor.permitted() && rule.allowCashier());
    }

    private Map<UUID, List<PlanDiscipline>> plansOf(UUID tenantId, Collection<Visit> visits) {
        Set<UUID> planIds = visits.stream().map(Visit::planId).filter(Objects::nonNull).collect(Collectors.toSet());
        return planIds.isEmpty() ? Map.of() : contracts.planDisciplines(tenantId, planIds);
    }

    private List<CheckIn> checkIns(UUID tenantId, UUID branchId, List<Visit> visits, Map<UUID, List<PlanDiscipline>> plans) {
        ZoneId zone = activity.zone(branchId);
        Map<UUID, List<HabitualSchedule>> habits = contracts.habits(tenantId,
            visits.stream().map(Visit::subscriptionId).filter(Objects::nonNull).collect(Collectors.toSet()));
        Map<UUID, OperatorAttributionStore.Adjustment> manual = adjustments.find(
            tenantId, visits.stream().map(Visit::attendanceId).toList());
        return visits.stream()
            .map(visit -> {
                List<PlanDiscipline> plan = plans.getOrDefault(visit.planId(), List.of());
                OperatorAttributionStore.Adjustment adjustment = manual.get(visit.attendanceId());
                List<UUID> chosen = adjustment == null ? List.of() : adjustment.disciplineIds().stream()
                    .filter(id -> plan.stream().anyMatch(p -> p.disciplineId().equals(id)))
                    .toList();
                return new CheckIn(
                    visit.attendanceId(), visit.customerId(), visit.subscriptionId(), visit.checkedInAt(),
                    visit.checkedInAt().atZone(zone).toLocalDateTime(), plan,
                    habits.getOrDefault(visit.subscriptionId(), List.of()), chosen);
            })
            .toList();
    }
}
