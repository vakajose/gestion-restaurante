package com.restaurant.app.modules.catalog.internal;

import com.restaurant.app.core.inventory.api.CatalogConsumptionPolicy;
import com.restaurant.app.core.inventory.api.CatalogItemRef;
import com.restaurant.app.core.inventory.api.ConsumptionLine;
import com.restaurant.app.core.inventory.api.ConsumptionResolverPort;
import com.restaurant.app.core.inventory.api.SellableConsumptionSpec;
import com.restaurant.app.modules.catalog.api.InventoryStrategy;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
@Transactional(readOnly = true)
class CatalogConsumptionResolver implements ConsumptionResolverPort {

    private final DishRepository dishRepository;
    private final DishRecipeRepository dishRecipeRepository;
    private final IngredientRepository ingredientRepository;

    CatalogConsumptionResolver(
        DishRepository dishRepository,
        DishRecipeRepository dishRecipeRepository,
        IngredientRepository ingredientRepository
    ) {
        this.dishRepository = dishRepository;
        this.dishRecipeRepository = dishRecipeRepository;
        this.ingredientRepository = ingredientRepository;
    }

    @Override
    public Optional<SellableConsumptionSpec> resolveSellableConsumption(UUID tenantId, UUID sellableId) {
        if (sellableId == null) {
            return Optional.empty();
        }
        Optional<Dish> dishOpt = tenantId != null
            ? dishRepository.findByIdAndTenantId(sellableId, tenantId)
            : dishRepository.findById(sellableId);

        if (dishOpt.isEmpty()) {
            return Optional.empty();
        }

        Dish dish = dishOpt.get();
        CatalogConsumptionPolicy policy = mapStrategy(dish.getInventoryStrategy());
        List<ConsumptionLine> lines = new ArrayList<>();

        if (policy == CatalogConsumptionPolicy.BOM_RECIPE) {
            List<DishRecipe> recipes = dishRecipeRepository.findByDishId(dish.getId());
            if (!recipes.isEmpty()) {
                List<UUID> ingIds = recipes.stream().map(DishRecipe::getIngredientId).distinct().toList();
                Map<UUID, Ingredient> ingredientMap = ingredientRepository.findAllById(ingIds).stream()
                    .collect(Collectors.toMap(Ingredient::getId, i -> i, (a, b) -> a));
                for (DishRecipe recipe : recipes) {
                    Ingredient ing = ingredientMap.get(recipe.getIngredientId());
                    if (ing != null) {
                        lines.add(new ConsumptionLine(
                            ing.getInventoryItemId(),
                            ing.getId(),
                            null,
                            ing.getName(),
                            recipe.getQuantity()
                        ));
                    }
                }
            }
        } else if (policy == CatalogConsumptionPolicy.DIRECT_UNIT) {
            lines.add(new ConsumptionLine(
                null,
                null,
                dish.getId(),
                dish.getName(),
                java.math.BigDecimal.ONE
            ));
        }

        return Optional.of(new SellableConsumptionSpec(
            dish.getId(),
            policy,
            dish.getAllowNegativeStockOverride(),
            lines
        ));
    }

    @Override
    public List<CatalogItemRef> listCatalogItems(UUID tenantId) {
        if (tenantId == null) {
            return List.of();
        }
        return ingredientRepository.findByTenantIdOrderByNameAsc(tenantId).stream()
            .map(this::toRef)
            .toList();
    }

    @Override
    public Optional<CatalogItemRef> findCatalogItemById(UUID ingredientId) {
        if (ingredientId == null) {
            return Optional.empty();
        }
        return ingredientRepository.findById(ingredientId).map(this::toRef);
    }

    @Override
    public Optional<CatalogItemRef> findCatalogItemByInventoryItemId(UUID tenantId, UUID inventoryItemId) {
        if (tenantId == null || inventoryItemId == null) {
            return Optional.empty();
        }
        return ingredientRepository.findByTenantIdAndInventoryItemId(tenantId, inventoryItemId)
            .map(this::toRef);
    }

    @Override
    public Optional<String> findSellableCode(UUID sellableId) {
        if (sellableId == null) {
            return Optional.empty();
        }
        return dishRepository.findById(sellableId).map(Dish::getCode);
    }

    private CatalogItemRef toRef(Ingredient ing) {
        return new CatalogItemRef(
            ing.getId(),
            ing.getInventoryItemId(),
            ing.getName(),
            ing.getUnitOfMeasure(),
            ing.getMinStockAlert()
        );
    }

    private CatalogConsumptionPolicy mapStrategy(InventoryStrategy strategy) {
        if (strategy == null) {
            return CatalogConsumptionPolicy.BOM_RECIPE;
        }
        return switch (strategy) {
            case RECIPE_BOM_STRICT -> CatalogConsumptionPolicy.BOM_RECIPE;
            case DISH_AS_INVENTORY_UNIT -> CatalogConsumptionPolicy.DIRECT_UNIT;
            case COMMERCIAL_NO_INVENTORY -> CatalogConsumptionPolicy.NO_INVENTORY;
        };
    }
}
