package com.restaurant.app.modules.catalog.api;

import java.math.BigDecimal;
import java.util.UUID;

public record RecipeIngredientDto(
    UUID inventoryItemId,
    String itemCode,
    String itemName,
    String unitOfMeasure,
    BigDecimal quantity
) {
}
