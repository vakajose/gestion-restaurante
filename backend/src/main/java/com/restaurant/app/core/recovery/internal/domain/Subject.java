package com.restaurant.app.core.recovery.internal.domain;

import java.time.Instant;
import java.util.UUID;

/** De quién y de qué operación era el proceso que falló. */
public record Subject(
    UUID tenantId,
    UUID branchId,
    UUID referenceId,
    String label,
    String detail,
    Instant occurredAt
) {
}
