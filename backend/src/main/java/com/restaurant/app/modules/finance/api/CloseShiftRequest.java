package com.restaurant.app.modules.finance.api;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CloseShiftRequest(
    @NotNull(message = "El monto de efectivo real contado es obligatorio")
    @DecimalMin(value = "0.00", message = "El efectivo contado no puede ser negativo")
    BigDecimal actualCash,

    String notes,

    @Size(max = 1000, message = "La nota no puede superar los 1000 caracteres")
    String counterNotes
) {
    public CloseShiftRequest(BigDecimal actualCash, String notes) {
        this(actualCash, notes, null);
    }
}
