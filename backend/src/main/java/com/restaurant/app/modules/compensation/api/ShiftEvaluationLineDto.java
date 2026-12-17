package com.restaurant.app.modules.compensation.api;

import com.restaurant.app.modules.scheduling.api.DisciplineMode;
import com.restaurant.app.modules.scheduling.api.ShiftCoverageStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

public record ShiftEvaluationLineDto(
    String shiftKey,
    UUID branchId,
    LocalDate shiftDate,
    LocalTime startTime,
    LocalTime endTime,
    String timeRangeLabel,
    UUID disciplineId,
    String disciplineName,
    DisciplineMode disciplineMode,
    boolean defaultOpenDiscipline,
    UUID staffMemberId,
    String staffMemberName,
    ShiftCoverageStatus coverageStatus,
    String coverageStatusLabel,
    BigDecimal hoursWorked,
    int validAttendances,
    int uniqueCustomers,
    int rawCheckIns,
    boolean overlapWarning,
    String overlapNote,
    BigDecimal suggestedAmount
) {
}
