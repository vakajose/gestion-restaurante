package com.restaurant.app.modules.subscriptions.api;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

public record CreateSubscriptionPlanRequest(
    @NotBlank(message = "El nombre del plan es obligatorio")
    @Size(max = 120)
    String name,

    @Size(max = 2000)
    String description,

    @NotNull(message = "El modo de plan (DURATION o SESSION_PACK) es obligatorio")
    PlanMode planMode,

    @Min(1)
    Integer durationDays,

    @Min(1)
    Integer totalSessions,

    BranchScope branchScope,

    UUID defaultBranchId,

    List<UUID> allowedBranchIds,

    @Size(max = 30)
    String allowedDaysMask,

    LocalTime allowedTimeFrom,

    LocalTime allowedTimeTo,

    @Min(1)
    Integer maxCheckinsPerDay,

    Boolean allowFreeze,

    @Min(0)
    Integer maxFreezeDays,

    Integer selectionPriority
) {
    public CreateSubscriptionPlanRequest {
        allowedBranchIds = allowedBranchIds != null ? List.copyOf(allowedBranchIds) : List.of();
    }
}
