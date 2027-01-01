package com.restaurant.app.modules.catalog.api;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record DishPriceDto(
    UUID dishId,
    String code,
    String name,
    String description,
    UUID categoryId,
    String categoryName,
    BigDecimal basePrice,
    BigDecimal effectivePrice,
    boolean hasOverride,
    boolean isAvailable,
    List<ModifierGroupDto> modifierGroups,
    String imageUrl,
    UUID branchId,
    InventoryStrategy inventoryStrategy,
    CatalogItemType itemType,
    boolean isActive,
    int sortOrder,
    /** Ajuste del producto a la política al agotarse; null hereda la de la sucursal. */
    Boolean allowNegativeStockOverride
) {
    public DishPriceDto(UUID dishId, String code, String name, String description,
                        UUID categoryId, String categoryName, BigDecimal basePrice,
                        BigDecimal effectivePrice, boolean hasOverride, boolean isAvailable,
                        List<ModifierGroupDto> modifierGroups, String imageUrl, UUID branchId,
                        InventoryStrategy inventoryStrategy, CatalogItemType itemType, boolean isActive,
                        int sortOrder) {
        this(dishId, code, name, description, categoryId, categoryName, basePrice, effectivePrice, hasOverride, isAvailable, modifierGroups, imageUrl, branchId, inventoryStrategy, itemType, isActive, sortOrder, null);
    }

    public DishPriceDto(UUID dishId, String code, String name, String description,
                        UUID categoryId, String categoryName, BigDecimal basePrice,
                        BigDecimal effectivePrice, boolean hasOverride, boolean isAvailable,
                        List<ModifierGroupDto> modifierGroups, String imageUrl, UUID branchId,
                        InventoryStrategy inventoryStrategy, CatalogItemType itemType, boolean isActive) {
        this(dishId, code, name, description, categoryId, categoryName, basePrice, effectivePrice, hasOverride, isAvailable, modifierGroups, imageUrl, branchId, inventoryStrategy, itemType, isActive, 100);
    }
    public DishPriceDto(UUID dishId, String code, String name, String description,
                        UUID categoryId, String categoryName, BigDecimal basePrice,
                        BigDecimal effectivePrice, boolean hasOverride, boolean isAvailable,
                        List<ModifierGroupDto> modifierGroups, String imageUrl, UUID branchId,
                        InventoryStrategy inventoryStrategy, CatalogItemType itemType) {
        this(dishId, code, name, description, categoryId, categoryName, basePrice, effectivePrice, hasOverride, isAvailable, modifierGroups, imageUrl, branchId, inventoryStrategy, itemType, isAvailable);
    }
    public DishPriceDto(UUID dishId, String code, String name, String description,
                        UUID categoryId, String categoryName, BigDecimal basePrice,
                        BigDecimal effectivePrice, boolean hasOverride, boolean isAvailable,
                        List<ModifierGroupDto> modifierGroups, String imageUrl, UUID branchId,
                        InventoryStrategy inventoryStrategy) {
        this(dishId, code, name, description, categoryId, categoryName, basePrice, effectivePrice, hasOverride, isAvailable, modifierGroups, imageUrl, branchId, inventoryStrategy, CatalogItemType.PHYSICAL_PRODUCT);
    }

    public DishPriceDto(UUID dishId, String code, String name, String description,
                        UUID categoryId, String categoryName, BigDecimal basePrice,
                        BigDecimal effectivePrice, boolean hasOverride, boolean isAvailable,
                        List<ModifierGroupDto> modifierGroups, String imageUrl, UUID branchId) {
        this(dishId, code, name, description, categoryId, categoryName, basePrice, effectivePrice, hasOverride, isAvailable, modifierGroups, imageUrl, branchId, InventoryStrategy.RECIPE_BOM_STRICT);
    }

    public DishPriceDto(UUID dishId, String code, String name, String description,
                        UUID categoryId, String categoryName, BigDecimal basePrice,
                        BigDecimal effectivePrice, boolean hasOverride, boolean isAvailable,
                        List<ModifierGroupDto> modifierGroups, String imageUrl) {
        this(dishId, code, name, description, categoryId, categoryName, basePrice, effectivePrice, hasOverride, isAvailable, modifierGroups, imageUrl, null, InventoryStrategy.RECIPE_BOM_STRICT);
    }

    public DishPriceDto(UUID dishId, String code, String name, String description,
                        UUID categoryId, String categoryName, BigDecimal basePrice,
                        BigDecimal effectivePrice, boolean hasOverride, boolean isAvailable,
                        List<ModifierGroupDto> modifierGroups) {
        this(dishId, code, name, description, categoryId, categoryName, basePrice, effectivePrice, hasOverride, isAvailable, modifierGroups, null, null, InventoryStrategy.RECIPE_BOM_STRICT);
    }

    public DishPriceDto(UUID dishId, String code, String name, String description,
                        UUID categoryId, String categoryName, BigDecimal basePrice,
                        BigDecimal effectivePrice, boolean hasOverride, boolean isAvailable) {
        this(dishId, code, name, description, categoryId, categoryName, basePrice, effectivePrice, hasOverride, isAvailable, List.of(), null, null, InventoryStrategy.RECIPE_BOM_STRICT);
    }

    public DishPriceDto {
        modifierGroups = modifierGroups != null ? List.copyOf(modifierGroups) : List.of();
        inventoryStrategy = inventoryStrategy != null ? inventoryStrategy : InventoryStrategy.RECIPE_BOM_STRICT;
        itemType = itemType != null ? itemType : CatalogItemType.PHYSICAL_PRODUCT;
    }
}
