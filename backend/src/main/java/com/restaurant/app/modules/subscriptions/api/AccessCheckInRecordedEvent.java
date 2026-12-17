package com.restaurant.app.modules.subscriptions.api;

import java.time.Instant;
import java.util.UUID;

public record AccessCheckInRecordedEvent(
    UUID logId,
    UUID tenantId,
    UUID branchId,
    UUID customerId,
    String customerName,
    String customerPhotoUrl,
    CheckInCredentialType credentialType,
    AccessDecision decision,
    String denialReason,
    String planName,
    long daysRemaining,
    Integer remainingSessions,
    Instant checkedInAt,
    String decisionLabel,
    String denialReasonLabel,
    String credentialTypeLabel
) {
    public AccessCheckInRecordedEvent(
        UUID logId,
        UUID tenantId,
        UUID branchId,
        UUID customerId,
        String customerName,
        String customerPhotoUrl,
        CheckInCredentialType credentialType,
        AccessDecision decision,
        String denialReason,
        String planName,
        long daysRemaining,
        Integer remainingSessions,
        Instant checkedInAt
    ) {
        this(
            logId, tenantId, branchId, customerId, customerName, customerPhotoUrl,
            credentialType, decision, denialReason, planName, daysRemaining,
            remainingSessions, checkedInAt,
            AccessLabelResolver.decisionLabel(decision),
            AccessLabelResolver.denialReasonLabel(denialReason),
            AccessLabelResolver.credentialTypeLabel(credentialType)
        );
    }
}
