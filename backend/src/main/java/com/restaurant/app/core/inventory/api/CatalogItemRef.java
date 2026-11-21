package com.restaurant.app.core.inventory.api;

import java.math.BigDecimal;
import java.util.UUID;

public record CatalogItemRef(
    UUID ingredientId,
    UUID inventoryItemId,
    String name,
    String unitOfMeasure,
    BigDecimal minStockAlert
) {
}
