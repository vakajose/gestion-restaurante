package com.restaurant.app.modules.subscriptions.api;

import java.time.Instant;
import java.util.UUID;

public record CheckInResultDto(
    UUID logId,
    AccessDecision decision,
    String denialReason,
    String message,
    UUID customerId,
    String customerName,
    String customerPhotoUrl,
    UUID subscriptionId,
    String planName,
    long daysRemaining,
    Integer remainingSessions,
    boolean expiringSoon,
    Instant checkedInAt
) {
}
