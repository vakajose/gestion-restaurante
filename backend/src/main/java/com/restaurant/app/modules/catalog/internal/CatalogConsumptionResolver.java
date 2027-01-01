package com.restaurant.app.modules.catalog.internal;

import com.restaurant.app.core.inventory.api.CatalogConsumptionPolicy;
import com.restaurant.app.core.inventory.api.ConsumptionLine;
import com.restaurant.app.core.inventory.api.ConsumptionResolverPort;
import com.restaurant.app.core.inventory.api.InventoryBridgePort;
import com.restaurant.app.core.inventory.api.InventoryItemSnapshot;
import com.restaurant.app.core.inventory.api.SellableConsumptionSpec;
import com.restaurant.app.modules.catalog.api.InventoryStrategy;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Component
@Transactional(readOnly = true)
class CatalogConsumptionResolver implements ConsumptionResolverPort {

    private final DishRepository dishRepository;
    private final DishRecipeRepository dishRecipeRepository;
    private final ObjectProvider<InventoryBridgePort> inventoryBridgePortProvider;

    CatalogConsumptionResolver(
        DishRepository dishRepository,
        DishRecipeRepository dishRecipeRepository,
        ObjectProvider<InventoryBridgePort> inventoryBridgePortProvider
    ) {
        this.dishRepository = dishRepository;
        this.dishRecipeRepository = dishRecipeRepository;
        this.inventoryBridgePortProvider = inventoryBridgePortProvider;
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
        UUID effectiveTenantId = tenantId != null ? tenantId : dish.getTenantId();
        CatalogConsumptionPolicy policy = mapStrategy(dish.getInventoryStrategy());
        List<ConsumptionLine> lines = new ArrayList<>();

        if (policy == CatalogConsumptionPolicy.BOM_RECIPE) {
            List<DishRecipe> recipes = dishRecipeRepository.findByDishId(dish.getId());
            if (!recipes.isEmpty()) {
                List<UUID> itemIds = recipes.stream()
                    .map(DishRecipe::getInventoryItemId)
                    .distinct()
                    .toList();
                InventoryBridgePort bridge = inventoryBridgePortProvider != null
                    ? inventoryBridgePortProvider.getIfAvailable()
                    : null;
                Map<UUID, InventoryItemSnapshot> snapshots = bridge != null
                    ? bridge.getInventorySnapshots(effectiveTenantId, itemIds)
                    : Map.of();
                for (DishRecipe recipe : recipes) {
                    InventoryItemSnapshot snap = snapshots.get(recipe.getInventoryItemId());
                    String name = snap != null && snap.name() != null ? snap.name() : "Insumo";
                    lines.add(new ConsumptionLine(
                        recipe.getInventoryItemId(),
                        name,
                        recipe.getQuantity()
                    ));
                }
            }
        } else if (policy == CatalogConsumptionPolicy.DIRECT_UNIT && dish.getInventoryItemId() != null) {
            lines.add(new ConsumptionLine(
                dish.getInventoryItemId(),
                dish.getName(),
                dish.getInventoryQtyPerSale()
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
    public boolean hasLinkedProducts(UUID tenantId) {
        return dishRepository.existsLinkedToInventory(tenantId);
    }

    @Override
    public Optional<String> findSellableCode(UUID sellableId) {
        if (sellableId == null) {
            return Optional.empty();
        }
        return dishRepository.findById(sellableId).map(Dish::getCode);
    }

    @Override
    public Optional<UUID> findLinkedInventoryItemId(UUID tenantId, UUID sellableId) {
        if (sellableId == null) {
            return Optional.empty();
        }
        Optional<Dish> dishOpt = tenantId != null
            ? dishRepository.findByIdAndTenantId(sellableId, tenantId)
            : dishRepository.findById(sellableId);
        return dishOpt.map(Dish::getInventoryItemId);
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
