package com.restaurant.app.modules.inventory.api;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record BatchLoadItemRequest(
    UUID inventoryItemId,

    @Size(max = 50, message = "El código del ítem no puede superar 50 caracteres")
    String itemCode,

    @NotNull(message = "La cantidad es obligatoria")
    @DecimalMin(value = "0.0", inclusive = false, message = "La cantidad debe ser mayor a 0")
    BigDecimal quantity,

    @DecimalMin(value = "0.00", inclusive = true, message = "El costo total no puede ser negativo")
    BigDecimal totalCost,

    @DecimalMin(value = "0.0000", inclusive = true, message = "El costo unitario no puede ser negativo")
    BigDecimal unitCost,

    String catalogTarget,

    UUID catalogCategoryId,

    @DecimalMin(value = "0.00", inclusive = true, message = "El precio de venta no puede ser negativo")
    BigDecimal catalogSalePrice
) {
    public BatchLoadItemRequest(
        UUID inventoryItemId,
        String itemCode,
        BigDecimal quantity,
        BigDecimal totalCost,
        BigDecimal unitCost
    ) {
        this(inventoryItemId, itemCode, quantity, totalCost, unitCost, null, null, null);
    }
}
