package com.restaurant.app.modules.inventory.api;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record CreateInventoryItemRequest(
    UUID branchId,

    @Size(max = 50, message = "El código no puede superar 50 caracteres")
    String code,

    @NotBlank(message = "El nombre del ítem es obligatorio")
    @Size(max = 150, message = "El nombre no puede superar 150 caracteres")
    String name,

    @NotBlank(message = "La unidad de medida es obligatoria")
    @Size(max = 30, message = "La unidad no puede superar 30 caracteres")
    String unit,

    InventoryItemType itemType,

    @DecimalMin(value = "0.0000", inclusive = true, message = "El costo unitario base no puede ser negativo")
    BigDecimal baseUnitCost,

    BigDecimal currentStock,

    @DecimalMin(value = "0.0000", inclusive = true, message = "El stock mínimo no puede ser negativo")
    BigDecimal minStock,

    Boolean isActive,

    String catalogTarget,

    UUID catalogCategoryId,

    @DecimalMin(value = "0.00", inclusive = true, message = "El precio de venta no puede ser negativo")
    BigDecimal catalogSalePrice
) {
    public CreateInventoryItemRequest(
        UUID branchId,
        String code,
        String name,
        String unit,
        InventoryItemType itemType,
        BigDecimal baseUnitCost,
        BigDecimal currentStock,
        BigDecimal minStock,
        Boolean isActive
    ) {
        this(branchId, code, name, unit, itemType, baseUnitCost, currentStock, minStock, isActive, null, null, null);
    }
}
