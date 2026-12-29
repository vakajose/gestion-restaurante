package com.restaurant.app.modules.subscriptions.api;

import java.time.Instant;
import java.util.UUID;

public record AttendanceLogDto(
    UUID id,
    UUID tenantId,
    UUID branchId,
    UUID customerId,
    String customerName,
    String customerPhotoUrl,
    UUID subscriptionId,
    String planName,
    CheckInCredentialType credentialType,
    String credentialValueMasked,
    AccessDecision decision,
    String denialReason,
    UUID clientEventId,
    Instant checkedInAt,
    UUID registeredBy,
    String decisionLabel,
    String denialReasonLabel,
    String credentialTypeLabel
) {
    public AttendanceLogDto(
        UUID id,
        UUID tenantId,
        UUID branchId,
        UUID customerId,
        String customerName,
        String customerPhotoUrl,
        UUID subscriptionId,
        String planName,
        CheckInCredentialType credentialType,
        String credentialValueMasked,
        AccessDecision decision,
        String denialReason,
        UUID clientEventId,
        Instant checkedInAt,
        UUID registeredBy
    ) {
        this(
            id, tenantId, branchId, customerId, customerName, customerPhotoUrl,
            subscriptionId, planName, credentialType, credentialValueMasked,
            decision, denialReason, clientEventId, checkedInAt, registeredBy,
            AccessLabelResolver.decisionLabel(decision),
            AccessLabelResolver.denialReasonLabel(denialReason),
            AccessLabelResolver.credentialTypeLabel(credentialType)
        );
    }
}
