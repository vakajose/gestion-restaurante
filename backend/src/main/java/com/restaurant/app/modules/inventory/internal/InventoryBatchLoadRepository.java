package com.restaurant.app.modules.inventory.internal;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;
import java.util.UUID;

interface InventoryBatchLoadRepository extends JpaRepository<InventoryBatchLoad, UUID>, JpaSpecificationExecutor<InventoryBatchLoad> {

    Optional<InventoryBatchLoad> findByIdAndTenantId(UUID id, UUID tenantId);

    Optional<InventoryBatchLoad> findByTenantIdAndClientBatchId(UUID tenantId, UUID clientBatchId);
}
