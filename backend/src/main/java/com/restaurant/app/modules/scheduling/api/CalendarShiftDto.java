package com.restaurant.app.modules.scheduling.api;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

public record CalendarShiftDto(
    String shiftKey,
    UUID templateId,
    UUID occurrenceId,
    UUID branchId,
    String title,
    LocalDate shiftDate,
    LocalTime startTime,
    LocalTime endTime,
    UUID disciplineId,
    String disciplineName,
    String disciplineColor,
    DisciplineMode disciplineMode,
    boolean isDefaultOpen,
    UUID spaceId,
    String spaceName,
    UUID assignedStaffId,
    String assignedStaffName,
    UUID originalStaffId,
    String originalStaffName,
    ShiftCoverageStatus coverageStatus,
    String coverageStatusLabel,
    boolean hasOverlap,
    int overlappingCount,
    List<ShiftOverlapReason> overlapReasons,
    boolean adHoc,
    String notes
) {
}
