package com.restaurant.app.modules.inventory.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

interface InventoryCountLineRepository extends JpaRepository<InventoryCountLine, UUID> {

    List<InventoryCountLine> findBySessionIdOrderByIdAsc(UUID sessionId);
}
