package com.restaurant.app.modules.inventory.api;

import java.math.BigDecimal;
import java.util.UUID;

public record InventoryBatchLoadItemDto(
    UUID id,
    UUID inventoryItemId,
    String itemCode,
    String itemName,
    BigDecimal quantity,
    BigDecimal totalCost,
    BigDecimal unitCost,
    UUID kardexMovementId
) {
}
