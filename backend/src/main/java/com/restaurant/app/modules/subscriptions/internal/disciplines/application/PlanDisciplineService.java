package com.restaurant.app.modules.subscriptions.internal.disciplines.application;

import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.modules.subscriptions.api.AttendanceMomentDto;
import com.restaurant.app.modules.subscriptions.api.ContractDisciplinesApi;
import com.restaurant.app.modules.subscriptions.api.ContractScheduleDto;
import com.restaurant.app.modules.subscriptions.api.DisciplineScheduleMode;
import com.restaurant.app.modules.subscriptions.api.PlanDisciplineDto;
import com.restaurant.app.modules.subscriptions.api.PlanDisciplineRequest;
import com.restaurant.app.modules.subscriptions.internal.disciplines.domain.Allocation;
import com.restaurant.app.modules.subscriptions.internal.disciplines.domain.Habit;
import com.restaurant.app.modules.subscriptions.internal.disciplines.domain.PlanDisciplines;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** Disciplinas de cada plan y horarios habituales de cada contrato. */
@Service
@Transactional
public class PlanDisciplineService implements ContractDisciplinesApi {

    private final PlanDisciplineStore disciplines;
    private final ContractScheduleStore schedules;
    private final ContractLookup contracts;
    private final DisciplineDirectory directory;

    public PlanDisciplineService(
        PlanDisciplineStore disciplines,
        ContractScheduleStore schedules,
        ContractLookup contracts,
        DisciplineDirectory directory
    ) {
        this.disciplines = disciplines;
        this.schedules = schedules;
        this.contracts = contracts;
        this.directory = directory;
    }

    public List<PlanDisciplineDto> replacePlanDisciplines(UUID tenantId, UUID planId, List<PlanDisciplineRequest> requests) {
        PlanScope plan = requirePlan(tenantId, planId);
        List<Allocation> allocations = requests.stream()
            .map(r -> new Allocation(r.disciplineId(), r.spaceId(),
                r.scheduleMode() == DisciplineScheduleMode.REFERENTIAL, r.dailyLimit(), r.revenueWeightPct()))
            .toList();
        PlanDisciplines.requireValid(allocations);
        requireAvailable(tenantId, plan.branchId(), allocations);
        disciplines.replace(tenantId, planId, allocations);
        return planDisciplines(tenantId, List.of(planId)).getOrDefault(planId, List.of());
    }

    @Transactional(readOnly = true)
    public List<PlanDisciplineDto> getPlanDisciplines(UUID tenantId, UUID planId) {
        requirePlan(tenantId, planId);
        return planDisciplines(tenantId, List.of(planId)).getOrDefault(planId, List.of());
    }

    /** Al cambiar el alcance de un plan, sus disciplinas deben seguir disponibles. */
    public void requireStillAvailable(UUID tenantId, UUID planId, UUID planBranch) {
        List<Allocation> current = disciplines.findByPlans(tenantId, List.of(planId)).getOrDefault(planId, List.of());
        if (!current.isEmpty()) {
            requireAvailable(tenantId, planBranch, current);
        }
    }

    public List<ContractScheduleDto> replaceContractSchedules(
        UUID tenantId, UUID subscriptionId, List<ContractScheduleDto> requests, UUID updatedBy
    ) {
        UUID planId = requireContract(tenantId, subscriptionId);
        List<UUID> allowed = disciplines.findByPlans(tenantId, List.of(planId)).getOrDefault(planId, List.of())
            .stream().map(Allocation::disciplineId).toList();
        List<Habit> habits = requests.stream()
            .map(r -> new Habit(r.disciplineId(), r.shiftTemplateId(), r.from(), r.to(), Habit.maskOf(r.daysOfWeek()), r.spaceId()))
            .toList();
        if (habits.stream().anyMatch(h -> !allowed.contains(h.disciplineId()))) {
            throw new ValidationException("El horario solo puede ser de una disciplina incluida en el plan.");
        }
        schedules.replace(tenantId, subscriptionId, habits, updatedBy);
        return contractSchedules(tenantId, List.of(subscriptionId)).getOrDefault(subscriptionId, List.of());
    }

    @Transactional(readOnly = true)
    public List<ContractScheduleDto> getContractSchedules(UUID tenantId, UUID subscriptionId) {
        requireContract(tenantId, subscriptionId);
        return contractSchedules(tenantId, List.of(subscriptionId)).getOrDefault(subscriptionId, List.of());
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, List<PlanDisciplineDto>> planDisciplines(UUID tenantId, Collection<UUID> planIds) {
        return disciplines.findByPlans(tenantId, planIds).entrySet().stream()
            .collect(Collectors.toMap(Map.Entry::getKey, entry -> IntStream.range(0, entry.getValue().size())
                .mapToObj(index -> toDto(entry.getValue().get(index), index + 1))
                .toList()));
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, List<ContractScheduleDto>> contractSchedules(UUID tenantId, Collection<UUID> subscriptionIds) {
        return schedules.findByContracts(tenantId, subscriptionIds).entrySet().stream()
            .collect(Collectors.toMap(Map.Entry::getKey, entry -> entry.getValue().stream()
                .map(h -> new ContractScheduleDto(h.disciplineId(), h.shiftTemplateId(), h.from(), h.to(), h.dayCodes(), h.spaceId()))
                .toList()));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AttendanceMomentDto> findGrantedAttendance(UUID tenantId, UUID attendanceId) {
        return contracts.grantedAttendance(tenantId, attendanceId);
    }

    private static PlanDisciplineDto toDto(Allocation a, int priority) {
        return new PlanDisciplineDto(a.disciplineId(), a.spaceId(),
            a.referential() ? DisciplineScheduleMode.REFERENTIAL : DisciplineScheduleMode.OPEN,
            a.dailyLimit(), priority, a.weightPct());
    }

    private void requireAvailable(UUID tenantId, UUID planBranch, List<Allocation> allocations) {
        Map<UUID, UUID> known = directory.activeDisciplineBranches(tenantId);
        if (allocations.stream().anyMatch(a -> !known.containsKey(a.disciplineId()))) {
            throw new ValidationException("Hay una disciplina que ya no está activa.");
        }
        PlanDisciplines.requireAvailable(planBranch, allocations.stream().map(a -> known.get(a.disciplineId())).toList());
    }

    private PlanScope requirePlan(UUID tenantId, UUID planId) {
        return contracts.plan(tenantId, planId)
            .orElseThrow(() -> new EntityNotFoundException("Plan no encontrado"));
    }

    private UUID requireContract(UUID tenantId, UUID subscriptionId) {
        return contracts.planOfContract(tenantId, subscriptionId)
            .orElseThrow(() -> new EntityNotFoundException("Suscripción no encontrada"));
    }
}
