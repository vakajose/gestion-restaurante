package com.restaurant.app.core.lifecycle.api;

import java.time.Instant;
import java.util.UUID;

public record ArchivedEntityDto(
    LifecycleEntityType entityType,
    UUID id,
    String code,
    String name,
    String categoryName,
    Instant deletedAt,
    UUID deletedBy
) {
}
