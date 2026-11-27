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
    UUID registeredBy
) {
}
