package com.restaurant.app.modules.inventory.api;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record CreateInventoryItemRequest(
    UUID branchId,

    UUID categoryId,

    @Size(max = 50, message = "El código no puede superar 50 caracteres")
    String code,

    @Size(max = 80, message = "El código de barras no puede superar 80 caracteres")
    String barcode,

    @NotBlank(message = "El nombre del ítem es obligatorio")
    @Size(max = 150, message = "El nombre no puede superar 150 caracteres")
    String name,

    @NotBlank(message = "La unidad de medida es obligatoria")
    @Size(max = 30, message = "La unidad no puede superar 30 caracteres")
    String unit,

    InventoryItemType itemType,

    InventoryItemNature itemNature,

    Boolean trackLots,

    Boolean trackExpiration,

    RotationPolicy rotationPolicy,

    @Min(value = 0, message = "Los días de alerta no pueden ser negativos")
    Integer expiryAlertDays,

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
        this(
            branchId, null, code, null, name, unit, itemType, null,
            null, null, null, null, baseUnitCost, currentStock, minStock, isActive,
            null, null, null
        );
    }

    public CreateInventoryItemRequest(
        UUID branchId,
        String code,
        String name,
        String unit,
        InventoryItemType itemType,
        BigDecimal baseUnitCost,
        BigDecimal currentStock,
        BigDecimal minStock,
        Boolean isActive,
        String catalogTarget,
        UUID catalogCategoryId,
        BigDecimal catalogSalePrice
    ) {
        this(
            branchId, null, code, null, name, unit, itemType, null,
            null, null, null, null, baseUnitCost, currentStock, minStock, isActive,
            catalogTarget, catalogCategoryId, catalogSalePrice
        );
    }
}
