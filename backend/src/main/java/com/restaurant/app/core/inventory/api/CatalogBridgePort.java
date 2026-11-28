package com.restaurant.app.core.inventory.api;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

/**
 * Puerto SPI implementado por modules.catalog para crear o vincular
 * ítems vendibles y materias primas desde el módulo de Inventario.
 */
public interface CatalogBridgePort {

    void createOrLinkRawMaterialFromInventory(
        UUID tenantId,
        UUID inventoryItemId,
        String name,
        String unit,
        BigDecimal minStock
    );

    Optional<UUID> createDirectSellableFromInventory(
        UUID tenantId,
        UUID branchId,
        UUID inventoryItemId,
        String code,
        String name,
        UUID categoryId,
        BigDecimal salePrice
    );
}
