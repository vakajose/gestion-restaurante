package com.restaurant.app.core.inventory.api;

import java.util.Optional;
import java.util.UUID;

/**
 * Puerto SPI implementado por modules.catalog (u otra plantilla vertical) para que
 * modules.inventory resuelva lineas de consumo e items vinculados sin acoplarse a
 * entidades de restaurante (Dish, Recipe).
 */
public interface ConsumptionResolverPort {

    Optional<SellableConsumptionSpec> resolveSellableConsumption(UUID tenantId, UUID sellableId);

    default Optional<String> findSellableCode(UUID sellableId) {
        return Optional.empty();
    }

    /** Hay productos del catálogo que descuentan inventario al venderse. */
    default boolean hasLinkedProducts(UUID tenantId) {
        return false;
    }

    default Optional<UUID> findLinkedInventoryItemId(UUID tenantId, UUID sellableId) {
        return Optional.empty();
    }
}
