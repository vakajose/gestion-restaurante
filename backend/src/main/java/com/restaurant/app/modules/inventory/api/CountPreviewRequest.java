package com.restaurant.app.modules.inventory.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public record CountPreviewRequest(
    UUID branchId,

    UUID categoryId,

    /** Lugar que se cuenta; sin indicarlo, el mostrador de venta. */
    UUID warehouseId,

    @Size(max = 500, message = "Las notas no pueden superar 500 caracteres")
    String notes,

    @NotEmpty(message = "Debe incluir al menos una línea de conteo")
    List<@Valid CountPreviewLineRequest> lines
) {
    public CountPreviewRequest {
        lines = lines != null ? List.copyOf(lines) : List.of();
    }
}
