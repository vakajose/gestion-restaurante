package com.restaurant.app.modules.compensation.api;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record StaffEvaluationSnapshotDto(
    UUID branchId,
    UUID staffMemberId,
    String staffMemberName,
    LocalDate fromDate,
    LocalDate toDate,
    int dedupWindowMinutes,
    String attendanceEnforcementMode,
    String attendanceEnforcementLabel,
    int shiftsCoveredCount,
    BigDecimal hoursWorked,
    int validAttendancesCount,
    int uniqueCustomersCount,
    int rawCheckInsCount,
    boolean hadOverlaps,
    CompensationMode appliedMode,
    String appliedModeLabel,
    BigDecimal suggestedAmount,
    List<ShiftEvaluationLineDto> lines,
    UUID appliedPolicyId,
    String appliedPolicyName,
    CompensationPolicyConfigDto appliedPolicyConfig,
    BigDecimal appliedRateAmount,
    CompensationPeriodUnit appliedPeriodUnit,
    List<StaffPolicyAssignmentDto> activeAssignments,
    LocalDate suggestedNextFromDate,
    boolean hasOverlappingSettlement,
    String overlappingSettlementWarning,
    BigDecimal totalSessionValue,
    List<PlanSessionBreakdownDto> planBreakdown,
    List<ShiftPlanBreakdownDto> shiftPlanBreakdown
) {
    public StaffEvaluationSnapshotDto {
        lines = lines != null ? List.copyOf(lines) : List.of();
        activeAssignments = activeAssignments != null ? List.copyOf(activeAssignments) : List.of();
        planBreakdown = planBreakdown != null ? List.copyOf(planBreakdown) : List.of();
        shiftPlanBreakdown = shiftPlanBreakdown != null ? List.copyOf(shiftPlanBreakdown) : List.of();
        totalSessionValue = totalSessionValue != null ? totalSessionValue : BigDecimal.ZERO;
    }

    public StaffEvaluationSnapshotDto(
        UUID branchId,
        UUID staffMemberId,
        String staffMemberName,
        LocalDate fromDate,
        LocalDate toDate,
        int dedupWindowMinutes,
        String attendanceEnforcementMode,
        String attendanceEnforcementLabel,
        int shiftsCoveredCount,
        BigDecimal hoursWorked,
        int validAttendancesCount,
        int uniqueCustomersCount,
        int rawCheckInsCount,
        boolean hadOverlaps,
        CompensationMode appliedMode,
        String appliedModeLabel,
        BigDecimal suggestedAmount,
        List<ShiftEvaluationLineDto> lines
    ) {
        this(
            branchId, staffMemberId, staffMemberName, fromDate, toDate,
            dedupWindowMinutes, attendanceEnforcementMode, attendanceEnforcementLabel,
            shiftsCoveredCount, hoursWorked, validAttendancesCount, uniqueCustomersCount,
            rawCheckInsCount, hadOverlaps, appliedMode, appliedModeLabel, suggestedAmount, lines,
            null, null, CompensationPolicyConfigDto.empty(), null, null,
            List.of(), null, false, null, BigDecimal.ZERO, List.of(), List.of()
        );
    }
}
