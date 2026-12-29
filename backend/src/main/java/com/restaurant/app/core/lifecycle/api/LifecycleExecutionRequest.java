package com.restaurant.app.core.lifecycle.api;

import java.util.List;
import java.util.UUID;

public record LifecycleExecutionRequest(
    LifecycleResolutionStrategy resolution,
    UUID targetCategoryId,
    UUID targetIngredientId,
    Boolean applyToLinkedInventory,
    List<UUID> selectedDependentIds,
    UUID targetRoleId,
    UUID targetTemplateId
) {
    public LifecycleExecutionRequest {
        selectedDependentIds = selectedDependentIds != null ? List.copyOf(selectedDependentIds) : List.of();
    }

    public LifecycleExecutionRequest(
        LifecycleResolutionStrategy resolution,
        UUID targetCategoryId,
        UUID targetIngredientId,
        Boolean applyToLinkedInventory
    ) {
        this(resolution, targetCategoryId, targetIngredientId, applyToLinkedInventory, List.of(), null, null);
    }

    public LifecycleExecutionRequest(
        LifecycleResolutionStrategy resolution,
        UUID targetCategoryId,
        UUID targetIngredientId,
        Boolean applyToLinkedInventory,
        List<UUID> selectedDependentIds
    ) {
        this(resolution, targetCategoryId, targetIngredientId, applyToLinkedInventory, selectedDependentIds, null, null);
    }

    public static LifecycleExecutionRequest empty() {
        return new LifecycleExecutionRequest(null, null, null, null, List.of(), null, null);
    }
}
