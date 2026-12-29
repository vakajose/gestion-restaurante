package com.restaurant.app.modules.inventory.api;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record CreateInventoryCategoryRequest(
    UUID parentId,

    @NotBlank(message = "El código de categoría es obligatorio")
    @Size(max = 40, message = "El código de categoría no puede superar 40 caracteres")
    String code,

    @NotBlank(message = "El nombre de categoría es obligatorio")
    @Size(max = 120, message = "El nombre de categoría no puede superar 120 caracteres")
    String name,

    Integer sortOrder,

    InventoryItemNature defaultItemNature,

    Boolean defaultTrackLots,

    Boolean defaultTrackExpiration,

    @Min(value = 0, message = "Los días de alerta no pueden ser negativos")
    Integer defaultExpiryAlertDays,

    @Size(max = 20, message = "El prefijo SKU no puede superar 20 caracteres")
    String skuPrefix,

    @Size(max = 40, message = "La cuenta de activo no puede superar 40 caracteres")
    String accountAssetCode,

    @Size(max = 40, message = "La cuenta de costo de ventas no puede superar 40 caracteres")
    String accountCogsCode,

    @Size(max = 40, message = "La cuenta de gasto no puede superar 40 caracteres")
    String accountExpenseCode,

    Boolean isActive
) {
}
