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
    Instant checkedInAt,
    String decisionLabel,
    String denialReasonLabel
) {
    public CheckInResultDto(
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
        this(
            logId, decision, denialReason, message, customerId, customerName,
            customerPhotoUrl, subscriptionId, planName, daysRemaining,
            remainingSessions, expiringSoon, checkedInAt,
            AccessLabelResolver.decisionLabel(decision),
            AccessLabelResolver.denialReasonLabel(denialReason)
        );
    }
}
