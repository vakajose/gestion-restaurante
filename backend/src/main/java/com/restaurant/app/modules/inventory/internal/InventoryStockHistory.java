package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.modules.inventory.internal.orderstock.application.StockHistory;
import com.restaurant.app.modules.inventory.internal.orderstock.domain.OrderRef;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Responde al flujo de ventas con los datos del Kardex y de los conteos físicos. */
@Component
class InventoryStockHistory implements StockHistory {

    private final InventoryCountSessionRepository countSessionRepository;
    private final KardexMovementRepository kardexMovementRepository;

    InventoryStockHistory(
        InventoryCountSessionRepository countSessionRepository,
        KardexMovementRepository kardexMovementRepository
    ) {
        this.countSessionRepository = countSessionRepository;
        this.kardexMovementRepository = kardexMovementRepository;
    }

    @Override
    public Map<UUID, Instant> lastCountsAfter(UUID tenantId, UUID branchId, Set<UUID> itemIds, Instant since) {
        Map<UUID, Instant> lastCounts = new HashMap<>();
        for (List<ItemMoment> moments : List.of(
            countSessionRepository.findLastAppliedCounts(tenantId, branchId, itemIds, since),
            kardexMovementRepository.findLastManualAdjustments(tenantId, branchId, itemIds, since)
        )) {
            moments.forEach(one -> lastCounts.merge(
                one.itemId(), one.moment(), (a, b) -> a.isAfter(b) ? a : b));
        }
        return lastCounts;
    }

    @Override
    public Map<UUID, BigDecimal> exitsOf(OrderRef order) {
        Map<UUID, BigDecimal> exits = new HashMap<>();
        for (KardexMovement movement : kardexMovementRepository.findByTenantIdAndBranchIdAndReferenceIdAndMovementTypeIn(
            order.tenantId(), order.branchId(), order.orderId(), Set.of("SALE_OUT", "SALE_CONSUMPTION")
        )) {
            exits.merge(movement.getInventoryItemId(), movement.getQuantity(), BigDecimal::add);
        }
        return exits;
    }

    record ItemMoment(UUID itemId, Instant moment) {
    }
}
