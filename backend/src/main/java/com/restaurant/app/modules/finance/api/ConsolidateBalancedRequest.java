package com.restaurant.app.modules.finance.api;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

/** Turnos elegidos para consolidar de una vez; solo se consolidan los que no tienen diferencia. */
public record ConsolidateBalancedRequest(@NotEmpty @Size(max = 200) List<@NotNull UUID> shiftIds) {
    public ConsolidateBalancedRequest {
        shiftIds = shiftIds != null ? List.copyOf(shiftIds) : List.of();
    }
}
