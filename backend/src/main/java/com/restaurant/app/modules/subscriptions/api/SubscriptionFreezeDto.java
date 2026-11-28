package com.restaurant.app.modules.subscriptions.api;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record SubscriptionFreezeDto(
    UUID id,
    UUID subscriptionId,
    LocalDate freezeStartDate,
    LocalDate freezeEndDate,
    int daysExtended,
    String reason,
    UUID createdBy,
    Instant createdAt
) {
}
