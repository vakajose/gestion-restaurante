package com.restaurant.app.modules.inventory.api;

import java.time.Instant;
import java.util.UUID;

public record InventoryCategoryDto(
    UUID id,
    UUID tenantId,
    UUID parentId,
    String code,
    String name,
    String materializedPath,
    int depth,
    int sortOrder,
    InventoryItemNature defaultItemNature,
    Boolean defaultTrackLots,
    Boolean defaultTrackExpiration,
    Integer defaultExpiryAlertDays,
    String skuPrefix,
    String accountAssetCode,
    String accountCogsCode,
    String accountExpenseCode,
    boolean isActive,
    InventoryItemNature effectiveItemNature,
    boolean effectiveTrackLots,
    boolean effectiveTrackExpiration,
    int effectiveExpiryAlertDays,
    String effectiveSkuPrefix,
    Instant createdAt,
    Instant updatedAt
) {
}
