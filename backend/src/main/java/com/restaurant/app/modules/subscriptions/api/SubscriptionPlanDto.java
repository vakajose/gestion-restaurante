package com.restaurant.app.modules.subscriptions.api;

import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

public record SubscriptionPlanDto(
    UUID id,
    UUID tenantId,
    String name,
    String description,
    PlanMode planMode,
    Integer durationDays,
    Integer totalSessions,
    BranchScope branchScope,
    UUID defaultBranchId,
    List<UUID> allowedBranchIds,
    String allowedDaysMask,
    LocalTime allowedTimeFrom,
    LocalTime allowedTimeTo,
    Integer maxCheckinsPerDay,
    boolean allowFreeze,
    int maxFreezeDays,
    int selectionPriority,
    boolean isActive,
    List<PlanTriggerDto> triggers,
    Instant createdAt,
    Instant updatedAt
) {
    public SubscriptionPlanDto {
        allowedBranchIds = allowedBranchIds != null ? List.copyOf(allowedBranchIds) : List.of();
        triggers = triggers != null ? List.copyOf(triggers) : List.of();
    }
}
