package com.restaurant.app.core.lifecycle.api;

public record LifecycleResolutionOptionDto(
    LifecycleResolutionStrategy strategy,
    String label,
    String description,
    boolean requiresTargetSelection,
    String targetEntityType
) {
    public LifecycleResolutionOptionDto(
        LifecycleResolutionStrategy strategy,
        String label,
        String description
    ) {
        this(strategy, label, description, false, null);
    }
}
