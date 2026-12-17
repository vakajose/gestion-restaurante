package com.restaurant.app.modules.scheduling.api;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

public record ShiftTemplateDto(
    UUID id,
    UUID tenantId,
    UUID branchId,
    String branchName,
    UUID disciplineId,
    String disciplineName,
    String disciplineColor,
    DisciplineMode disciplineMode,
    boolean isDefaultOpen,
    UUID spaceId,
    String spaceName,
    UUID defaultStaffId,
    String defaultStaffName,
    String title,
    int daysOfWeekMask,
    List<String> dayLabels,
    LocalTime startTime,
    LocalTime endTime,
    LocalDate effectiveFrom,
    LocalDate effectiveUntil,
    boolean active,
    String notes,
    Instant createdAt,
    Instant updatedAt
) {
}
