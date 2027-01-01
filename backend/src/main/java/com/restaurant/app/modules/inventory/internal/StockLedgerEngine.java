package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.common.exception.InsufficientStockException;
import com.restaurant.app.core.common.exception.ResourceConflictException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.core.inventory.api.InventoryCostChangedEvent;
import com.restaurant.app.modules.inventory.internal.warehouse.application.SalesCounters;
import com.restaurant.app.modules.company.api.BranchPublicApi;
import com.restaurant.app.modules.configuration.api.ConfigurationPublicApi;
import com.restaurant.app.modules.configuration.api.SystemParameter;
import com.restaurant.app.modules.inventory.api.InventoryLotStatus;
import com.restaurant.app.modules.inventory.api.MovementReason;
import com.restaurant.app.modules.inventory.api.RotationPolicy;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional
class StockLedgerEngine {

    private static final String DEFAULT_TIMEZONE = "America/La_Paz";
    static final String TRANSFER_IN = "TRANSFER_IN";
    static final String TRANSFER_OUT = "TRANSFER_OUT";

    private final InventoryItemRepository inventoryItemRepository;
    private final BranchStockRepository branchStockRepository;
    private final InventoryLotRepository inventoryLotRepository;
    private final KardexMovementRepository kardexMovementRepository;
    private final BranchStockEnsureHelper branchStockEnsureHelper;
    private final SalesCounters salesCounters;
    private final List<LotAllocationStrategy> lotAllocationStrategies;
    private final List<StockValuationStrategy> valuationStrategies;
    private final ObjectProvider<BranchPublicApi> branchPublicApiProvider;
    private final ObjectProvider<ConfigurationPublicApi> configurationPublicApiProvider;
    private final ObjectProvider<ApplicationEventPublisher> eventPublisherProvider;
    private final EntityManager entityManager;

    StockLedgerEngine(
        InventoryItemRepository inventoryItemRepository,
        BranchStockRepository branchStockRepository,
        InventoryLotRepository inventoryLotRepository,
        KardexMovementRepository kardexMovementRepository,
        BranchStockEnsureHelper branchStockEnsureHelper,
        SalesCounters salesCounters,
        List<LotAllocationStrategy> lotAllocationStrategies,
        List<StockValuationStrategy> valuationStrategies,
        ObjectProvider<BranchPublicApi> branchPublicApiProvider,
        ObjectProvider<ConfigurationPublicApi> configurationPublicApiProvider,
        ObjectProvider<ApplicationEventPublisher> eventPublisherProvider,
        EntityManager entityManager
    ) {
        this.inventoryItemRepository = inventoryItemRepository;
        this.branchStockRepository = branchStockRepository;
        this.inventoryLotRepository = inventoryLotRepository;
        this.kardexMovementRepository = kardexMovementRepository;
        this.branchStockEnsureHelper = branchStockEnsureHelper;
        this.salesCounters = salesCounters;
        this.lotAllocationStrategies = lotAllocationStrategies != null ? List.copyOf(lotAllocationStrategies) : List.of();
        this.valuationStrategies = valuationStrategies != null ? List.copyOf(valuationStrategies) : List.of();
        this.branchPublicApiProvider = branchPublicApiProvider;
        this.configurationPublicApiProvider = configurationPublicApiProvider;
        this.eventPublisherProvider = eventPublisherProvider;
        this.entityManager = entityManager;
    }

    InboundResult recordInitialStock(
        UUID tenantId,
        UUID branchId,
        InventoryItem item,
        BigDecimal quantity,
        BigDecimal unitCost,
        String lotCode,
        LocalDate expirationDate,
        UUID userId
    ) {
        if (kardexMovementRepository.existsByTenantIdAndBranchIdAndInventoryItemId(tenantId, branchId, item.getId())) {
            throw new ResourceConflictException(
                "El artículo '" + item.getCode() + "' ya cuenta con movimientos registrados en esta sucursal."
            );
        }
        BigDecimal qty = quantity.setScale(4, RoundingMode.HALF_UP);
        BigDecimal cost = unitCost != null ? unitCost.setScale(4, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        InboundCommand cmd = new InboundCommand(
            item.getId(),
            qty,
            cost,
            cost.multiply(qty),
            lotCode,
            expirationDate,
            "INITIAL_STOCK",
            null,
            "Carga de stock inicial"
        );
        List<InboundResult> results = processInboundBatch(tenantId, branchId, List.of(cmd), null, userId);
        return results.getFirst();
    }

    /** Sin lugar indicado, la entrada llega al mostrador de venta. */
    List<InboundResult> processInboundBatch(
        UUID tenantId,
        UUID branchId,
        List<InboundCommand> commands,
        UUID referenceId,
        UUID userId
    ) {
        return processInboundBatch(tenantId, branchId, null, commands, referenceId, userId);
    }

    List<InboundResult> processInboundBatch(
        UUID tenantId,
        UUID branchId,
        UUID requestedWarehouseId,
        List<InboundCommand> commands,
        UUID referenceId,
        UUID userId
    ) {
        if (commands == null || commands.isEmpty()) {
            return List.of();
        }
        UUID warehouseId = placeOrSalesPoint(tenantId, branchId, requestedWarehouseId);

        Set<UUID> sortedItemIds = commands.stream()
            .map(InboundCommand::inventoryItemId)
            .collect(Collectors.toCollection(TreeSet::new));

        branchStockEnsureHelper.ensureRowsExist(tenantId, branchId, warehouseId, sortedItemIds);
        Map<UUID, BranchStock> lockedStocks = lockBranchStocks(tenantId, branchId, warehouseId, sortedItemIds);
        Map<UUID, InventoryItem> itemsById = lockItems(tenantId, sortedItemIds);

        LocalDate branchToday = resolveBranchToday(branchId);
        ValuationMethod valuationMethod = resolveValuationMethod(tenantId);
        StockValuationStrategy valuationStrategy = getValuationStrategy(valuationMethod);

        // Orden determinístico por inventoryItemId ASC preservando secuencia relativa de líneas del mismo ítem
        List<IndexedCommand<InboundCommand>> ordered = indexAndSortInbound(commands);
        Map<Integer, InboundResult> resultsByIndex = new HashMap<>();

        boolean anyCostUpdated = false;
        for (IndexedCommand<InboundCommand> entry : ordered) {
            InboundCommand cmd = entry.command();
            InventoryItem item = itemsById.get(cmd.inventoryItemId());
            if (item == null) {
                throw new EntityNotFoundException("Ítem de inventario", cmd.inventoryItemId());
            }
            BranchStock stock = lockedStocks.get(cmd.inventoryItemId());

            BigDecimal qty = cmd.quantity().setScale(4, RoundingMode.HALF_UP);
            BigDecimal prevQty = stock.getCurrentQuantity() != null ? stock.getCurrentQuantity() : BigDecimal.ZERO;
            BigDecimal prevAvgCost = stock.getAverageUnitCost() != null ? stock.getAverageUnitCost() : BigDecimal.ZERO;

            BigDecimal resolvedUnitCost;
            if (cmd.unitCost() != null) {
                resolvedUnitCost = cmd.unitCost().setScale(4, RoundingMode.HALF_UP);
            } else if (prevAvgCost.compareTo(BigDecimal.ZERO) > 0) {
                resolvedUnitCost = prevAvgCost;
            } else {
                resolvedUnitCost = item.getBaseUnitCost() != null ? item.getBaseUnitCost() : BigDecimal.ZERO;
            }
            BigDecimal exactLineValue = cmd.exactLineValue() != null
                ? cmd.exactLineValue()
                : resolvedUnitCost.multiply(qty);

            InventoryLot affectedLot = null;
            if (item.isTrackLots()) {
                affectedLot = upsertLotOnInbound(
                    tenantId,
                    branchId,
                    warehouseId,
                    item,
                    qty,
                    resolvedUnitCost,
                    exactLineValue,
                    cmd.lotCode(),
                    cmd.expirationDate(),
                    cmd.receivedDate() != null ? cmd.receivedDate() : branchToday,
                    branchToday,
                    // Solo una compra deja su carga en el lote; un traslado no es una carga.
                    TRANSFER_IN.equals(cmd.movementType()) ? null : referenceId
                );
            }

            List<InventoryLot> activeLotsAfter = (valuationMethod == ValuationMethod.LOT_ACTUAL_COST && item.isTrackLots())
                ? inventoryLotRepository.findActiveLotsForUpdate(tenantId, branchId, warehouseId, item.getId())
                : List.of();

            StockValuationStrategy.InboundValuationResult valResult = valuationStrategy.valueInbound(
                prevQty,
                prevAvgCost,
                qty,
                resolvedUnitCost,
                exactLineValue,
                activeLotsAfter
            );

            BigDecimal newBranchQty = prevQty.add(qty).setScale(4, RoundingMode.HALF_UP);
            stock.setCurrentQuantity(newBranchQty);
            stock.setAverageUnitCost(valResult.newAverageUnitCost());
            branchStockRepository.saveAndFlush(stock);

            BigDecimal totalCost = exactLineValue.setScale(2, RoundingMode.HALF_UP);
            KardexMovement movement = new KardexMovement(
                tenantId,
                branchId,
                warehouseId,
                item.getId(),
                cmd.movementType(),
                qty,
                resolvedUnitCost,
                totalCost,
                newBranchQty,
                referenceId,
                Instant.now(),
                userId
            );
            movement.setLotId(affectedLot != null ? affectedLot.getId() : null);
            movement.setMovementReason(cmd.movementReason() != null ? cmd.movementReason().name() : null);
            movement.setNotes(trimToNull(cmd.notes(), 500));
            KardexMovement savedMovement = kardexMovementRepository.save(movement);

            // Un traslado no cambia lo que cuesta el artículo: solo dónde está.
            boolean moved = TRANSFER_IN.equals(cmd.movementType());
            syncInventoryItemTotals(tenantId, item, moved ? null : valResult.newAverageUnitCost());
            anyCostUpdated = anyCostUpdated || !moved;

            resultsByIndex.put(entry.index(), new InboundResult(
                item.getId(),
                savedMovement.getId(),
                affectedLot != null ? affectedLot.getId() : null,
                affectedLot != null ? affectedLot.getLotCode() : null,
                affectedLot != null ? affectedLot.getExpirationDate() : cmd.expirationDate(),
                resolvedUnitCost,
                totalCost,
                newBranchQty,
                valResult.newAverageUnitCost()
            ));
        }

        if (anyCostUpdated) {
            publishCostChanged(tenantId, branchId);
        }

        List<InboundResult> orderedResults = new ArrayList<>(commands.size());
        for (int i = 0; i < commands.size(); i++) {
            orderedResults.add(resultsByIndex.get(i));
        }
        return orderedResults;
    }

    /** Reserva de una vez, y siempre en el mismo orden, todo lo que tocará un pedido de varias líneas. */
    void lockForOrder(UUID tenantId, UUID branchId, Set<UUID> itemIds) {
        if (itemIds.isEmpty()) {
            return;
        }
        Set<UUID> sortedItemIds = new TreeSet<>(itemIds);
        UUID warehouseId = salesCounters.salesPointOf(tenantId, branchId);
        branchStockEnsureHelper.ensureRowsExist(tenantId, branchId, warehouseId, sortedItemIds);
        lockBranchStocks(tenantId, branchId, warehouseId, sortedItemIds);
        lockItems(tenantId, sortedItemIds);
    }

    /** Reserva el stock de dos lugares, siempre en el mismo orden, antes de trasladar entre ellos. */
    void lockForTransfer(UUID tenantId, UUID branchId, UUID sourceId, UUID destinationId, Set<UUID> itemIds) {
        Set<UUID> sortedItemIds = new TreeSet<>(itemIds);
        for (UUID warehouseId : new TreeSet<>(Set.of(sourceId, destinationId))) {
            branchStockEnsureHelper.ensureRowsExist(tenantId, branchId, warehouseId, sortedItemIds);
            lockBranchStocks(tenantId, branchId, warehouseId, sortedItemIds);
        }
        lockItems(tenantId, sortedItemIds);
    }

    /** Sin lugar indicado sale del mostrador de venta, o del lugar del lote que se pide. */
    List<OutboundResult> processOutboundBatch(
        UUID tenantId,
        UUID branchId,
        List<OutboundCommand> commands,
        UUID referenceId,
        UUID userId
    ) {
        return processOutboundBatch(tenantId, branchId, null, commands, referenceId, userId);
    }

    List<OutboundResult> processOutboundBatch(
        UUID tenantId,
        UUID branchId,
        UUID requestedWarehouseId,
        List<OutboundCommand> commands,
        UUID referenceId,
        UUID userId
    ) {
        if (commands == null || commands.isEmpty()) {
            return List.of();
        }
        UUID warehouseId = requestedWarehouseId != null
            ? requestedWarehouseId
            : placeOfRequestedLot(tenantId, commands)
                .orElseGet(() -> salesCounters.salesPointOf(tenantId, branchId));

        Set<UUID> sortedItemIds = commands.stream()
            .map(OutboundCommand::inventoryItemId)
            .collect(Collectors.toCollection(TreeSet::new));

        branchStockEnsureHelper.ensureRowsExist(tenantId, branchId, warehouseId, sortedItemIds);
        Map<UUID, BranchStock> lockedStocks = lockBranchStocks(tenantId, branchId, warehouseId, sortedItemIds);
        Map<UUID, InventoryItem> itemsById = lockItems(tenantId, sortedItemIds);

        LocalDate branchToday = resolveBranchToday(branchId);
        ValuationMethod valuationMethod = resolveValuationMethod(tenantId);
        ExpiredLotPolicy expiredLotPolicy = resolveExpiredLotPolicy(tenantId, branchId);
        StockValuationStrategy valuationStrategy = getValuationStrategy(valuationMethod);

        List<IndexedCommand<OutboundCommand>> ordered = indexAndSortOutbound(commands);
        Map<Integer, OutboundResult> resultsByIndex = new HashMap<>();

        boolean anyCostChanged = false;
        for (IndexedCommand<OutboundCommand> entry : ordered) {
            OutboundCommand cmd = entry.command();
            InventoryItem item = itemsById.get(cmd.inventoryItemId());
            if (item == null) {
                throw new EntityNotFoundException("Ítem de inventario", cmd.inventoryItemId());
            }
            BranchStock stock = lockedStocks.get(cmd.inventoryItemId());
            BigDecimal prevQty = stock.getCurrentQuantity() != null ? stock.getCurrentQuantity() : BigDecimal.ZERO;
            BigDecimal prevAvgCost = stock.getAverageUnitCost() != null ? stock.getAverageUnitCost() : BigDecimal.ZERO;
            BigDecimal neededQty = cmd.quantity().setScale(4, RoundingMode.HALF_UP);

            LotAllocationStrategy.LotAllocationResult allocation = allocateOutboundSlices(
                tenantId,
                branchId,
                warehouseId,
                item,
                stock,
                cmd,
                neededQty,
                branchToday,
                expiredLotPolicy
            );

            // Descontar en lotes asignados
            Map<UUID, InventoryLot> lockedLotsMap = new HashMap<>();
            if (item.isTrackLots()) {
                List<InventoryLot> activeLots = inventoryLotRepository.findActiveLotsForUpdate(tenantId, branchId, warehouseId, item.getId());
                for (InventoryLot l : activeLots) {
                    lockedLotsMap.put(l.getId(), l);
                }
                if (cmd.explicitLotId() != null && !lockedLotsMap.containsKey(cmd.explicitLotId())) {
                    inventoryLotRepository.findByIdAndTenantIdForUpdate(tenantId, cmd.explicitLotId())
                        .ifPresent(l -> lockedLotsMap.put(l.getId(), l));
                }
            }

            boolean isExpiredWriteOff = cmd.movementReason() == MovementReason.EXPIRED_WRITE_OFF;
            for (LotAllocationStrategy.LotSlice slice : allocation.slices()) {
                if (slice.lotId() != null) {
                    InventoryLot lot = lockedLotsMap.get(slice.lotId());
                    if (lot != null) {
                        BigDecimal rem = lot.getCurrentQuantity().subtract(slice.quantity()).setScale(4, RoundingMode.HALF_UP);
                        lot.setCurrentQuantity(rem.max(BigDecimal.ZERO));
                        if (lot.getCurrentQuantity().compareTo(BigDecimal.ZERO) <= 0) {
                            lot.setStatus(isExpiredWriteOff ? InventoryLotStatus.WRITTEN_OFF : InventoryLotStatus.DEPLETED);
                        }
                        inventoryLotRepository.saveAndFlush(lot);
                    }
                }
            }

            List<InventoryLot> remainingActiveLots = (valuationMethod == ValuationMethod.LOT_ACTUAL_COST && item.isTrackLots())
                ? lockedLotsMap.values().stream()
                    .filter(l -> l.getCurrentQuantity() != null && l.getCurrentQuantity().compareTo(BigDecimal.ZERO) > 0)
                    .toList()
                : List.of();

            StockValuationStrategy.OutboundValuationResult valResult = valuationStrategy.valueOutbound(
                prevAvgCost,
                allocation.slices(),
                remainingActiveLots
            );

            if (valResult.newAverageUnitCost().compareTo(prevAvgCost) != 0) {
                anyCostChanged = true;
            }

            BigDecimal runningBalance = prevQty;
            List<UUID> movementIds = new ArrayList<>();
            List<UUID> lotIds = new ArrayList<>();
            List<MovedSlice> moved = new ArrayList<>();
            for (StockValuationStrategy.ValuedSlice vs : valResult.valuedSlices()) {
                runningBalance = runningBalance.subtract(vs.quantity()).setScale(4, RoundingMode.HALF_UP);
                KardexMovement movement = new KardexMovement(
                    tenantId,
                    branchId,
                    warehouseId,
                    item.getId(),
                    cmd.movementType(),
                    vs.quantity(),
                    vs.unitCost(),
                    vs.totalCost(),
                    runningBalance,
                    referenceId,
                    Instant.now(),
                    userId
                );
                movement.setLotId(vs.lotId());
                movement.setMovementReason(cmd.movementReason() != null ? cmd.movementReason().name() : null);
                movement.setNotes(trimToNull(cmd.notes(), 500));
                KardexMovement savedMov = kardexMovementRepository.save(movement);
                movementIds.add(savedMov.getId());
                if (vs.lotId() != null) {
                    lotIds.add(vs.lotId());
                }
                InventoryLot lot = vs.lotId() != null ? lockedLotsMap.get(vs.lotId()) : null;
                moved.add(new MovedSlice(
                    lot != null ? lot.getLotCode() : null,
                    lot != null ? lot.getExpirationDate() : null,
                    lot != null ? lot.getReceivedDate() : null,
                    vs.quantity(),
                    vs.unitCost()
                ));
            }

            stock.setCurrentQuantity(runningBalance);
            stock.setAverageUnitCost(valResult.newAverageUnitCost());
            branchStockRepository.saveAndFlush(stock);

            BigDecimal updatedCostForItem = valuationMethod == ValuationMethod.LOT_ACTUAL_COST
                ? valResult.newAverageUnitCost()
                : null;
            boolean transfer = TRANSFER_OUT.equals(cmd.movementType());
            syncInventoryItemTotals(tenantId, item, transfer ? null : updatedCostForItem);

            resultsByIndex.put(entry.index(), new OutboundResult(
                item.getId(),
                movementIds,
                lotIds,
                runningBalance,
                valResult.newAverageUnitCost(),
                allocation.warnings(),
                moved
            ));
        }

        if (anyCostChanged) {
            publishCostChanged(tenantId, branchId);
        }

        List<OutboundResult> orderedResults = new ArrayList<>(commands.size());
        for (int i = 0; i < commands.size(); i++) {
            orderedResults.add(resultsByIndex.get(i));
        }
        return orderedResults;
    }

    Map<UUID, UUID> applyPhysicalCountAdjustments(
        UUID tenantId,
        UUID branchId,
        UUID requestedWarehouseId,
        List<CountAdjustmentCommand> commands,
        UUID sessionId,
        UUID userId
    ) {
        if (commands == null || commands.isEmpty()) {
            return Map.of();
        }

        Set<UUID> sortedItemIds = commands.stream()
            .map(CountAdjustmentCommand::inventoryItemId)
            .collect(Collectors.toCollection(TreeSet::new));

        UUID warehouseId = placeOrSalesPoint(tenantId, branchId, requestedWarehouseId);
        branchStockEnsureHelper.ensureRowsExist(tenantId, branchId, warehouseId, sortedItemIds);
        lockBranchStocks(tenantId, branchId, warehouseId, sortedItemIds);
        lockItems(tenantId, sortedItemIds);

        List<CountAdjustmentCommand> sortedCommands = commands.stream()
            .sorted(Comparator.comparing(CountAdjustmentCommand::inventoryItemId)
                .thenComparing(CountAdjustmentCommand::lotId, Comparator.nullsFirst(Comparator.naturalOrder())))
            .toList();

        Map<UUID, UUID> movementIdByLineId = new LinkedHashMap<>();
        for (CountAdjustmentCommand cmd : sortedCommands) {
            if (cmd.varianceQuantity().compareTo(BigDecimal.ZERO) > 0) {
                String lotCode = null;
                LocalDate expirationDate = null;
                if (cmd.lotId() != null) {
                    InventoryLot lot = inventoryLotRepository.findByIdAndTenantIdForUpdate(tenantId, cmd.lotId())
                        .orElseThrow(() -> new EntityNotFoundException("Lote de inventario", cmd.lotId()));
                    lotCode = lot.getLotCode();
                    expirationDate = lot.getExpirationDate();
                }
                List<InboundResult> res = processInboundBatch(
                    tenantId,
                    branchId,
                    warehouseId,
                    List.of(new InboundCommand(
                        cmd.inventoryItemId(),
                        cmd.varianceQuantity(),
                        cmd.unitCostSnapshot(),
                        cmd.varianceQuantity().multiply(cmd.unitCostSnapshot()),
                        lotCode,
                        expirationDate,
                        "PHYSICAL_COUNT_ADJUSTMENT",
                        null,
                        cmd.notes()
                    )),
                    sessionId,
                    userId
                );
                movementIdByLineId.put(cmd.countLineId(), res.getFirst().kardexMovementId());
            } else if (cmd.varianceQuantity().compareTo(BigDecimal.ZERO) < 0) {
                List<OutboundResult> res = processOutboundBatch(
                    tenantId,
                    branchId,
                    warehouseId,
                    List.of(new OutboundCommand(
                        cmd.inventoryItemId(),
                        cmd.varianceQuantity().abs(),
                        cmd.lotId(),
                        "PHYSICAL_COUNT_ADJUSTMENT",
                        null,
                        cmd.notes(),
                        false,
                        true
                    )),
                    sessionId,
                    userId
                );
                movementIdByLineId.put(cmd.countLineId(), res.getFirst().kardexMovementIds().getFirst());
            }
        }
        return movementIdByLineId;
    }

    private LotAllocationStrategy.LotAllocationResult allocateOutboundSlices(
        UUID tenantId,
        UUID branchId,
        UUID warehouseId,
        InventoryItem item,
        BranchStock stock,
        OutboundCommand cmd,
        BigDecimal neededQty,
        LocalDate branchToday,
        ExpiredLotPolicy expiredLotPolicy
    ) {
        if (cmd.explicitLotId() != null) {
            InventoryLot lot = inventoryLotRepository.findByIdAndTenantIdForUpdate(tenantId, cmd.explicitLotId())
                .orElseThrow(() -> new EntityNotFoundException("Lote de inventario", cmd.explicitLotId()));
            if (!branchId.equals(lot.getBranchId()) || !warehouseId.equals(lot.getWarehouseId())
                || !item.getId().equals(lot.getInventoryItemId())) {
                throw new EntityNotFoundException("Lote de inventario", cmd.explicitLotId());
            }
            if (lot.getCurrentQuantity().compareTo(neededQty) < 0) {
                throw new InsufficientStockException(
                    "Stock insuficiente en el lote '" + lot.getLotCode() + "'. Requerido: " + neededQty
                    + ", disponible: " + lot.getCurrentQuantity()
                );
            }
            boolean isExpired = lot.getExpirationDate() != null && lot.getExpirationDate().isBefore(branchToday);
            return new LotAllocationStrategy.LotAllocationResult(
                List.of(new LotAllocationStrategy.LotSlice(
                    lot.getId(),
                    lot.getLotCode(),
                    neededQty,
                    lot.getUnitCost(),
                    false,
                    isExpired
                )),
                List.of()
            );
        }

        if (!item.isTrackLots()) {
            BigDecimal currentQty = stock.getCurrentQuantity() != null ? stock.getCurrentQuantity() : BigDecimal.ZERO;
            if (currentQty.compareTo(neededQty) < 0 && !cmd.allowNegative()) {
                throw new InsufficientStockException(
                    "Stock insuficiente para '" + item.getName() + "'. Requerido: " + neededQty
                    + ", disponible: " + currentQty
                );
            }
            LotAllocationStrategy noLotStrategy = getLotAllocationStrategy(RotationPolicy.NONE);
            return noLotStrategy.allocate(new LotAllocationStrategy.LotAllocationContext(
                item, List.of(), neededQty, branchToday, expiredLotPolicy, cmd.allowNegative(), cmd.allowExpiredExplicitly()
            ));
        }

        List<InventoryLot> lockedActiveLots =
            inventoryLotRepository.findActiveLotsForUpdate(tenantId, branchId, warehouseId, item.getId());
        if (cmd.movementReason() == MovementReason.EXPIRED_WRITE_OFF) {
            List<InventoryLot> expiredLots = lockedActiveLots.stream()
                .filter(l -> l.getExpirationDate() != null && l.getExpirationDate().isBefore(branchToday))
                .sorted(Comparator.comparing(InventoryLot::getExpirationDate)
                    .thenComparing(InventoryLot::getReceivedDate, Comparator.nullsLast(Comparator.naturalOrder()))
                    .thenComparing(InventoryLot::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
            BigDecimal totalExpired = expiredLots.stream()
                .map(InventoryLot::getCurrentQuantity)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
            if (totalExpired.compareTo(neededQty) < 0) {
                throw new InsufficientStockException(
                    "No existe suficiente stock vencido para dar de baja en '" + item.getName()
                    + "'. Solicitado: " + neededQty + ", vencido disponible: " + totalExpired
                );
            }
            List<LotAllocationStrategy.LotSlice> slices = new ArrayList<>();
            BigDecimal rem = neededQty;
            for (InventoryLot lot : expiredLots) {
                if (rem.compareTo(BigDecimal.ZERO) <= 0) {
                    break;
                }
                BigDecimal take = lot.getCurrentQuantity().min(rem).setScale(4, RoundingMode.HALF_UP);
                slices.add(new LotAllocationStrategy.LotSlice(
                    lot.getId(), lot.getLotCode(), take, lot.getUnitCost(), false, true
                ));
                rem = rem.subtract(take).setScale(4, RoundingMode.HALF_UP);
            }
            return new LotAllocationStrategy.LotAllocationResult(slices, List.of());
        }

        RotationPolicy policy = item.getRotationPolicy() != null && item.getRotationPolicy() != RotationPolicy.NONE
            ? item.getRotationPolicy()
            : (item.isTrackExpiration() ? RotationPolicy.FEFO : RotationPolicy.FIFO);
        LotAllocationStrategy strategy = getLotAllocationStrategy(policy);
        return strategy.allocate(new LotAllocationStrategy.LotAllocationContext(
            item,
            lockedActiveLots,
            neededQty,
            branchToday,
            expiredLotPolicy,
            cmd.allowNegative(),
            cmd.allowExpiredExplicitly()
        ));
    }

    private InventoryLot upsertLotOnInbound(
        UUID tenantId,
        UUID branchId,
        UUID warehouseId,
        InventoryItem item,
        BigDecimal qty,
        BigDecimal unitCost,
        BigDecimal exactLineValue,
        String requestedLotCode,
        LocalDate expirationDate,
        LocalDate receivedDate,
        LocalDate branchToday,
        UUID batchLoadId
    ) {
        String effectiveLotCode = (requestedLotCode != null && !requestedLotCode.isBlank())
            ? truncate(requestedLotCode.trim().toUpperCase(Locale.ROOT), 80)
            : "AUTO-" + DateTimeFormatter.BASIC_ISO_DATE.format(branchToday);

        InventoryLot existing = inventoryLotRepository
            .findByCodeForUpdate(tenantId, branchId, warehouseId, item.getId(), effectiveLotCode)
            .orElse(null);

        if (existing != null) {
            BigDecimal prevLotQty = existing.getCurrentQuantity() != null ? existing.getCurrentQuantity() : BigDecimal.ZERO;
            BigDecimal prevLotCost = existing.getUnitCost() != null ? existing.getUnitCost() : BigDecimal.ZERO;
            BigDecimal newLotQty = prevLotQty.add(qty).setScale(4, RoundingMode.HALF_UP);
            BigDecimal updatedLotCost = prevLotQty.compareTo(BigDecimal.ZERO) > 0
                ? prevLotQty.multiply(prevLotCost).add(exactLineValue).divide(newLotQty, 4, RoundingMode.HALF_UP)
                : unitCost;

            existing.setInitialQuantity(existing.getInitialQuantity().add(qty).setScale(4, RoundingMode.HALF_UP));
            existing.setCurrentQuantity(newLotQty);
            existing.setUnitCost(updatedLotCost);
            if (expirationDate != null && existing.getExpirationDate() == null) {
                existing.setExpirationDate(expirationDate);
            }
            existing.setStatus(InventoryLotStatus.ACTIVE);
            if (batchLoadId != null) {
                existing.setBatchLoadId(batchLoadId);
            }
            return inventoryLotRepository.saveAndFlush(existing);
        }

        InventoryLot created = new InventoryLot(
            tenantId,
            branchId,
            warehouseId,
            item.getId(),
            effectiveLotCode,
            receivedDate,
            expirationDate,
            unitCost,
            qty,
            qty,
            InventoryLotStatus.ACTIVE,
            batchLoadId
        );
        return inventoryLotRepository.saveAndFlush(created);
    }

    private void syncInventoryItemTotals(UUID tenantId, InventoryItem item, BigDecimal updatedUnitCost) {
        BigDecimal totalAcrossBranches = branchStockRepository
            .sumQuantityByTenantIdAndInventoryItemId(tenantId, item.getId());
        item.setCurrentStock(totalAcrossBranches != null
            ? totalAcrossBranches.setScale(4, RoundingMode.HALF_UP)
            : BigDecimal.ZERO);
        if (updatedUnitCost != null) {
            item.setBaseUnitCost(updatedUnitCost.setScale(4, RoundingMode.HALF_UP));
        }
        inventoryItemRepository.save(item);
    }

    UUID salesPointOf(UUID tenantId, UUID branchId) {
        return salesCounters.salesPointOf(tenantId, branchId);
    }

    private UUID placeOrSalesPoint(UUID tenantId, UUID branchId, UUID warehouseId) {
        return warehouseId != null ? warehouseId : salesCounters.salesPointOf(tenantId, branchId);
    }

    private Optional<UUID> placeOfRequestedLot(UUID tenantId, List<OutboundCommand> commands) {
        return commands.stream()
            .map(OutboundCommand::explicitLotId)
            .filter(Objects::nonNull)
            .findFirst()
            .flatMap(lotId -> inventoryLotRepository.findByIdAndTenantId(lotId, tenantId))
            .map(InventoryLot::getWarehouseId);
    }

    private Map<UUID, BranchStock> lockBranchStocks(
        UUID tenantId, UUID branchId, UUID warehouseId, Set<UUID> sortedItemIds) {
        List<BranchStock> locked = branchStockRepository.findAllForUpdate(tenantId, branchId, warehouseId, sortedItemIds);
        return locked.stream()
            .collect(Collectors.toMap(BranchStock::getInventoryItemId, bs -> bs, (a, b) -> a, LinkedHashMap::new));
    }

    /**
     * El total de la empresa lo actualizan todas las sucursales: se bloquea antes de recalcularlo.
     * Se relee porque otro paso de la misma venta (la receta del plato) pudo cargar una versión anterior.
     */
    private Map<UUID, InventoryItem> lockItems(UUID tenantId, Set<UUID> itemIds) {
        List<InventoryItem> items = inventoryItemRepository.findByTenantIdAndIdIn(tenantId, itemIds).stream()
            .sorted(Comparator.comparing(InventoryItem::getId))
            .toList();
        items.forEach(item -> entityManager.refresh(item, LockModeType.PESSIMISTIC_WRITE));
        return items.stream().collect(Collectors.toMap(InventoryItem::getId, i -> i, (a, b) -> a));
    }

    private List<IndexedCommand<InboundCommand>> indexAndSortInbound(List<InboundCommand> commands) {
        List<IndexedCommand<InboundCommand>> indexed = new ArrayList<>(commands.size());
        for (int i = 0; i < commands.size(); i++) {
            indexed.add(new IndexedCommand<>(i, commands.get(i)));
        }
        indexed.sort(Comparator.comparing((IndexedCommand<InboundCommand> c) -> c.command().inventoryItemId())
            .thenComparingInt(IndexedCommand::index));
        return indexed;
    }

    private List<IndexedCommand<OutboundCommand>> indexAndSortOutbound(List<OutboundCommand> commands) {
        List<IndexedCommand<OutboundCommand>> indexed = new ArrayList<>(commands.size());
        for (int i = 0; i < commands.size(); i++) {
            indexed.add(new IndexedCommand<>(i, commands.get(i)));
        }
        indexed.sort(Comparator.comparing((IndexedCommand<OutboundCommand> c) -> c.command().inventoryItemId())
            .thenComparingInt(IndexedCommand::index));
        return indexed;
    }

    private LotAllocationStrategy getLotAllocationStrategy(RotationPolicy policy) {
        return lotAllocationStrategies.stream()
            .filter(s -> s.supports(policy))
            .findFirst()
            .orElseGet(NoLotAllocationStrategy::new);
    }

    private StockValuationStrategy getValuationStrategy(ValuationMethod method) {
        return valuationStrategies.stream()
            .filter(s -> s.supports(method))
            .findFirst()
            .orElseGet(WeightedAverageValuationStrategy::new);
    }

    LocalDate resolveBranchToday(UUID branchId) {
        return LocalDate.now(resolveBranchZone(branchId));
    }

    ZoneId resolveBranchZone(UUID branchId) {
        String tz = DEFAULT_TIMEZONE;
        BranchPublicApi branchApi = branchPublicApiProvider != null ? branchPublicApiProvider.getIfAvailable() : null;
        if (branchApi != null && branchId != null) {
            try {
                String resolved = branchApi.getBranchTimezone(branchId);
                if (resolved != null && !resolved.isBlank()) {
                    tz = resolved;
                }
            } catch (Exception ignored) {
                tz = DEFAULT_TIMEZONE;
            }
        }
        return ZoneId.of(tz);
    }

    ValuationMethod resolveValuationMethod(UUID tenantId) {
        ConfigurationPublicApi configApi = configurationPublicApiProvider != null
            ? configurationPublicApiProvider.getIfAvailable()
            : null;
        if (configApi == null) {
            return ValuationMethod.WEIGHTED_AVERAGE;
        }
        try {
            return ValuationMethod.fromString(
                configApi.getString(SystemParameter.INVENTORY_VALUATION_METHOD, null, tenantId)
            );
        } catch (Exception ignored) {
            return ValuationMethod.WEIGHTED_AVERAGE;
        }
    }

    ExpiredLotPolicy resolveExpiredLotPolicy(UUID tenantId, UUID branchId) {
        ConfigurationPublicApi configApi = configurationPublicApiProvider != null
            ? configurationPublicApiProvider.getIfAvailable()
            : null;
        if (configApi == null) {
            return ExpiredLotPolicy.BLOCK_AUTO_DISPATCH;
        }
        try {
            return ExpiredLotPolicy.fromString(
                configApi.getString(SystemParameter.INVENTORY_EXPIRED_LOT_POLICY, branchId, tenantId)
            );
        } catch (Exception ignored) {
            return ExpiredLotPolicy.BLOCK_AUTO_DISPATCH;
        }
    }

    private void publishCostChanged(UUID tenantId, UUID branchId) {
        ApplicationEventPublisher publisher = eventPublisherProvider != null ? eventPublisherProvider.getIfAvailable() : null;
        if (publisher != null) {
            publisher.publishEvent(new InventoryCostChangedEvent(tenantId, branchId));
        }
    }

    private String trimToNull(String val, int maxLen) {
        if (val == null || val.isBlank()) {
            return null;
        }
        return truncate(val.trim(), maxLen);
    }

    private String truncate(String val, int maxLen) {
        return val.length() > maxLen ? val.substring(0, maxLen) : val;
    }

    private record IndexedCommand<T>(int index, T command) {
    }

    void processOrderReversalBatch(
        UUID tenantId,
        UUID branchId,
        UUID orderId,
        Map<UUID, BigDecimal> qtyByItemId,
        String movementType,
        UUID userId
    ) {
        if (qtyByItemId == null || qtyByItemId.isEmpty()) {
            return;
        }
        Set<UUID> sortedItemIds = new TreeSet<>(qtyByItemId.keySet());
        UUID warehouseId = salesCounters.salesPointOf(tenantId, branchId);
        branchStockEnsureHelper.ensureRowsExist(tenantId, branchId, warehouseId, sortedItemIds);
        Map<UUID, BranchStock> lockedStocks = lockBranchStocks(tenantId, branchId, warehouseId, sortedItemIds);
        Map<UUID, InventoryItem> itemsById = lockItems(tenantId, sortedItemIds);

        LocalDate branchToday = resolveBranchToday(branchId);
        ValuationMethod valuationMethod = resolveValuationMethod(tenantId);
        boolean anyCostChanged = false;

        for (UUID itemId : sortedItemIds) {
            BigDecimal qtyToRestore = qtyByItemId.get(itemId);
            if (qtyToRestore == null || qtyToRestore.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            qtyToRestore = qtyToRestore.setScale(4, RoundingMode.HALF_UP);
            InventoryItem item = itemsById.get(itemId);
            if (item == null) {
                continue;
            }
            BranchStock stock = lockedStocks.get(itemId);
            BigDecimal prevQty = stock.getCurrentQuantity() != null ? stock.getCurrentQuantity() : BigDecimal.ZERO;
            BigDecimal prevAvgCost = stock.getAverageUnitCost() != null ? stock.getAverageUnitCost() : BigDecimal.ZERO;
            BigDecimal runningQty = prevQty;

            if (item.isTrackLots()) {
                List<KardexMovement> outboundLotMovs = kardexMovementRepository
                    .findByTenantIdAndBranchIdAndReferenceIdAndInventoryItemIdAndLotIdIsNotNullOrderByMovementDateDesc(
                        tenantId, branchId, orderId, itemId
                    );
                BigDecimal remaining = qtyToRestore;
                for (KardexMovement prevMov : outboundLotMovs) {
                    if (remaining.compareTo(BigDecimal.ZERO) <= 0) {
                        break;
                    }
                    if (!"SALE_OUT".equals(prevMov.getMovementType()) && !"SALE_CONSUMPTION".equals(prevMov.getMovementType())) {
                        continue;
                    }
                    BigDecimal restoreSlice = prevMov.getQuantity().min(remaining).setScale(4, RoundingMode.HALF_UP);
                    InventoryLot lot = inventoryLotRepository.findByIdAndTenantIdForUpdate(tenantId, prevMov.getLotId())
                        .orElse(null);
                    if (lot != null) {
                        lot.setCurrentQuantity(lot.getCurrentQuantity().add(restoreSlice).setScale(4, RoundingMode.HALF_UP));
                        if (lot.getCurrentQuantity().compareTo(BigDecimal.ZERO) > 0) {
                            lot.setStatus(InventoryLotStatus.ACTIVE);
                        }
                        inventoryLotRepository.saveAndFlush(lot);
                        BigDecimal movUnitCost = valuationMethod == ValuationMethod.LOT_ACTUAL_COST
                            ? lot.getUnitCost()
                            : prevAvgCost;
                        runningQty = runningQty.add(restoreSlice).setScale(4, RoundingMode.HALF_UP);
                        KardexMovement rev = new KardexMovement(
                            tenantId,
                            branchId,
                            lot.getWarehouseId(),
                            itemId,
                            movementType,
                            restoreSlice,
                            movUnitCost,
                            movUnitCost.multiply(restoreSlice).setScale(2, RoundingMode.HALF_UP),
                            runningQty,
                            orderId,
                            Instant.now(),
                            userId
                        );
                        rev.setLotId(lot.getId());
                        kardexMovementRepository.save(rev);
                        remaining = remaining.subtract(restoreSlice).setScale(4, RoundingMode.HALF_UP);
                    }
                }
                if (remaining.compareTo(BigDecimal.ZERO) > 0) {
                    InventoryLot autoLot = upsertLotOnInbound(
                        tenantId, branchId, warehouseId, item, remaining, prevAvgCost,
                        prevAvgCost.multiply(remaining), null, null, branchToday, branchToday, null
                    );
                    runningQty = runningQty.add(remaining).setScale(4, RoundingMode.HALF_UP);
                    KardexMovement rev = new KardexMovement(
                        tenantId, branchId, warehouseId, itemId, movementType, remaining, prevAvgCost,
                        prevAvgCost.multiply(remaining).setScale(2, RoundingMode.HALF_UP),
                        runningQty, orderId, Instant.now(), userId
                    );
                    rev.setLotId(autoLot.getId());
                    kardexMovementRepository.save(rev);
                }

                BigDecimal newAvgCost = prevAvgCost;
                if (valuationMethod == ValuationMethod.LOT_ACTUAL_COST) {
                    List<InventoryLot> activeLots = inventoryLotRepository
                        .findActiveLotsForUpdate(tenantId, branchId, warehouseId, itemId);
                    newAvgCost = computeLotsWeightedAverage(activeLots, prevAvgCost);
                    if (newAvgCost.compareTo(prevAvgCost) != 0) {
                        anyCostChanged = true;
                    }
                }
                stock.setCurrentQuantity(runningQty);
                stock.setAverageUnitCost(newAvgCost);
                branchStockRepository.saveAndFlush(stock);
                syncInventoryItemTotals(tenantId, item, valuationMethod == ValuationMethod.LOT_ACTUAL_COST ? newAvgCost : null);
            } else {
                runningQty = prevQty.add(qtyToRestore).setScale(4, RoundingMode.HALF_UP);
                stock.setCurrentQuantity(runningQty);
                branchStockRepository.saveAndFlush(stock);
                KardexMovement rev = new KardexMovement(
                    tenantId, branchId, warehouseId, itemId, movementType, qtyToRestore, prevAvgCost,
                    prevAvgCost.multiply(qtyToRestore).setScale(2, RoundingMode.HALF_UP),
                    runningQty, orderId, Instant.now(), userId
                );
                kardexMovementRepository.save(rev);
                syncInventoryItemTotals(tenantId, item, null);
            }
        }
        if (anyCostChanged) {
            publishCostChanged(tenantId, branchId);
        }
    }

    void recordWasteAuditBatch(
        UUID tenantId,
        UUID branchId,
        UUID orderId,
        Map<UUID, BigDecimal> qtyByItemId,
        String movementType,
        UUID userId
    ) {
        if (qtyByItemId == null || qtyByItemId.isEmpty()) {
            return;
        }
        Set<UUID> sortedItemIds = new TreeSet<>(qtyByItemId.keySet());
        UUID warehouseId = salesCounters.salesPointOf(tenantId, branchId);
        Map<UUID, BranchStock> stocks = branchStockRepository
            .findByTenantIdAndBranchIdAndWarehouseIdAndInventoryItemIdIn(tenantId, branchId, warehouseId, sortedItemIds)
            .stream()
            .collect(Collectors.toMap(BranchStock::getInventoryItemId, bs -> bs, (a, b) -> a));

        for (UUID itemId : sortedItemIds) {
            BigDecimal wasteQty = qtyByItemId.get(itemId);
            if (wasteQty == null || wasteQty.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            wasteQty = wasteQty.setScale(4, RoundingMode.HALF_UP);
            BranchStock stock = stocks.get(itemId);
            BigDecimal currentQty = stock != null && stock.getCurrentQuantity() != null ? stock.getCurrentQuantity() : BigDecimal.ZERO;
            BigDecimal unitCost = stock != null && stock.getAverageUnitCost() != null ? stock.getAverageUnitCost() : BigDecimal.ZERO;
            KardexMovement wasteMov = new KardexMovement(
                tenantId,
                branchId,
                warehouseId,
                itemId,
                movementType,
                wasteQty,
                unitCost,
                unitCost.multiply(wasteQty).setScale(2, RoundingMode.HALF_UP),
                currentQty,
                orderId,
                Instant.now(),
                userId
            );
            kardexMovementRepository.save(wasteMov);
        }
    }

    private BigDecimal computeLotsWeightedAverage(List<InventoryLot> activeLots, BigDecimal fallback) {
        BigDecimal totalQty = BigDecimal.ZERO;
        BigDecimal totalValue = BigDecimal.ZERO;
        for (InventoryLot lot : activeLots) {
            if (lot.getCurrentQuantity() != null && lot.getCurrentQuantity().compareTo(BigDecimal.ZERO) > 0) {
                totalQty = totalQty.add(lot.getCurrentQuantity());
                BigDecimal lotCost = lot.getUnitCost() != null ? lot.getUnitCost() : BigDecimal.ZERO;
                totalValue = totalValue.add(lot.getCurrentQuantity().multiply(lotCost));
            }
        }
        if (totalQty.compareTo(BigDecimal.ZERO) <= 0) {
            return fallback;
        }
        return totalValue.divide(totalQty, 4, RoundingMode.HALF_UP);
    }

    record InboundCommand(
        UUID inventoryItemId,
        BigDecimal quantity,
        BigDecimal unitCost,
        BigDecimal exactLineValue,
        String lotCode,
        LocalDate expirationDate,
        String movementType,
        MovementReason movementReason,
        String notes,
        LocalDate receivedDate
    ) {
        InboundCommand(
            UUID inventoryItemId,
            BigDecimal quantity,
            BigDecimal unitCost,
            BigDecimal exactLineValue,
            String lotCode,
            LocalDate expirationDate,
            String movementType,
            MovementReason movementReason,
            String notes
        ) {
            this(inventoryItemId, quantity, unitCost, exactLineValue, lotCode, expirationDate,
                movementType, movementReason, notes, null);
        }
    }

    record InboundResult(
        UUID inventoryItemId,
        UUID kardexMovementId,
        UUID lotId,
        String lotCode,
        LocalDate expirationDate,
        BigDecimal unitCost,
        BigDecimal totalCost,
        BigDecimal newBalance,
        BigDecimal newAverageUnitCost
    ) {
    }

    record OutboundCommand(
        UUID inventoryItemId,
        BigDecimal quantity,
        UUID explicitLotId,
        String movementType,
        MovementReason movementReason,
        String notes,
        boolean allowNegative,
        boolean allowExpiredExplicitly
    ) {
        OutboundCommand withNoteSuffix(String suffix) {
            return new OutboundCommand(
                inventoryItemId, quantity, explicitLotId, movementType, movementReason,
                notes + suffix, allowNegative, allowExpiredExplicitly
            );
        }
    }

    record OutboundResult(
        UUID inventoryItemId,
        List<UUID> kardexMovementIds,
        List<UUID> affectedLotIds,
        BigDecimal newBalance,
        BigDecimal newAverageUnitCost,
        List<String> warnings,
        List<MovedSlice> slices
    ) {
        OutboundResult {
            slices = slices != null ? List.copyOf(slices) : List.of();
            kardexMovementIds = kardexMovementIds != null ? List.copyOf(kardexMovementIds) : List.of();
            affectedLotIds = affectedLotIds != null ? List.copyOf(affectedLotIds) : List.of();
            warnings = warnings != null ? List.copyOf(warnings) : List.of();
        }
    }

    /** Lo que salió de un lote (o del artículo sin lotes), para poder recibirlo igual en otro lugar. */
    record MovedSlice(
        String lotCode,
        LocalDate expirationDate,
        LocalDate receivedDate,
        BigDecimal quantity,
        BigDecimal unitCost
    ) {
    }

    record CountAdjustmentCommand(
        UUID countLineId,
        UUID inventoryItemId,
        UUID lotId,
        BigDecimal varianceQuantity,
        BigDecimal unitCostSnapshot,
        String notes
    ) {
    }
}
