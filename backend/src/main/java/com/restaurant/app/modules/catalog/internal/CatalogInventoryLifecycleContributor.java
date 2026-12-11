package com.restaurant.app.modules.catalog.internal;

import com.restaurant.app.core.lifecycle.api.LifecycleAction;
import com.restaurant.app.core.lifecycle.api.LifecycleDependencyContributor;
import com.restaurant.app.core.lifecycle.api.LifecycleEntityType;
import com.restaurant.app.core.lifecycle.api.LifecycleExecutionRequest;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactAccumulator;
import com.restaurant.app.core.lifecycle.api.LifecycleResolutionStrategy;
import com.restaurant.app.modules.catalog.api.InventoryStrategy;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
class CatalogInventoryLifecycleContributor implements LifecycleDependencyContributor {

    private final IngredientRepository ingredientRepository;
    private final DishRecipeRepository dishRecipeRepository;
    private final DishRepository dishRepository;
    private final ModifierRepository modifierRepository;

    CatalogInventoryLifecycleContributor(
        IngredientRepository ingredientRepository,
        DishRecipeRepository dishRecipeRepository,
        DishRepository dishRepository,
        ModifierRepository modifierRepository
    ) {
        this.ingredientRepository = ingredientRepository;
        this.dishRecipeRepository = dishRecipeRepository;
        this.dishRepository = dishRepository;
        this.modifierRepository = modifierRepository;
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

        Optional<Ingredient> linkedOpt = ingredientRepository.findByTenantIdAndInventoryItemId(tenantId, entityId);
        if (linkedOpt.isPresent()) {
            Ingredient ing = linkedOpt.get();
            accumulator.addCompatibleDependent(
                "INGREDIENT",
                ing.getId(),
                ing.getName(),
                "Materia prima en Catálogo vinculada a este artículo de almacén.",
                "Se desvinculará o pausará en Catálogo."
            );

            List<Dish> dishes = dishRepository.findByTenantId(tenantId);
            for (Dish dish : dishes) {
                if (dishRecipeRepository.existsByDishIdAndIngredientId(dish.getId(), ing.getId())) {
                    if (dish.getInventoryStrategy() == InventoryStrategy.RECIPE_BOM_STRICT && dish.isActive()) {
                        accumulator.addStrictDependent(
                            "DISH",
                            dish.getId(),
                            dish.getName(),
                            "Vendible elaborado (BOM estricto) consume esta materia prima.",
                            "Pausar el vendible o quitar la materia prima de su receta."
                        );
                    } else {
                        accumulator.addCompatibleDependent(
                            "DISH",
                            dish.getId(),
                            dish.getName(),
                            "Vendible referencia este insumo en su receta.",
                            "El vendible puede continuar con ajuste."
                        );
                    }
                }
            }
        }

        String inventoryCode = accumulator.getAttribute("inventoryCode", String.class);
        if (inventoryCode != null && !inventoryCode.isBlank()) {
            dishRepository.findFirstByTenantIdAndCodeIgnoreCase(tenantId, inventoryCode.trim())
                .filter(d -> !d.isDeleted() && d.isActive() && d.getInventoryStrategy() == InventoryStrategy.DISH_AS_INVENTORY_UNIT)
                .ifPresent(dish -> accumulator.addStrictDependent(
                    "DISH",
                    dish.getId(),
                    dish.getName(),
                    "Vendible directo en Catálogo sincronizado por código con este artículo de almacén.",
                    "Pausar también el vendible en Catálogo."
                ));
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
        Optional<Ingredient> linkedOpt = ingredientRepository.findByTenantIdAndInventoryItemId(tenantId, entityId);
        if (linkedOpt.isEmpty()) {
            return;
        }
        Ingredient ing = linkedOpt.get();
        if (request.resolution() == LifecycleResolutionStrategy.PAUSE_STRICT_DEPENDENTS
            || request.resolution() == LifecycleResolutionStrategy.PAUSE_ALL_DEPENDENTS) {
            for (Dish dish : dishRepository.findByTenantId(tenantId)) {
                if (dishRecipeRepository.existsByDishIdAndIngredientId(dish.getId(), ing.getId())
                    && (dish.getInventoryStrategy() == InventoryStrategy.RECIPE_BOM_STRICT
                        || request.resolution() == LifecycleResolutionStrategy.PAUSE_ALL_DEPENDENTS)) {
                    dish.setActive(false);
                    dishRepository.save(dish);
                }
            }
        } else if (request.resolution() == LifecycleResolutionStrategy.DETACH_AND_CONTINUE) {
            ing.setInventoryItemId(null);
            ingredientRepository.save(ing);
        }
    }
}
