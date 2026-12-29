package com.restaurant.app.modules.inventory.api;

import java.math.BigDecimal;
import java.util.UUID;

public record InventoryCountLineDto(
    UUID id,
    UUID inventoryItemId,
    String itemCode,
    String itemName,
    String unit,
    UUID lotId,
    String lotCode,
    BigDecimal systemQuantity,
    BigDecimal countedQuantity,
    BigDecimal varianceQuantity,
    BigDecimal unitCostSnapshot,
    BigDecimal varianceValue,
    UUID kardexMovementId,
    String notes
) {
}
