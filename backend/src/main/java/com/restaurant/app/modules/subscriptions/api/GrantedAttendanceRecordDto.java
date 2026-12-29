package com.restaurant.app.modules.subscriptions.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record GrantedAttendanceRecordDto(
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
    Integer planDurationDays,
    boolean catalogFallbackUsed
) {
    public GrantedAttendanceRecordDto(
        UUID id,
        UUID customerId,
        UUID subscriptionId,
        Instant checkedInAt,
        AccessDecision decision
    ) {
        this(id, customerId, subscriptionId, checkedInAt, decision, null, null, null, null, null, null, null, null, false);
    }
}
