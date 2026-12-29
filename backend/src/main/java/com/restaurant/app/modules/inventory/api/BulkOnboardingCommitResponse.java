package com.restaurant.app.modules.inventory.api;

import java.util.List;
import java.util.UUID;

public record BulkOnboardingCommitResponse(
    UUID clientBatchId,
    boolean alreadyProcessed,
    int createdItemsCount,
    int createdPackagingsCount,
    int stockInitializedCount,
    UUID batchLoadId,
    List<UUID> createdItemIds
) {
    public BulkOnboardingCommitResponse {
        createdItemIds = createdItemIds != null ? List.copyOf(createdItemIds) : List.of();
    }
}
