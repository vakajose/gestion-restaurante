package com.restaurant.app.modules.customers.api;

import java.time.Instant;
import java.util.UUID;

public record CustomerCreatedEvent(
    UUID eventId,
    UUID tenantId,
    UUID branchId,
    UUID customerId,
    String fullName,
    Instant createdAt
) {
}
