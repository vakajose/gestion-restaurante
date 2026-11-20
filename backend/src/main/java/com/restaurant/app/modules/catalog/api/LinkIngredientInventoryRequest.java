package com.restaurant.app.modules.catalog.api;

import jakarta.validation.constraints.Size;

public record LinkIngredientInventoryRequest(
    @Size(max = 50, message = "El código de inventario no puede superar 50 caracteres")
    String inventoryCode
) {
}
