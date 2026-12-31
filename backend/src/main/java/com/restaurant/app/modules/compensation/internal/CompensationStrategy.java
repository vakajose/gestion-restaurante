package com.restaurant.app.modules.compensation.internal;

import com.restaurant.app.modules.compensation.internal.domain.DisciplineShare;
import com.restaurant.app.modules.compensation.internal.domain.ShareKey;
import com.restaurant.app.modules.compensation.api.CompensationMode;
import com.restaurant.app.modules.compensation.api.PlanSessionBreakdownDto;
import com.restaurant.app.modules.scheduling.api.DisciplineMode;
import com.restaurant.app.modules.scheduling.api.ShiftCoverageStatus;
import com.restaurant.app.modules.subscriptions.api.GrantedAttendanceRecordDto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

interface CompensationStrategy {

    CompensationMode supportedMode();

    ShiftCalculationResult evaluateShift(ShiftCalculationContext context);

    default BigDecimal evaluatePeriodBase(CompensationPolicySnapshot policy) {
        return BigDecimal.ZERO;
    }

    record ShiftCalculationContext(
        LocalDate periodFrom,
        LocalDate periodTo,
        CompensationPolicySnapshot policy,
        String shiftKey,
        LocalDate shiftDate,
        LocalTime startTime,
        LocalTime endTime,
        BigDecimal hoursWorked,
        UUID disciplineId,
        String disciplineName,
        DisciplineMode disciplineMode,
        ShiftCoverageStatus coverageStatus,
        List<GrantedAttendanceRecordDto> validAttendances,
        Map<UUID, Long> globalValidAttendancesBySubscription,
        Map<ShareKey, DisciplineShare> shares
    ) {
        /** Sin reparto por disciplina: cada contrato se divide entre todos sus ingresos. */
        public ShiftCalculationContext(
            LocalDate periodFrom, LocalDate periodTo, CompensationPolicySnapshot policy, String shiftKey,
            LocalDate shiftDate, LocalTime startTime, LocalTime endTime, BigDecimal hoursWorked, UUID disciplineId,
            String disciplineName, DisciplineMode disciplineMode, ShiftCoverageStatus coverageStatus,
            List<GrantedAttendanceRecordDto> validAttendances, Map<UUID, Long> globalValidAttendancesBySubscription
        ) {
            this(periodFrom, periodTo, policy, shiftKey, shiftDate, startTime, endTime, hoursWorked, disciplineId,
                disciplineName, disciplineMode, coverageStatus, validAttendances, globalValidAttendancesBySubscription, Map.of());
        }

        public ShiftCalculationContext {
            shares = shares != null ? Map.copyOf(shares) : Map.of();
            validAttendances = validAttendances != null ? List.copyOf(validAttendances) : List.of();
            globalValidAttendancesBySubscription = globalValidAttendancesBySubscription != null
                ? Map.copyOf(globalValidAttendancesBySubscription)
                : Map.of();
        }
    }

    record ShiftCalculationResult(
        BigDecimal totalSessionValue,
        BigDecimal compensationAmount,
        List<PlanSessionBreakdownDto> planBreakdown
    ) {
        public ShiftCalculationResult {
            totalSessionValue = totalSessionValue != null ? totalSessionValue : BigDecimal.ZERO;
            compensationAmount = compensationAmount != null ? compensationAmount : BigDecimal.ZERO;
            planBreakdown = planBreakdown != null ? List.copyOf(planBreakdown) : List.of();
        }

        static ShiftCalculationResult simple(BigDecimal amount) {
            return new ShiftCalculationResult(BigDecimal.ZERO, amount, List.of());
        }
    }
}
