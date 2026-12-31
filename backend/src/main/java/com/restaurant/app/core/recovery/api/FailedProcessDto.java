package com.restaurant.app.core.recovery.api;

import java.time.Instant;
import java.util.UUID;

public record FailedProcessDto(
    UUID id,
    UUID tenantId,
    UUID branchId,
    String process,
    UUID referenceId,
    String label,
    String detail,
    Instant occurredAt,
    Instant failedAt,
    FailedProcessStatus status,
    int retries,
    Instant nextAttemptAt,
    String lastError
) {
}
