package com.restaurant.app.core.inventory.api;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Puerto SPI implementado por modules.catalog para crear o vincular
 * ítems vendibles directos desde el módulo de Inventario.
 */
public interface CatalogBridgePort {

    Optional<UUID> createDirectSellableFromInventory(
        UUID tenantId,
        UUID branchId,
        UUID inventoryItemId,
        String code,
        String name,
        UUID categoryId,
        BigDecimal salePrice
    );

    default Set<UUID> findLinkedInventoryItemIds(UUID tenantId) {
        return Set.of();
    }

    default Optional<UUID> resolveCategoryIdByHint(UUID tenantId, String categoryHint) {
        return Optional.empty();
    }
}
