package com.restaurant.app.modules.inventory.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record InventoryItemPackagingDto(
    UUID id,
    UUID tenantId,
    UUID inventoryItemId,
    String name,
    BigDecimal factorToBase,
    String barcode,
    boolean isDefaultPurchase,
    boolean isActive,
    Instant createdAt,
    Instant updatedAt
) {
}
