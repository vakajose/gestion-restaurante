package com.restaurant.app.modules.finance.api;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** Avance del conteo de caja; el importe puede faltar todavía. */
public record SaveShiftCountRequest(
    @DecimalMin(value = "0.00", message = "El efectivo contado no puede ser negativo")
    BigDecimal actualCash,

    @Size(max = 1000, message = "La nota no puede superar los 1000 caracteres")
    String notes,

    @Size(max = 1000, message = "La nota no puede superar los 1000 caracteres")
    String counterNotes
) {
    public SaveShiftCountRequest(BigDecimal actualCash, String notes) {
        this(actualCash, notes, null);
    }
}
