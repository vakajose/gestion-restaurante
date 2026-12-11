package com.restaurant.app.core.lifecycle.api;

import java.util.UUID;

public record LifecycleExecutionRequest(
    LifecycleResolutionStrategy resolution,
    UUID targetCategoryId,
    UUID targetIngredientId,
    Boolean applyToLinkedInventory
) {
    public static LifecycleExecutionRequest empty() {
        return new LifecycleExecutionRequest(null, null, null, null);
    }
}
