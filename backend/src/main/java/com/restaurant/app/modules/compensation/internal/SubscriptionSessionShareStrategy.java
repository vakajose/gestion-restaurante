package com.restaurant.app.modules.compensation.internal;

import com.restaurant.app.modules.compensation.api.CompensationMode;
import com.restaurant.app.modules.compensation.api.MultiAccessCapMode;
import com.restaurant.app.modules.compensation.internal.domain.DisciplineShare;
import com.restaurant.app.modules.compensation.internal.domain.ShareKey;
import com.restaurant.app.modules.compensation.api.PlanSessionBreakdownDto;
import com.restaurant.app.modules.compensation.api.SessionValuationBasis;
import com.restaurant.app.modules.subscriptions.api.GrantedAttendanceRecordDto;
import com.restaurant.app.modules.subscriptions.api.PlanMode;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Component
class SubscriptionSessionShareStrategy implements CompensationStrategy {

    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final int INTERNAL_SCALE = 6;
    private static final UUID UNKNOWN_PLAN_ID = UUID.fromString("00000000-0000-0000-0000-000000000000");

    @Override
    public CompensationMode supportedMode() {
        return CompensationMode.SUBSCRIPTION_SESSION_SHARE;
    }

    @Override
    public ShiftCalculationResult evaluateShift(ShiftCalculationContext ctx) {
        BigDecimal pct = ctx.policy().rateAmount() != null
            ? ctx.policy().rateAmount().max(BigDecimal.ZERO)
            : BigDecimal.ZERO;
        SessionValuationBasis basis = ctx.policy().config().effectiveSessionValuationBasis();
        Integer workingDaysDivisor = ctx.policy().config().workingDaysDivisor();

        if (ctx.validAttendances().isEmpty()) {
            return new ShiftCalculationResult(
                BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                List.of()
            );
        }

        Map<UUID, PlanAccumulator> accByPlan = new LinkedHashMap<>();
        BigDecimal totalSessionRaw = BigDecimal.ZERO;

        for (GrantedAttendanceRecordDto rec : ctx.validAttendances()) {
            BigDecimal vrs = computeSessionReferenceValue(rec, ctx, basis, workingDaysDivisor);
            totalSessionRaw = totalSessionRaw.add(vrs);

            UUID planKey = rec.planId() != null ? rec.planId() : UNKNOWN_PLAN_ID;
            PlanAccumulator acc = accByPlan.computeIfAbsent(planKey, ignored -> new PlanAccumulator(
                rec.planId(),
                rec.planName() != null ? rec.planName() : "Sin plan identificado",
                formatPlanModeLabel(rec.planMode()),
                rec.subscriptionPaidAmount() == null || rec.subscriptionPaidAmount().compareTo(BigDecimal.ZERO) <= 0
            ));
            acc.record(rec.customerId(), vrs, rec.catalogFallbackUsed());
        }

        BigDecimal totalSessionRounded = totalSessionRaw.setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalCompensation = totalSessionRaw
            .multiply(pct)
            .divide(HUNDRED, 2, RoundingMode.HALF_UP);

        List<PlanSessionBreakdownDto> breakdown = new ArrayList<>(accByPlan.size());
        for (PlanAccumulator acc : accByPlan.values()) {
            breakdown.add(acc.toDto(pct));
        }

        return new ShiftCalculationResult(totalSessionRounded, totalCompensation, breakdown);
    }

    private BigDecimal computeSessionReferenceValue(
        GrantedAttendanceRecordDto rec,
        ShiftCalculationContext ctx,
        SessionValuationBasis basis,
        Integer workingDaysDivisor
    ) {
        DisciplineShare share = shareOf(rec, ctx);
        BigDecimal paid = rec.subscriptionPaidAmount() != null ? rec.subscriptionPaidAmount() : BigDecimal.ZERO;
        if (share != null) {
            paid = paid.multiply(share.weightPct()).divide(HUNDRED, INTERNAL_SCALE, RoundingMode.HALF_UP);
        }
        if (paid.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO.setScale(INTERNAL_SCALE, RoundingMode.HALF_UP);
        }

        if (rec.planMode() == PlanMode.SESSION_PACK) {
            int sessions = rec.subscriptionInitialSessions() != null && rec.subscriptionInitialSessions() > 0
                ? rec.subscriptionInitialSessions()
                : 1;
            return paid.divide(BigDecimal.valueOf(sessions), INTERNAL_SCALE, RoundingMode.HALF_UP);
        }

        // Plan DURATION (ilimitado por tiempo)
        long subTotalDays = resolveSubscriptionTotalDays(rec);
        if (basis == SessionValuationBasis.ASSIGNED_CAPACITY) {
            long divisor = (workingDaysDivisor != null && workingDaysDivisor > 0 && workingDaysDivisor < subTotalDays)
                ? workingDaysDivisor
                : subTotalDays;
            long visitsThatDay = share != null && ctx.policy().config().effectiveMultiAccessCapMode() == MultiAccessCapMode.DAILY_BUDGET_SPLIT
                ? Math.max(1L, share.validByDay().getOrDefault(ctx.shiftDate(), 1L))
                : 1L;
            return paid.divide(BigDecimal.valueOf(divisor * visitsThatDay), INTERNAL_SCALE, RoundingMode.HALF_UP);
        }

        // EFFECTIVE_ATTENDANCES con Prorrateo Determinístico (Opción B)
        long overlapDays = resolveOverlapDays(
            rec.subscriptionStartDate(), rec.subscriptionEndDate(), ctx.periodFrom(), ctx.periodTo(), subTotalDays);
        BigDecimal periodAmount = paid
            .multiply(BigDecimal.valueOf(overlapDays))
            .divide(BigDecimal.valueOf(subTotalDays), INTERNAL_SCALE, RoundingMode.HALF_UP);

        long totalSubValidInPeriod = share != null
            ? Math.max(1L, share.validInPeriod())
            : rec.subscriptionId() != null
                ? Math.max(1L, ctx.globalValidAttendancesBySubscription().getOrDefault(rec.subscriptionId(), 1L))
                : 1L;
        return periodAmount.divide(BigDecimal.valueOf(totalSubValidInPeriod), INTERNAL_SCALE, RoundingMode.HALF_UP);
    }

    private DisciplineShare shareOf(GrantedAttendanceRecordDto rec, ShiftCalculationContext ctx) {
        DisciplineShare share = ctx.shares().get(new ShareKey(rec.subscriptionId(), ctx.disciplineId()));
        return share != null ? share : ctx.shares().get(new ShareKey(rec.subscriptionId(), null));
    }

    private long resolveSubscriptionTotalDays(GrantedAttendanceRecordDto rec) {
        if (rec.subscriptionStartDate() != null
            && rec.subscriptionEndDate() != null
            && !rec.subscriptionEndDate().isBefore(rec.subscriptionStartDate())) {
            return Math.max(1L, ChronoUnit.DAYS.between(rec.subscriptionStartDate(), rec.subscriptionEndDate()) + 1L);
        }
        if (rec.planDurationDays() != null && rec.planDurationDays() > 0) {
            return rec.planDurationDays();
        }
        return 30L;
    }

    private long resolveOverlapDays(
        LocalDate subStart,
        LocalDate subEnd,
        LocalDate evalFrom,
        LocalDate evalTo,
        long fallbackDays
    ) {
        if (subStart == null || subEnd == null || evalFrom == null || evalTo == null) {
            return fallbackDays;
        }
        LocalDate start = subStart.isAfter(evalFrom) ? subStart : evalFrom;
        LocalDate end = subEnd.isBefore(evalTo) ? subEnd : evalTo;
        if (end.isBefore(start)) {
            return fallbackDays;
        }
        return Math.max(1L, ChronoUnit.DAYS.between(start, end) + 1L);
    }

    private String formatPlanModeLabel(PlanMode mode) {
        if (mode == null) {
            return "Plan";
        }
        return mode == PlanMode.SESSION_PACK ? "Paquete de sesiones" : "Por duración";
    }

    private static final class PlanAccumulator {
        private final UUID planId;
        private final String planName;
        private final String planModeLabel;
        private boolean courtesy;
        private boolean catalogFallbackUsed;
        private int validAttendances;
        private final Set<UUID> uniqueCustomers = new HashSet<>();
        private BigDecimal minVrs;
        private BigDecimal maxVrs;
        private BigDecimal totalSessionRaw = BigDecimal.ZERO;

        private PlanAccumulator(UUID planId, String planName, String planModeLabel, boolean initialCourtesy) {
            this.planId = planId;
            this.planName = planName;
            this.planModeLabel = planModeLabel;
            this.courtesy = initialCourtesy;
        }

        private void record(UUID customerId, BigDecimal vrs, boolean fallbackUsed) {
            validAttendances++;
            if (customerId != null) {
                uniqueCustomers.add(customerId);
            }
            if (fallbackUsed) {
                this.catalogFallbackUsed = true;
            }
            if (vrs.compareTo(BigDecimal.ZERO) > 0) {
                this.courtesy = false;
            }
            if (minVrs == null || vrs.compareTo(minVrs) < 0) {
                minVrs = vrs;
            }
            if (maxVrs == null || vrs.compareTo(maxVrs) > 0) {
                maxVrs = vrs;
            }
            totalSessionRaw = totalSessionRaw.add(vrs);
        }

        private PlanSessionBreakdownDto toDto(BigDecimal percentage) {
            BigDecimal roundedTotal = totalSessionRaw.setScale(2, RoundingMode.HALF_UP);
            BigDecimal comp = totalSessionRaw.multiply(percentage).divide(HUNDRED, 2, RoundingMode.HALF_UP);
            return new PlanSessionBreakdownDto(
                planId,
                planName,
                planModeLabel,
                validAttendances,
                uniqueCustomers.size(),
                courtesy,
                catalogFallbackUsed,
                (minVrs != null ? minVrs : BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP),
                (maxVrs != null ? maxVrs : BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP),
                roundedTotal,
                percentage.setScale(2, RoundingMode.HALF_UP),
                comp
            );
        }
    }
}
