package com.restaurant.app.modules.inventory.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface InventoryItemPackagingRepository extends JpaRepository<InventoryItemPackaging, UUID> {

    List<InventoryItemPackaging> findByTenantIdAndInventoryItemIdOrderByNameAsc(UUID tenantId, UUID inventoryItemId);

    List<InventoryItemPackaging> findByTenantIdAndIsActiveTrue(UUID tenantId);

    Optional<InventoryItemPackaging> findByIdAndTenantIdAndInventoryItemId(UUID id, UUID tenantId, UUID inventoryItemId);

    boolean existsByInventoryItemIdAndNameIgnoreCase(UUID inventoryItemId, String name);

    boolean existsByInventoryItemIdAndNameIgnoreCaseAndIdNot(UUID inventoryItemId, String name, UUID id);

    boolean existsByTenantIdAndBarcodeIgnoreCaseAndIsActiveTrue(UUID tenantId, String barcode);

    boolean existsByTenantIdAndBarcodeIgnoreCaseAndIsActiveTrueAndIdNot(UUID tenantId, String barcode, UUID id);
}
