package com.restaurant.app.core.lifecycle.api;

import java.util.List;
import java.util.UUID;

public record LifecycleImpactDto(
    LifecycleEntityType entityType,
    UUID entityId,
    String entityName,
    LifecycleAction action,
    boolean canProceed,
    List<LifecycleBlockerDto> blockers,
    List<LifecycleDependencyDto> strictDependents,
    List<LifecycleDependencyDto> compatibleDependents,
    List<String> warnings,
    List<LifecycleResolutionOptionDto> availableResolutions,
    boolean hasLinkedInventory,
    String linkedInventoryName
) {
    public LifecycleImpactDto {
        blockers = blockers != null ? List.copyOf(blockers) : List.of();
        strictDependents = strictDependents != null ? List.copyOf(strictDependents) : List.of();
        compatibleDependents = compatibleDependents != null ? List.copyOf(compatibleDependents) : List.of();
        warnings = warnings != null ? List.copyOf(warnings) : List.of();
        availableResolutions = availableResolutions != null ? List.copyOf(availableResolutions) : List.of();
    }
}
