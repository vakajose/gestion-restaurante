package com.restaurant.app.modules.inventory.internal.replenishment.infrastructure;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface ReplenishmentItemRepository extends JpaRepository<ReplenishmentItemEntity, UUID> {

    List<ReplenishmentItemEntity> findByTenantIdAndWarehouseId(UUID tenantId, UUID warehouseId);
}
