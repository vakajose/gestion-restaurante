package com.restaurant.app.core.lifecycle.api;

import java.util.UUID;

public interface LifecycleDependencyContributor {

    void contributeImpact(
        UUID tenantId,
        LifecycleEntityType entityType,
        UUID entityId,
        LifecycleAction action,
        LifecycleImpactAccumulator accumulator
    );

    default void applyResolution(
        UUID tenantId,
        LifecycleEntityType entityType,
        UUID entityId,
        LifecycleAction action,
        LifecycleExecutionRequest request
    ) {
        // Opcional según módulo
    }
}
