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
    List<ShiftEvaluationLineDto> lines
) {
    public StaffEvaluationSnapshotDto {
        lines = lines != null ? List.copyOf(lines) : List.of();
    }
}
