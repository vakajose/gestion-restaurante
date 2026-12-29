package com.restaurant.app.modules.inventory.api;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CreateInventoryPackagingRequest(
    @NotBlank(message = "El nombre de la presentación es obligatorio")
    @Size(max = 80, message = "El nombre de la presentación no puede superar 80 caracteres")
    String name,

    @NotNull(message = "El factor de conversión es obligatorio")
    @DecimalMin(value = "0.0", inclusive = false, message = "El factor de conversión debe ser mayor a 0")
    BigDecimal factorToBase,

    @Size(max = 80, message = "El código de barras no puede superar 80 caracteres")
    String barcode,

    Boolean isDefaultPurchase,

    Boolean isActive
) {
}
