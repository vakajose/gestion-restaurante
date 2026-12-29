package com.restaurant.app.modules.catalog.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record CreateDishRequest(
    @NotNull(message = "La categoría es obligatoria")
    UUID categoryId,

    UUID branchId,

    @NotBlank(message = "El código del ítem es obligatorio")
    @Size(max = 30, message = "El código no puede superar 30 caracteres")
    String code,

    @NotBlank(message = "El nombre del ítem es obligatorio")
    @Size(max = 120, message = "El nombre no puede superar 120 caracteres")
    String name,

    String description,

    @NotNull(message = "El precio de venta es obligatorio")
    @DecimalMin(value = "0.00", message = "El precio de venta no puede ser negativo")
    BigDecimal salePrice,

    Boolean isActive,

    List<@Valid DishRecipeItemRequest> recipeItems,

    InventoryStrategy inventoryStrategy,

    Boolean allowNegativeStockOverride,

    String imageUrl,

    CatalogItemType itemType,

    Boolean syncToInventory,

    @Size(max = 30, message = "La unidad de inventario no puede superar 30 caracteres")
    String inventoryUnit,

    @DecimalMin(value = "0.0000", inclusive = true, message = "El stock inicial no puede ser negativo")
    BigDecimal initialStock,

    @DecimalMin(value = "0.0000", inclusive = true, message = "El stock mínimo no puede ser negativo")
    BigDecimal minStock,

    @DecimalMin(value = "0.0000", inclusive = true, message = "El costo base no puede ser negativo")
    BigDecimal baseUnitCost,

    Integer sortOrder,

    UUID inventoryItemId,

    @DecimalMin(value = "0.0001", inclusive = true, message = "La cantidad de inventario por venta debe ser mayor a 0")
    BigDecimal inventoryQtyPerSale
) {
    public CreateDishRequest(
        UUID categoryId,
        UUID branchId,
        String code,
        String name,
        String description,
        BigDecimal salePrice,
        Boolean isActive,
        List<DishRecipeItemRequest> recipeItems,
        InventoryStrategy inventoryStrategy,
        Boolean allowNegativeStockOverride,
        String imageUrl,
        CatalogItemType itemType,
        Boolean syncToInventory,
        String inventoryUnit,
        BigDecimal initialStock,
        BigDecimal minStock,
        BigDecimal baseUnitCost,
        Integer sortOrder
    ) {
        this(
            categoryId, branchId, code, name, description, salePrice, isActive, recipeItems,
            inventoryStrategy, allowNegativeStockOverride, imageUrl, itemType, syncToInventory,
            inventoryUnit, initialStock, minStock, baseUnitCost, sortOrder, null, null
        );
    }
    public CreateDishRequest(
        UUID categoryId,
        UUID branchId,
        String code,
        String name,
        String description,
        BigDecimal salePrice,
        Boolean isActive,
        List<DishRecipeItemRequest> recipeItems,
        InventoryStrategy inventoryStrategy,
        Boolean allowNegativeStockOverride,
        String imageUrl,
        CatalogItemType itemType,
        Boolean syncToInventory,
        String inventoryUnit,
        BigDecimal initialStock,
        BigDecimal minStock,
        BigDecimal baseUnitCost
    ) {
        this(
            categoryId, branchId, code, name, description, salePrice, isActive, recipeItems,
            inventoryStrategy, allowNegativeStockOverride, imageUrl, itemType, syncToInventory,
            inventoryUnit, initialStock, minStock, baseUnitCost, null
        );
    }

    public CreateDishRequest(
        UUID categoryId,
        UUID branchId,
        String code,
        String name,
        String description,
        BigDecimal salePrice,
        Boolean isActive,
        List<DishRecipeItemRequest> recipeItems,
        InventoryStrategy inventoryStrategy,
        Boolean allowNegativeStockOverride,
        String imageUrl,
        CatalogItemType itemType
    ) {
        this(
            categoryId,
            branchId,
            code,
            name,
            description,
            salePrice,
            isActive,
            recipeItems,
            inventoryStrategy,
            allowNegativeStockOverride,
            imageUrl,
            itemType,
            null,
            null,
            null,
            null,
            null
        );
    }

    public CreateDishRequest(
        UUID categoryId,
        UUID branchId,
        String code,
        String name,
        String description,
        BigDecimal salePrice,
        Boolean isActive,
        List<DishRecipeItemRequest> recipeItems,
        InventoryStrategy inventoryStrategy,
        Boolean allowNegativeStockOverride,
        String imageUrl
    ) {
        this(
            categoryId,
            branchId,
            code,
            name,
            description,
            salePrice,
            isActive,
            recipeItems,
            inventoryStrategy,
            allowNegativeStockOverride,
            imageUrl,
            CatalogItemType.PHYSICAL_PRODUCT
        );
    }

    public CreateDishRequest(
        UUID categoryId,
        UUID branchId,
        String code,
        String name,
        String description,
        BigDecimal salePrice,
        Boolean isActive,
        List<DishRecipeItemRequest> recipeItems,
        InventoryStrategy inventoryStrategy,
        Boolean allowNegativeStockOverride
    ) {
        this(
            categoryId,
            branchId,
            code,
            name,
            description,
            salePrice,
            isActive,
            recipeItems,
            inventoryStrategy,
            allowNegativeStockOverride,
            null
        );
    }

    public CreateDishRequest(
        UUID categoryId,
        UUID branchId,
        String code,
        String name,
        String description,
        BigDecimal salePrice,
        Boolean isActive,
        List<DishRecipeItemRequest> recipeItems
    ) {
        this(
            categoryId,
            branchId,
            code,
            name,
            description,
            salePrice,
            isActive,
            recipeItems,
            InventoryStrategy.RECIPE_BOM_STRICT,
            null,
            null
        );
    }

    public boolean resolvedIsActive() {
        return isActive != null ? isActive : true;
    }

    public InventoryStrategy resolvedInventoryStrategy() {
        if (resolvedItemType() == CatalogItemType.SERVICE) {
            return InventoryStrategy.COMMERCIAL_NO_INVENTORY;
        }
        return inventoryStrategy != null ? inventoryStrategy : InventoryStrategy.RECIPE_BOM_STRICT;
    }

    public CatalogItemType resolvedItemType() {
        return itemType != null ? itemType : CatalogItemType.PHYSICAL_PRODUCT;
    }

    public int resolvedSortOrder() {
        return sortOrder != null && sortOrder >= 0 ? sortOrder : 100;
    }

    public BigDecimal resolvedInventoryQtyPerSale() {
        return inventoryQtyPerSale != null && inventoryQtyPerSale.compareTo(BigDecimal.ZERO) > 0
            ? inventoryQtyPerSale
            : BigDecimal.ONE;
    }
}
