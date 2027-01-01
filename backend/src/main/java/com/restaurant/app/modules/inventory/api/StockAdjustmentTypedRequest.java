package com.restaurant.app.modules.inventory.api;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record StockAdjustmentTypedRequest(
    UUID branchId,

    @NotNull(message = "El artículo de inventario es obligatorio")
    UUID inventoryItemId,

    @NotNull(message = "El motivo del movimiento es obligatorio")
    MovementReason reason,

    @NotNull(message = "La cantidad es obligatoria")
    @DecimalMin(value = "0.0", inclusive = false, message = "La cantidad debe ser mayor a 0")
    BigDecimal quantity,

    UUID lotId,

    @Size(max = 80, message = "El código de lote no puede superar 80 caracteres")
    String lotCode,

    LocalDate expirationDate,

    @DecimalMin(value = "0.0000", inclusive = true, message = "El costo unitario no puede ser negativo")
    BigDecimal unitCost,

    @Size(max = 500, message = "Las notas no pueden superar 500 caracteres")
    String notes,

    /** Lugar que recibe o entrega; sin indicarlo, el mostrador de venta o el del lote elegido. */
    UUID warehouseId
) {
}
