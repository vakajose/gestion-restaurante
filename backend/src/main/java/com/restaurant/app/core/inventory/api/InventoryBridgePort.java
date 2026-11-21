package com.restaurant.app.core.inventory.api;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Puerto SPI implementado por modules.inventory para vincular insumos del catalogo
 * con el maestro agnostico de inventario sin crear ciclos en Spring Modulith.
 */
public interface InventoryBridgePort {

    Optional<InventoryItemRef> createOrLinkCatalogItem(CreateInventoryBridgeItemCommand cmd);

    Optional<BigDecimal> getBaseUnitCost(UUID tenantId, UUID branchId, UUID inventoryItemId);

    Map<UUID, BigDecimal> getBaseUnitCosts(UUID tenantId, UUID branchId, Collection<UUID> inventoryItemIds);
}
