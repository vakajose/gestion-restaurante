package com.restaurant.app.core.inventory.api;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Puerto SPI implementado por modules.catalog (u otra plantilla vertical) para que
 * modules.inventory resuelva lineas de consumo e items vinculados sin acoplarse a
 * entidades de restaurante (Dish, Ingredient, Recipe).
 */
public interface ConsumptionResolverPort {

    Optional<SellableConsumptionSpec> resolveSellableConsumption(UUID tenantId, UUID sellableId);

    List<CatalogItemRef> listCatalogItems(UUID tenantId);

    Optional<CatalogItemRef> findCatalogItemById(UUID ingredientId);

    Optional<CatalogItemRef> findCatalogItemByInventoryItemId(UUID tenantId, UUID inventoryItemId);

    default Optional<String> findSellableCode(UUID sellableId) {
        return Optional.empty();
    }
}
