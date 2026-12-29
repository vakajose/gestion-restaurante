package com.restaurant.app.modules.subscriptions.api;

import java.time.Instant;
import java.util.UUID;

public record PlanTriggerDto(
    UUID id,
    UUID planId,
    TriggerSource triggerSource,
    UUID catalogItemId,
    CatalogItemKind catalogItemKind,
    int quantityMultiplier,
    boolean isActive,
    Instant createdAt
) {
}
