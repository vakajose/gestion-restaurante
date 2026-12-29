package com.restaurant.app.core.lifecycle.api;

import java.util.UUID;

public record LifecycleDependencyDto(
    String entityType,
    UUID entityId,
    String entityName,
    LifecycleDependencySeverity severity,
    String reason,
    String suggestedResolution
) {
}
