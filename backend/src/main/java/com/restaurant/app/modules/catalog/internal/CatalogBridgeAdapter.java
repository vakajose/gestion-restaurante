package com.restaurant.app.modules.catalog.internal;

import com.restaurant.app.core.inventory.api.CatalogBridgePort;
import com.restaurant.app.modules.catalog.api.CatalogItemType;
import com.restaurant.app.modules.catalog.api.InventoryStrategy;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
@Transactional
class CatalogBridgeAdapter implements CatalogBridgePort {

    private final DishRepository dishRepository;
    private final CategoryRepository categoryRepository;
    private final ObjectProvider<DailyMenuServiceImpl> dailyMenuServiceProvider;
    private final CatalogCacheSupport catalogCacheSupport;

    CatalogBridgeAdapter(
        DishRepository dishRepository,
        CategoryRepository categoryRepository,
        ObjectProvider<DailyMenuServiceImpl> dailyMenuServiceProvider,
        CatalogCacheSupport catalogCacheSupport
    ) {
        this.dishRepository = dishRepository;
        this.categoryRepository = categoryRepository;
        this.dailyMenuServiceProvider = dailyMenuServiceProvider;
        this.catalogCacheSupport = catalogCacheSupport;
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
            boolean dirty = false;
            if (existing.getItemType() == CatalogItemType.PHYSICAL_PRODUCT
                && existing.getInventoryStrategy() != InventoryStrategy.DISH_AS_INVENTORY_UNIT) {
                existing.setInventoryStrategy(InventoryStrategy.DISH_AS_INVENTORY_UNIT);
                dirty = true;
            }
            if (inventoryItemId != null && !inventoryItemId.equals(existing.getInventoryItemId())) {
                existing.setInventoryItemId(inventoryItemId);
                dirty = true;
            }
            if (dirty) {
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
        dish.setInventoryItemId(inventoryItemId);
        dish.setInventoryQtyPerSale(BigDecimal.ONE);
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

    @Override
    @Transactional(readOnly = true)
    public Set<UUID> findLinkedInventoryItemIds(UUID tenantId) {
        if (tenantId == null) {
            return Set.of();
        }
        return dishRepository.findByTenantId(tenantId).stream()
            .map(Dish::getInventoryItemId)
            .filter(Objects::nonNull)
            .collect(Collectors.toSet());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UUID> resolveCategoryIdByHint(UUID tenantId, String categoryHint) {
        if (tenantId == null) {
            return Optional.empty();
        }
        List<Category> cats = categoryRepository.findByTenantIdOrderBySortOrderAscNameAsc(tenantId);
        if (cats.isEmpty()) {
            return Optional.empty();
        }
        if (categoryHint != null && !categoryHint.isBlank()) {
            String trimmed = categoryHint.trim();
            try {
                UUID asId = UUID.fromString(trimmed);
                Optional<Category> byId = cats.stream().filter(c -> asId.equals(c.getId())).findFirst();
                if (byId.isPresent()) {
                    return Optional.of(byId.get().getId());
                }
            } catch (IllegalArgumentException ignored) {
                // Intentar coincidencia por nombre o prefijo de código
            }
            Optional<Category> byName = cats.stream()
                .filter(c -> c.getName() != null && c.getName().equalsIgnoreCase(trimmed))
                .findFirst();
            if (byName.isPresent()) {
                return Optional.of(byName.get().getId());
            }
            Optional<Category> byPrefix = cats.stream()
                .filter(c -> c.getCodePrefix() != null && c.getCodePrefix().equalsIgnoreCase(trimmed))
                .findFirst();
            if (byPrefix.isPresent()) {
                return Optional.of(byPrefix.get().getId());
            }
        }
        return Optional.of(cats.getFirst().getId());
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
