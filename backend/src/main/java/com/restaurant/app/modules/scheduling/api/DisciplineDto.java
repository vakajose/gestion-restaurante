package com.restaurant.app.modules.scheduling.api;

import java.time.Instant;
import java.util.UUID;

public record DisciplineDto(
    UUID id,
    UUID tenantId,
    UUID branchId,
    String branchName,
    String name,
    String code,
    String colorHex,
    String icon,
    DisciplineMode disciplineMode,
    String disciplineModeLabel,
    boolean isDefaultOpen,
    SchedulingStatus status,
    String statusLabel,
    String notes,
    Instant createdAt,
    Instant updatedAt
) {
}
