package com.restaurant.app.modules.subscriptions.api;

import java.time.Instant;
import java.util.UUID;

public record AccessCredentialDto(
    UUID id,
    UUID customerId,
    AccessCredentialType credentialType,
    String credentialValue,
    String label,
    boolean isActive,
    Instant issuedAt,
    Instant revokedAt
) {
}
