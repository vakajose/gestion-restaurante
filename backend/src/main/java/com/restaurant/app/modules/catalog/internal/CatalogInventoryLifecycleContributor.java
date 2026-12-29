package com.restaurant.app.modules.catalog.internal;

import com.restaurant.app.core.lifecycle.api.LifecycleAction;
import com.restaurant.app.core.lifecycle.api.LifecycleDependencyContributor;
import com.restaurant.app.core.lifecycle.api.LifecycleEntityType;
import com.restaurant.app.core.lifecycle.api.LifecycleExecutionRequest;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactAccumulator;
import com.restaurant.app.core.lifecycle.api.LifecycleResolutionStrategy;
import com.restaurant.app.modules.catalog.api.InventoryStrategy;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Component
class CatalogInventoryLifecycleContributor implements LifecycleDependencyContributor {

    private final DishRecipeRepository dishRecipeRepository;
    private final DishRepository dishRepository;
    private final ModifierRepository modifierRepository;
    private final CatalogCacheSupport catalogCacheSupport;
    private final ObjectProvider<DailyMenuServiceImpl> dailyMenuServiceProvider;

    CatalogInventoryLifecycleContributor(
        DishRecipeRepository dishRecipeRepository,
        DishRepository dishRepository,
        ModifierRepository modifierRepository,
        CatalogCacheSupport catalogCacheSupport,
        ObjectProvider<DailyMenuServiceImpl> dailyMenuServiceProvider
    ) {
        this.dishRecipeRepository = dishRecipeRepository;
        this.dishRepository = dishRepository;
        this.modifierRepository = modifierRepository;
        this.catalogCacheSupport = catalogCacheSupport;
        this.dailyMenuServiceProvider = dailyMenuServiceProvider;
    }

    @Override
    public void contributeImpact(
        UUID tenantId,
        LifecycleEntityType entityType,
        UUID entityId,
        LifecycleAction action,
        LifecycleImpactAccumulator accumulator
    ) {
        if (tenantId == null || entityId == null || entityType != LifecycleEntityType.INVENTORY_ITEM) {
            return;
        }

        List<DishRecipe> recipes = dishRecipeRepository.findByInventoryItemId(entityId);
        Set<UUID> seenDishIds = new HashSet<>();
        for (DishRecipe recipe : recipes) {
            dishRepository.findByIdAndTenantId(recipe.getDishId(), tenantId)
                .filter(d -> !d.isDeleted())
                .ifPresent(dish -> {
                    seenDishIds.add(dish.getId());
                    if (dish.getInventoryStrategy() == InventoryStrategy.RECIPE_BOM_STRICT && dish.isActive()) {
                        accumulator.addStrictDependent(
                            "DISH",
                            dish.getId(),
                            dish.getName(),
                            "Vendible elaborado (BOM estricto) consume este artículo de inventario.",
                            "Pausar el vendible o quitar el artículo de su receta."
                        );
                    } else {
                        accumulator.addCompatibleDependent(
                            "DISH",
                            dish.getId(),
                            dish.getName(),
                            "Vendible referencia este artículo en su receta.",
                            "El vendible puede continuar con ajuste."
                        );
                    }
                });
        }

        for (Dish dish : dishRepository.findByTenantIdAndInventoryItemIdAndDeletedAtIsNull(tenantId, entityId)) {
            if (seenDishIds.add(dish.getId())) {
                if (dish.getInventoryStrategy() == InventoryStrategy.DISH_AS_INVENTORY_UNIT && dish.isActive()) {
                    accumulator.addStrictDependent(
                        "DISH",
                        dish.getId(),
                        dish.getName(),
                        "Vendible directo en Catálogo vinculado a este artículo de almacén.",
                        "Pausar también el vendible o desvincularlo."
                    );
                } else {
                    accumulator.addCompatibleDependent(
                        "DISH",
                        dish.getId(),
                        dish.getName(),
                        "Vendible en Catálogo referencia este artículo.",
                        "Se desvinculará al continuar."
                    );
                }
            }
        }

        for (Modifier mod : modifierRepository.findByTenantIdAndInventoryItemId(tenantId, entityId)) {
            accumulator.addCompatibleDependent(
                "MODIFIER",
                mod.getId(),
                mod.getName(),
                "Complemento/extra en Catálogo descuenta este artículo de inventario.",
                "Se desvinculará del descuento automático al continuar."
            );
        }
    }

    @Override
    public void applyResolution(
        UUID tenantId,
        LifecycleEntityType entityType,
        UUID entityId,
        LifecycleAction action,
        LifecycleExecutionRequest request
    ) {
        if (tenantId == null || entityId == null || entityType != LifecycleEntityType.INVENTORY_ITEM || request == null) {
            return;
        }
        DailyMenuServiceImpl dm = dailyMenuServiceProvider != null ? dailyMenuServiceProvider.getIfAvailable() : null;
        if (request.resolution() == LifecycleResolutionStrategy.PAUSE_STRICT_DEPENDENTS
            || request.resolution() == LifecycleResolutionStrategy.PAUSE_ALL_DEPENDENTS) {
            Set<UUID> affectedDishIds = new HashSet<>();
            for (DishRecipe recipe : dishRecipeRepository.findByInventoryItemId(entityId)) {
                affectedDishIds.add(recipe.getDishId());
            }
            for (Dish directDish : dishRepository.findByTenantIdAndInventoryItemIdAndDeletedAtIsNull(tenantId, entityId)) {
                affectedDishIds.add(directDish.getId());
            }
            for (UUID dishId : affectedDishIds) {
                dishRepository.findByIdAndTenantId(dishId, tenantId)
                    .filter(d -> !d.isDeleted())
                    .ifPresent(dish -> {
                        boolean isStrict = dish.getInventoryStrategy() == InventoryStrategy.RECIPE_BOM_STRICT
                            || dish.getInventoryStrategy() == InventoryStrategy.DISH_AS_INVENTORY_UNIT;
                        if (isStrict || request.resolution() == LifecycleResolutionStrategy.PAUSE_ALL_DEPENDENTS) {
                            dish.setActive(false);
                            Dish saved = dishRepository.save(dish);
                            if (dm != null) {
                                dm.onDishUpdated(saved);
                            }
                            if (catalogCacheSupport != null) {
                                catalogCacheSupport.evictTenantOrBranch(tenantId, saved.getBranchId());
                            }
                        }
                    });
            }
        } else if (request.resolution() == LifecycleResolutionStrategy.DETACH_AND_CONTINUE) {
            dishRecipeRepository.deleteByInventoryItemId(entityId);
            for (Dish directDish : dishRepository.findByTenantIdAndInventoryItemIdAndDeletedAtIsNull(tenantId, entityId)) {
                directDish.setInventoryItemId(null);
                Dish saved = dishRepository.save(directDish);
                if (catalogCacheSupport != null) {
                    catalogCacheSupport.evictTenantOrBranch(tenantId, saved.getBranchId());
                }
            }
            for (Modifier mod : modifierRepository.findByTenantIdAndInventoryItemId(tenantId, entityId)) {
                mod.setInventoryItemId(null);
                modifierRepository.save(mod);
            }
        }
    }
}
