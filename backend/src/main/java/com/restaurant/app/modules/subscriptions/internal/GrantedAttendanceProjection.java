package com.restaurant.app.modules.subscriptions.internal;

import com.restaurant.app.modules.subscriptions.api.AccessDecision;
import com.restaurant.app.modules.subscriptions.api.PlanMode;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record GrantedAttendanceProjection(
    UUID id,
    UUID customerId,
    UUID subscriptionId,
    Instant checkedInAt,
    AccessDecision decision,
    UUID planId,
    String planName,
    PlanMode planMode,
    LocalDate subscriptionStartDate,
    LocalDate subscriptionEndDate,
    BigDecimal subscriptionPaidAmount,
    Integer subscriptionInitialSessions,
    Integer planDurationDays
) {
}
