package com.restaurant.app.modules.compensation.api;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record SettlementManualLineRequest(
    @NotNull(message = "El tipo de ajuste es obligatorio.")
    SettlementItemType itemType,
    @NotBlank(message = "El concepto del bono o descuento es obligatorio.")
    @Size(max = 200, message = "El concepto no puede exceder 200 caracteres.")
    String concept,
    @NotNull(message = "El monto es obligatorio.")
    @DecimalMin(value = "0.01", message = "El monto debe ser mayor a cero.")
    BigDecimal amount
) {
}
