package com.restaurant.app.modules.catalog.api;

import jakarta.validation.constraints.NotBlank;

public record UpdateDishInventoryStrategyRequest(
    @NotBlank(message = "La estrategia de inventario es obligatoria")
    String inventoryStrategy
) {
}
