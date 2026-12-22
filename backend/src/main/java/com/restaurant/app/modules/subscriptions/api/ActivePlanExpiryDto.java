package com.restaurant.app.modules.subscriptions.api;

import java.time.LocalDate;
import java.util.UUID;

public record ActivePlanExpiryDto(
    UUID subscriptionId,
    String planName,
    LocalDate endDate,
    long daysRemaining,
    Integer remainingSessions,
    boolean expired
) {
}
