package com.restaurant.app.modules.inventory.api;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record CountPreviewLineRequest(
    @NotNull(message = "El artículo es obligatorio")
    UUID inventoryItemId,

    UUID lotId,

    @NotNull(message = "La cantidad contada es obligatoria")
    @DecimalMin(value = "0.0000", inclusive = true, message = "La cantidad contada no puede ser negativa")
    BigDecimal countedQuantity,

    @Size(max = 255, message = "Las notas no pueden superar 255 caracteres")
    String notes
) {
}
