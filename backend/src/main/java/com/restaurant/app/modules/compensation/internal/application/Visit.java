package com.restaurant.app.modules.compensation.internal.application;

import java.time.Instant;
import java.util.UUID;

public record Visit(UUID attendanceId, UUID customerId, UUID subscriptionId, UUID planId, Instant checkedInAt) {
}
