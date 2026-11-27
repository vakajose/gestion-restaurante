package com.restaurant.app.modules.subscriptions.api;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record CustomerSubscriptionDto(
    UUID id,
    UUID tenantId,
    UUID branchId,
    UUID customerId,
    String customerName,
    String customerDocumentNumber,
    UUID planId,
    String planName,
    PlanMode planMode,
    UUID sourceOrderId,
    UUID sourceOrderItemId,
    SubscriptionStatus status,
    LocalDate startDate,
    LocalDate endDate,
    Integer initialSessions,
    Integer remainingSessions,
    int usedCount,
    long daysRemaining,
    boolean expiringSoon,
    String cancelledReason,
    UUID cancelledBy,
    Instant cancelledAt,
    List<SubscriptionFreezeDto> freezes,
    Instant createdAt,
    Instant updatedAt
) {
    public CustomerSubscriptionDto {
        freezes = freezes != null ? List.copyOf(freezes) : List.of();
    }
}
