package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.modules.inventory.internal.warehouse.application.StockPlaces;
import com.restaurant.app.modules.inventory.internal.warehouse.domain.StoredProduct;
import com.restaurant.app.modules.inventory.internal.warehouse.domain.TransferLine;
import com.restaurant.app.modules.inventory.internal.warehouse.domain.TransferOrder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** El stock de cada lugar, leído y movido con el mismo libro que usan las ventas y las compras. */
@Component
class LedgerStockPlaces implements StockPlaces {

    private final StockLedgerEngine ledger;
    private final BranchStockRepository stockRepository;
    private final InventoryLotRepository lotRepository;
    private final InventoryItemRepository itemRepository;
    private final KardexMovementRepository movementRepository;

    LedgerStockPlaces(
        StockLedgerEngine ledger,
        BranchStockRepository stockRepository,
        InventoryLotRepository lotRepository,
        InventoryItemRepository itemRepository,
        KardexMovementRepository movementRepository
    ) {
        this.ledger = ledger;
        this.stockRepository = stockRepository;
        this.lotRepository = lotRepository;
        this.itemRepository = itemRepository;
        this.movementRepository = movementRepository;
    }

    @Override
    public List<StoredProduct> productsIn(UUID tenantId, UUID branchId, UUID warehouseId) {
        List<BranchStock> stocks = stockRepository.findByTenantIdAndBranchIdAndWarehouseId(tenantId, branchId, warehouseId)
            .stream()
            .filter(s -> s.getCurrentQuantity() != null && s.getCurrentQuantity().signum() != 0)
            .toList();
        if (stocks.isEmpty()) {
            return List.of();
        }
        Map<UUID, InventoryItem> items = itemRepository
            .findByTenantIdAndIdIn(tenantId, stocks.stream().map(BranchStock::getInventoryItemId).toList())
            .stream()
            .filter(i -> !i.isDeleted())
            .collect(Collectors.toMap(InventoryItem::getId, Function.identity()));
        Map<UUID, List<StoredProduct.Lot>> lots = lotRepository
            .findByTenantIdAndBranchIdAndWarehouseIdAndCurrentQuantityGreaterThanOrderByExpirationDateAscCreatedAtAsc(
                tenantId, branchId, warehouseId, BigDecimal.ZERO)
            .stream()
            .collect(Collectors.groupingBy(
                InventoryLot::getInventoryItemId,
                Collectors.mapping(
                    l -> new StoredProduct.Lot(l.getLotCode(), l.getExpirationDate(), l.getCurrentQuantity()),
                    Collectors.toList())));

        return stocks.stream()
            .filter(s -> items.containsKey(s.getInventoryItemId()))
            .map(s -> {
                InventoryItem item = items.get(s.getInventoryItemId());
                return new StoredProduct(
                    item.getId(),
                    item.getCode(),
                    item.getName(),
                    item.getUnit(),
                    s.getCurrentQuantity(),
                    lots.getOrDefault(item.getId(), List.of()));
            })
            .sorted(Comparator.comparing(StoredProduct::itemName, String.CASE_INSENSITIVE_ORDER))
            .toList();
    }

    @Override
    public void reserve(TransferOrder order) {
        UUID tenantId = order.source().tenantId();
        List<UUID> itemIds = order.lines().stream().map(TransferLine::inventoryItemId).toList();
        long known = itemRepository.findByTenantIdAndIdIn(tenantId, itemIds).stream()
            .filter(i -> !i.isDeleted())
            .count();
        if (known != itemIds.size()) {
            throw new EntityNotFoundException("Uno de los productos no existe en el inventario");
        }
        ledger.lockForTransfer(
            tenantId,
            order.source().branchId(),
            order.source().id(),
            order.destination().id(),
            Set.copyOf(itemIds));
    }

    @Override
    public boolean alreadyMoved(UUID tenantId, UUID requestId) {
        return movementRepository.existsByTenantIdAndReferenceIdAndMovementType(
            tenantId, requestId, StockLedgerEngine.TRANSFER_OUT);
    }

    @Override
    public void linkToShift(UUID tenantId, UUID requestId, UUID shiftId, UUID authorizationId) {
        movementRepository.linkToShift(tenantId, requestId, shiftId, authorizationId);
    }

    @Override
    public void markAutomatic(UUID tenantId, UUID requestId) {
        movementRepository.markAutomatic(tenantId, requestId);
    }

    @Override
    public void move(TransferOrder order, String notes, UUID userId) {
        UUID tenantId = order.source().tenantId();
        UUID branchId = order.source().branchId();
        String detail = notes == null || notes.isBlank() ? "" : " · " + notes.trim();
        String note = order.source().name() + " → " + order.destination().name() + detail;

        List<StockLedgerEngine.OutboundResult> taken = ledger.processOutboundBatch(
            tenantId,
            branchId,
            order.source().id(),
            order.lines().stream()
                .map(line -> new StockLedgerEngine.OutboundCommand(
                    line.inventoryItemId(), line.quantity(), null, StockLedgerEngine.TRANSFER_OUT,
                    null, note, false, false))
                .toList(),
            order.requestId(),
            userId);

        List<StockLedgerEngine.InboundCommand> arrivals = new ArrayList<>();
        for (StockLedgerEngine.OutboundResult result : taken) {
            for (StockLedgerEngine.MovedSlice slice : result.slices()) {
                arrivals.add(new StockLedgerEngine.InboundCommand(
                    result.inventoryItemId(),
                    slice.quantity(),
                    slice.unitCost(),
                    slice.unitCost().multiply(slice.quantity()),
                    slice.lotCode(),
                    slice.expirationDate(),
                    StockLedgerEngine.TRANSFER_IN,
                    null,
                    note,
                    slice.receivedDate()));
            }
        }
        ledger.processInboundBatch(tenantId, branchId, order.destination().id(), arrivals, order.requestId(), userId);
    }
}
