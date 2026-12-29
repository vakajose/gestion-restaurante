package com.restaurant.app.modules.inventory.api;

import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.UUID;

public record StockAdjustmentRequest(
    @NotNull(message = "El ID del artículo de inventario es obligatorio")
    UUID inventoryItemId,
    @NotNull(message = "La nueva cantidad es obligatoria")
    BigDecimal newQuantity,
    BigDecimal unitCost,
    String reason
) {
}
