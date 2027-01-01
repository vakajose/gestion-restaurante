package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.modules.inventory.internal.countercount.application.CounterStock;
import com.restaurant.app.modules.inventory.internal.orderstock.application.StockHistory;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** El mostrador visto por su conteo, sobre el mismo libro que usan las ventas y las compras. */
@Component
class LedgerCounterStock implements CounterStock {

    private static final String ADJUSTMENT = "PHYSICAL_COUNT_ADJUSTMENT";
    private static final String NOTE = "Diferencia del conteo de mostrador";

    private final StockLedgerEngine ledger;
    private final BranchStockRepository stockRepository;
    private final InventoryItemRepository itemRepository;
    private final StockHistory history;

    LedgerCounterStock(
        StockLedgerEngine ledger,
        BranchStockRepository stockRepository,
        InventoryItemRepository itemRepository,
        StockHistory history
    ) {
        this.ledger = ledger;
        this.stockRepository = stockRepository;
        this.itemRepository = itemRepository;
        this.history = history;
    }

    @Override
    public Map<UUID, BigDecimal> quantities(UUID tenantId, UUID branchId, UUID warehouseId) {
        return stockRepository.findByTenantIdAndBranchIdAndWarehouseId(tenantId, branchId, warehouseId).stream()
            .filter(stock -> stock.getCurrentQuantity() != null)
            .collect(Collectors.toMap(
                BranchStock::getInventoryItemId, BranchStock::getCurrentQuantity, BigDecimal::add));
    }

    @Override
    public Map<UUID, Product> products(UUID tenantId, Collection<UUID> itemIds) {
        return itemRepository.findByTenantIdAndIdIn(tenantId, List.copyOf(itemIds)).stream()
            .collect(Collectors.toMap(
                InventoryItem::getId,
                item -> new Product(item.getCode(), item.getName(), item.getUnit())));
    }

    @Override
    public Set<UUID> countedByHandSince(UUID tenantId, UUID branchId, Set<UUID> itemIds, Instant since) {
        return history.lastCountsAfter(tenantId, branchId, itemIds, since).keySet();
    }

    @Override
    public void adjust(
        UUID tenantId,
        UUID branchId,
        UUID warehouseId,
        UUID shiftId,
        Map<UUID, BigDecimal> differences,
        UUID userId
    ) {
        Map<UUID, InventoryItem> items = itemRepository
            .findByTenantIdAndIdIn(tenantId, List.copyOf(differences.keySet())).stream()
            .collect(Collectors.toMap(InventoryItem::getId, Function.identity()));

        List<StockLedgerEngine.OutboundCommand> missing = new ArrayList<>();
        List<StockLedgerEngine.InboundCommand> surplus = new ArrayList<>();
        differences.forEach((itemId, difference) -> {
            if (difference.signum() < 0) {
                missing.add(new StockLedgerEngine.OutboundCommand(
                    itemId, difference.negate(), null, ADJUSTMENT, null, NOTE, true, true));
            } else {
                BigDecimal unitCost = stockRepository
                    .findByTenantIdAndBranchIdAndWarehouseIdAndInventoryItemId(tenantId, branchId, warehouseId, itemId)
                    .map(BranchStock::getAverageUnitCost)
                    .orElseGet(() -> items.get(itemId).getBaseUnitCost());
                surplus.add(new StockLedgerEngine.InboundCommand(
                    itemId, difference, unitCost, unitCost.multiply(difference), null, null, ADJUSTMENT, null, NOTE,
                    null));
            }
        });
        // El turno como referencia distingue este ajuste de uno manual, que sí da por contado el producto.
        if (!missing.isEmpty()) {
            ledger.processOutboundBatch(tenantId, branchId, warehouseId, missing, shiftId, userId);
        }
        if (!surplus.isEmpty()) {
            ledger.processInboundBatch(tenantId, branchId, warehouseId, surplus, shiftId, userId);
        }
    }
}
