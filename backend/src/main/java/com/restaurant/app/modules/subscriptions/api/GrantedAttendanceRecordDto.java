package com.restaurant.app.modules.subscriptions.api;

import java.time.Instant;
import java.util.UUID;

public record GrantedAttendanceRecordDto(
    UUID id,
    UUID customerId,
    UUID subscriptionId,
    Instant checkedInAt,
    AccessDecision decision
) {
}
