package com.restaurant.app.core.inventory.api;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Puerto SPI implementado por modules.inventory para vincular y consultar el maestro
 * unico de articulos de inventario sin crear ciclos en Spring Modulith.
 */
public interface InventoryBridgePort {

    Optional<BigDecimal> getBaseUnitCost(UUID tenantId, UUID branchId, UUID inventoryItemId);

    Map<UUID, BigDecimal> getBaseUnitCosts(UUID tenantId, UUID branchId, Collection<UUID> inventoryItemIds);

    default List<InventoryItemSnapshot> listActiveInventorySnapshots(UUID tenantId) {
        return List.of();
    }

    default Map<UUID, InventoryItemSnapshot> getInventorySnapshots(UUID tenantId, Collection<UUID> inventoryItemIds) {
        return Map.of();
    }

    default Optional<InventoryItemSnapshot> findInventoryItemById(UUID tenantId, UUID inventoryItemId) {
        return Optional.empty();
    }

    default Optional<InventoryItemRef> createDirectSellableInventory(CreateDirectSellableInventoryCommand cmd) {
        return Optional.empty();
    }

    default Optional<InventoryItemRef> createOrFindRawMaterialItem(
        UUID tenantId,
        String name,
        String unit,
        BigDecimal minStock
    ) {
        return Optional.empty();
    }
}
