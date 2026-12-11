package com.restaurant.app.modules.catalog.internal;

import com.restaurant.app.core.inventory.api.CatalogBridgePort;
import com.restaurant.app.modules.catalog.api.CatalogItemType;
import com.restaurant.app.modules.catalog.api.InventoryStrategy;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Component
@Transactional
class CatalogBridgeAdapter implements CatalogBridgePort {

    private final DishRepository dishRepository;
    private final CategoryRepository categoryRepository;
    private final IngredientRepository ingredientRepository;
    private final ObjectProvider<DailyMenuServiceImpl> dailyMenuServiceProvider;
    private final CatalogCacheSupport catalogCacheSupport;

    CatalogBridgeAdapter(
        DishRepository dishRepository,
        CategoryRepository categoryRepository,
        IngredientRepository ingredientRepository,
        ObjectProvider<DailyMenuServiceImpl> dailyMenuServiceProvider,
        CatalogCacheSupport catalogCacheSupport
    ) {
        this.dishRepository = dishRepository;
        this.categoryRepository = categoryRepository;
        this.ingredientRepository = ingredientRepository;
        this.dailyMenuServiceProvider = dailyMenuServiceProvider;
        this.catalogCacheSupport = catalogCacheSupport;
    }

    @Override
    public void createOrLinkRawMaterialFromInventory(
        UUID tenantId,
        UUID inventoryItemId,
        String name,
        String unit,
        BigDecimal minStock
    ) {
        if (tenantId == null || inventoryItemId == null || name == null || name.isBlank()) {
            return;
        }
        if (ingredientRepository.findByTenantIdAndInventoryItemId(tenantId, inventoryItemId).isPresent()) {
            return;
        }

        String normalizedName = name.trim();
        Optional<Ingredient> byName = ingredientRepository.findByTenantIdAndNameIgnoreCase(tenantId, normalizedName);
        if (byName.isPresent()) {
            Ingredient existing = byName.get();
            if (existing.getInventoryItemId() == null) {
                existing.setInventoryItemId(inventoryItemId);
                ingredientRepository.save(existing);
                invalidateCache(tenantId, null);
            }
            return;
        }

        String normalizedUnit = (unit != null && !unit.isBlank())
            ? unit.trim().toUpperCase(Locale.ROOT)
            : "UND";
        BigDecimal safeMinStock = minStock != null ? minStock : BigDecimal.ZERO;

        Ingredient ingredient = new Ingredient(tenantId, normalizedName, normalizedUnit, safeMinStock);
        ingredient.setInventoryItemId(inventoryItemId);
        ingredientRepository.save(ingredient);
        invalidateCache(tenantId, null);
    }

    @Override
    public Optional<UUID> createDirectSellableFromInventory(
        UUID tenantId,
        UUID branchId,
        UUID inventoryItemId,
        String code,
        String name,
        UUID categoryId,
        BigDecimal salePrice
    ) {
        if (tenantId == null || code == null || code.isBlank() || name == null || name.isBlank()) {
            return Optional.empty();
        }
        String cleanCode = code.trim();
        Optional<Dish> existingOpt = dishRepository.findFirstByTenantIdAndCodeIgnoreCase(tenantId, cleanCode);
        if (existingOpt.isPresent()) {
            Dish existing = existingOpt.get();
            if (existing.isDeleted()) {
                return Optional.empty();
            }
            if (existing.getItemType() == CatalogItemType.PHYSICAL_PRODUCT
                && existing.getInventoryStrategy() != InventoryStrategy.DISH_AS_INVENTORY_UNIT) {
                existing.setInventoryStrategy(InventoryStrategy.DISH_AS_INVENTORY_UNIT);
                dishRepository.save(existing);
                invalidateCache(tenantId, existing.getBranchId());
            }
            return Optional.of(existing.getId());
        }

        UUID resolvedCategoryId = resolveCategoryId(tenantId, categoryId);
        if (resolvedCategoryId == null) {
            return Optional.empty();
        }

        BigDecimal safePrice = salePrice != null && salePrice.compareTo(BigDecimal.ZERO) >= 0
            ? salePrice
            : BigDecimal.ZERO;

        Dish dish = new Dish(
            tenantId,
            branchId,
            null,
            resolvedCategoryId,
            cleanCode,
            name.trim(),
            null,
            safePrice,
            true
        );
        dish.setItemType(CatalogItemType.PHYSICAL_PRODUCT);
        dish.setInventoryStrategy(InventoryStrategy.DISH_AS_INVENTORY_UNIT);
        Dish saved = dishRepository.save(dish);

        DailyMenuServiceImpl dailyMenuService = dailyMenuServiceProvider != null
            ? dailyMenuServiceProvider.getIfAvailable()
            : null;
        if (dailyMenuService != null && saved.isActive()) {
            dailyMenuService.onDishCreatedOrActivated(saved);
        }
        invalidateCache(tenantId, saved.getBranchId());
        return Optional.of(saved.getId());
    }

    private UUID resolveCategoryId(UUID tenantId, UUID requestedCategoryId) {
        if (requestedCategoryId != null
            && categoryRepository.findByIdAndTenantId(requestedCategoryId, tenantId).isPresent()) {
            return requestedCategoryId;
        }
        List<Category> cats = categoryRepository.findByTenantIdOrderBySortOrderAscNameAsc(tenantId);
        return cats.isEmpty() ? null : cats.getFirst().getId();
    }

    private void invalidateCache(UUID tenantId, UUID branchId) {
        if (catalogCacheSupport != null) {
            catalogCacheSupport.evictTenantOrBranch(tenantId, branchId);
        }
    }
}
