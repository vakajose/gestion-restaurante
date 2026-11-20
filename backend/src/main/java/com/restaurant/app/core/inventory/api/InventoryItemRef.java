package com.restaurant.app.core.inventory.api;

import java.math.BigDecimal;
import java.util.UUID;

public record InventoryItemRef(
    UUID id,
    String code,
    String name,
    String unit,
    BigDecimal baseUnitCost
) {
}
