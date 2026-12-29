package com.restaurant.app.modules.inventory.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

interface InventoryBatchLoadItemRepository extends JpaRepository<InventoryBatchLoadItem, UUID> {

    List<InventoryBatchLoadItem> findByBatchLoadIdOrderByItemCodeAsc(UUID batchLoadId);

    List<InventoryBatchLoadItem> findByBatchLoadIdIn(Collection<UUID> batchLoadIds);
}
