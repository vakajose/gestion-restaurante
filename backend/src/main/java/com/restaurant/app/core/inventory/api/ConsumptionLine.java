package com.restaurant.app.core.inventory.api;

import java.math.BigDecimal;
import java.util.UUID;

public record ConsumptionLine(
    UUID inventoryItemId,
    UUID ingredientId,
    UUID dishId,
    String itemName,
    BigDecimal quantityPerUnit
) {
}
