package com.restaurant.app.modules.scheduling.api;

import java.time.Instant;
import java.util.UUID;

public record ScheduleSpaceDto(
    UUID id,
    UUID tenantId,
    UUID branchId,
    String branchName,
    String name,
    Integer capacity,
    SchedulingStatus status,
    String statusLabel,
    String notes,
    Instant createdAt,
    Instant updatedAt
) {
}
