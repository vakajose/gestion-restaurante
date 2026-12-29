package com.restaurant.app.core.inventory.api;

import java.math.BigDecimal;
import java.util.UUID;

public record ConsumptionLine(
    UUID inventoryItemId,
    String itemName,
    BigDecimal quantityPerUnit
) {
}
