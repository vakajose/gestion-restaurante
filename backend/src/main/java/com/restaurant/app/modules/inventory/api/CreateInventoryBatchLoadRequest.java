package com.restaurant.app.modules.inventory.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public record CreateInventoryBatchLoadRequest(
    UUID branchId,

    @NotBlank(message = "El tipo de documento es obligatorio")
    @Size(max = 30, message = "El tipo de documento no puede superar 30 caracteres")
    String documentType,

    @Size(max = 80, message = "El número de documento no puede superar 80 caracteres")
    String documentNumber,

    @Size(max = 150, message = "El nombre del proveedor no puede superar 150 caracteres")
    String supplierName,

    String notes,

    List<@Valid BatchLoadItemRequest> items,

    UUID clientBatchId,

    /** Lugar que recibe la compra; sin indicarlo, el mostrador de venta. */
    UUID warehouseId
) {
    public CreateInventoryBatchLoadRequest {
        if (items == null || items.isEmpty()) {
            // Validation handled via @NotEmpty on canonical accessor or constructor check
        }
        items = items == null ? List.of() : List.copyOf(items);
    }

    public CreateInventoryBatchLoadRequest(
        UUID branchId,
        String documentType,
        String documentNumber,
        String supplierName,
        String notes,
        List<BatchLoadItemRequest> items
    ) {
        this(branchId, documentType, documentNumber, supplierName, notes, items, null, null);
    }

    @NotEmpty(message = "Debe incluir al menos una línea de ítem en la carga")
    @Override
    public List<BatchLoadItemRequest> items() {
        return items;
    }
}
