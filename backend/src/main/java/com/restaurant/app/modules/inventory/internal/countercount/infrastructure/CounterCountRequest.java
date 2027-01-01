package com.restaurant.app.modules.inventory.internal.countercount.infrastructure;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

record CounterCountRequest(@NotNull List<@Valid Line> lines) {

    record Line(
        @NotNull(message = "El producto es obligatorio")
        UUID itemId,
        @DecimalMin(value = "0.00", message = "La cantidad no puede ser negativa")
        BigDecimal quantity,
        @Size(max = 255, message = "El motivo no puede superar los 255 caracteres")
        String zeroReason
    ) {}
}
