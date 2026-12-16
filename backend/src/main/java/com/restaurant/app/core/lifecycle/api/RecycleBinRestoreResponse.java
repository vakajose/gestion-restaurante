package com.restaurant.app.core.lifecycle.api;

import java.util.UUID;

public record RecycleBinRestoreResponse(
    LifecycleEntityType entityType,
    UUID id,
    boolean restored,
    String message
) {
}
