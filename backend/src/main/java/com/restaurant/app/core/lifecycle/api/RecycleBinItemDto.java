package com.restaurant.app.core.lifecycle.api;

import java.time.Instant;
import java.util.UUID;

public record RecycleBinItemDto(
    RecycleBinModule module,
    String moduleLabel,
    LifecycleEntityType entityType,
    String entityTypeLabel,
    UUID id,
    String code,
    String name,
    String contextLabel,
    Instant deletedAt,
    UUID deletedBy,
    String deletedByName,
    boolean restorable,
    String restoreConflictReason
) {
    public RecycleBinItemDto withDeletedByName(String resolvedDeletedByName) {
        return new RecycleBinItemDto(
            module,
            moduleLabel,
            entityType,
            entityTypeLabel,
            id,
            code,
            name,
            contextLabel,
            deletedAt,
            deletedBy,
            resolvedDeletedByName,
            restorable,
            restoreConflictReason
        );
    }
}
