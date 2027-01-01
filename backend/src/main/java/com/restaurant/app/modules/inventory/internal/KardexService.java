package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.common.exception.ResourceConflictException;
import com.restaurant.app.core.inventory.api.CatalogConsumptionPolicy;
import com.restaurant.app.core.inventory.api.ConsumptionLine;
import com.restaurant.app.core.inventory.api.ConsumptionResolverPort;
import com.restaurant.app.core.inventory.api.SellableConsumptionSpec;
import com.restaurant.app.core.recovery.api.ProcessRecovery;
import com.restaurant.app.modules.configuration.api.ConfigurationPublicApi;
import com.restaurant.app.modules.inventory.internal.stockout.application.StockOutPolicySource;
import com.restaurant.app.modules.inventory.internal.stockout.domain.StockOutPolicy;
import com.restaurant.app.modules.configuration.api.SystemParameter;
import com.restaurant.app.modules.inventory.internal.warehouse.application.SalesCounters;
import com.restaurant.app.modules.inventory.internal.warehouse.application.WarehouseStore;
import com.restaurant.app.modules.inventory.internal.warehouse.domain.Warehouse;
import com.restaurant.app.modules.inventory.api.InitialStockRequest;
import com.restaurant.app.modules.inventory.api.InventoryItemNature;
import com.restaurant.app.modules.inventory.api.InventoryLotReportDto;
import com.restaurant.app.modules.inventory.api.InventoryLotReportRowDto;
import com.restaurant.app.modules.inventory.api.InventoryLotStatus;
import com.restaurant.app.modules.inventory.api.InventoryMovementReportDto;
import com.restaurant.app.modules.inventory.api.InventoryMovementReportRowDto;
import com.restaurant.app.modules.inventory.api.InventoryPublicApi;
import com.restaurant.app.modules.inventory.api.KardexMovementDto;
import com.restaurant.app.modules.inventory.api.MovementReason;
import com.restaurant.app.modules.inventory.api.StockAdjustmentRequest;
import com.restaurant.app.modules.inventory.api.StockBalanceDto;
import com.restaurant.app.modules.inventory.api.TenantInventoryMetricsDto;
import com.restaurant.app.modules.inventory.internal.countercount.application.CounterCountService;
import com.restaurant.app.modules.inventory.internal.orderstock.application.OrderStockService;
import com.restaurant.app.modules.inventory.internal.orderstock.domain.OrderRef;
import com.restaurant.app.modules.pos.api.ModifierItemSummary;
import com.restaurant.app.modules.pos.api.OrderCancelledEvent;
import com.restaurant.app.modules.pos.api.OrderItemSummary;
import com.restaurant.app.modules.pos.api.OrderPaidEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional
class KardexService implements InventoryPublicApi {

    private static final Logger log = LoggerFactory.getLogger(KardexService.class);
    private static final DateTimeFormatter SALE_DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final BranchStockRepository branchStockRepository;
    private final WarehouseStore warehouseStore;
    private final KardexMovementRepository kardexMovementRepository;
    private final InventoryItemRepository inventoryItemRepository;
    private final InventoryCategoryRepository inventoryCategoryRepository;
    private final InventoryLotRepository inventoryLotRepository;
    private final StockLedgerEngine stockLedgerEngine;
    private final ObjectProvider<ConsumptionResolverPort> consumptionResolverProvider;
    private final InventoryStrategyFactory inventoryStrategyFactory;
    private final ConfigurationPublicApi configurationPublicApi;
    private final PreparedDishBufferRepository preparedDishBufferRepository;
    private final OrderStockService orderStockService;
    private final StockOutPolicySource stockOutPolicies;
    private final ProcessRecovery processRecovery;
    private final CounterCountService counterCounts;
    private final SalesCounters salesCounters;
    private final ShiftSellingCounter shiftCounter;

    KardexService(
        BranchStockRepository branchStockRepository,
        WarehouseStore warehouseStore,
        KardexMovementRepository kardexMovementRepository,
        InventoryItemRepository inventoryItemRepository,
        InventoryCategoryRepository inventoryCategoryRepository,
        InventoryLotRepository inventoryLotRepository,
        StockLedgerEngine stockLedgerEngine,
        ObjectProvider<ConsumptionResolverPort> consumptionResolverProvider,
        InventoryStrategyFactory inventoryStrategyFactory,
        ConfigurationPublicApi configurationPublicApi,
        PreparedDishBufferRepository preparedDishBufferRepository,
        OrderStockService orderStockService,
        StockOutPolicySource stockOutPolicies,
        ProcessRecovery processRecovery,
        CounterCountService counterCounts,
        SalesCounters salesCounters,
        ShiftSellingCounter shiftCounter
    ) {
        this.branchStockRepository = branchStockRepository;
        this.warehouseStore = warehouseStore;
        this.kardexMovementRepository = kardexMovementRepository;
        this.inventoryItemRepository = inventoryItemRepository;
        this.inventoryCategoryRepository = inventoryCategoryRepository;
        this.inventoryLotRepository = inventoryLotRepository;
        this.stockLedgerEngine = stockLedgerEngine;
        this.consumptionResolverProvider = consumptionResolverProvider;
        this.inventoryStrategyFactory = inventoryStrategyFactory;
        this.configurationPublicApi = configurationPublicApi;
        this.preparedDishBufferRepository = preparedDishBufferRepository;
        this.orderStockService = orderStockService;
        this.stockOutPolicies = stockOutPolicies;
        this.processRecovery = processRecovery;
        this.counterCounts = counterCounts;
        this.salesCounters = salesCounters;
        this.shiftCounter = shiftCounter;
    }

    public void processOrderDeduction(OrderPaidEvent event) {
        if (event == null || event.items() == null || event.items().isEmpty()) {
            return;
        }
        salesCounters.sellingFrom(
            shiftCounter.ofShift(event.tenantId(), event.cashShiftId()), () -> deductFromSellingCounter(event));
    }

    private void deductFromSellingCounter(OrderPaidEvent event) {

        UUID tenantId = event.tenantId();
        UUID branchId = event.branchId();

        StockOutPolicy generalPolicy = stockOutPolicies.generalPolicy(tenantId, branchId);
        ConsumptionResolverPort resolver = getConsumptionResolver();

        log.info("Procesando deducción polimórfica para ticket {} ({} ítems)...", event.ticketNumber(), event.items().size());
        List<StockLedgerEngine.OutboundCommand> exits = new ArrayList<>();
        for (OrderItemSummary orderItem : event.items()) {
            exits.addAll(exitsOf(tenantId, orderItem, resolver, generalPolicy));
        }
        if (exits.isEmpty() && !generalPolicy.controlsStock()) {
            log.info("Ticket {} sin productos con control de stock", event.ticketNumber());
            return;
        }
        Map<UUID, BigDecimal> quantities = new LinkedHashMap<>();
        exits.forEach(exit -> quantities.merge(exit.inventoryItemId(), exit.quantity(), BigDecimal::add));

        stockLedgerEngine.lockForOrder(tenantId, branchId, quantities.keySet());
        OrderRef order = new OrderRef(tenantId, branchId, event.orderId(), event.ticketNumber());
        orderStockService.registerDeduction(order, event.paidAt(), quantities).ifPresent(application -> {
            Set<UUID> toDeduct = application.appliedItems();
            String saleDate = application.isLate() ? saleDateNote(branchId, event.paidAt()) : "";
            stockLedgerEngine.processOutboundBatch(
                tenantId,
                branchId,
                exits.stream()
                    .filter(exit -> toDeduct.contains(exit.inventoryItemId()))
                    .map(exit -> exit.withNoteSuffix(saleDate))
                    .toList(),
                event.orderId(),
                null
            );
            if (event.cashShiftId() != null) {
                // Si el mostrador de ese turno ya se contó, lo esperado baja con esta venta.
                Map<UUID, BigDecimal> sold = new LinkedHashMap<>(quantities);
                sold.keySet().retainAll(toDeduct);
                counterCounts.recordLateSale(tenantId, event.cashShiftId(), sold);
            }
        });
    }

    private List<StockLedgerEngine.OutboundCommand> exitsOf(
        UUID tenantId,
        OrderItemSummary orderItem,
        ConsumptionResolverPort resolver,
        StockOutPolicy generalPolicy
    ) {
        Optional<SellableConsumptionSpec> specOpt = (resolver != null && orderItem.dishId() != null)
            ? resolver.resolveSellableConsumption(tenantId, orderItem.dishId())
            : Optional.empty();
        CatalogConsumptionPolicy policy = specOpt.map(SellableConsumptionSpec::policy)
            .orElse(CatalogConsumptionPolicy.BOM_RECIPE);
        StockOutPolicy policyOfProduct = generalPolicy.forProduct(
            specOpt.map(SellableConsumptionSpec::allowNegativeStockOverride).orElse(null));
        if (!policyOfProduct.controlsStock()) {
            return List.of();
        }
        boolean allowNegative = policyOfProduct.allowsNegative();

        List<StockLedgerEngine.OutboundCommand> exits = new ArrayList<>(
            inventoryStrategyFactory.getStrategy(policy).consumptionOf(tenantId, orderItem, allowNegative));
        BigDecimal orderQty = BigDecimal.valueOf(orderItem.quantity());
        for (ModifierItemSummary mod : orderItem.modifiers()) {
            if (mod.inventoryItemId() != null && mod.quantityConsumed() != null
                && mod.quantityConsumed().compareTo(BigDecimal.ZERO) > 0) {
                exits.add(new StockLedgerEngine.OutboundCommand(
                    mod.inventoryItemId(),
                    mod.quantityConsumed().multiply(orderQty),
                    null,
                    "SALE_CONSUMPTION",
                    null,
                    "Extra POS: " + mod.name(),
                    allowNegative,
                    false
                ));
            }
        }
        return exits;
    }

    private String saleDateNote(UUID branchId, Instant soldAt) {
        return " · Vendido el " + SALE_DATE_FORMAT.format(soldAt.atZone(stockLedgerEngine.resolveBranchZone(branchId)));
    }

    public void processOrderCancellation(OrderCancelledEvent event) {
        if (event == null || event.items() == null || event.items().isEmpty()) {
            return;
        }
        salesCounters.sellingFrom(
            shiftCounter.ofShift(event.tenantId(), event.cashShiftId()), () -> returnToSellingCounter(event));
    }

    /** Lo anulado vuelve al puesto que lo vendió. */
    private void returnToSellingCounter(OrderCancelledEvent event) {

        UUID tenantId = event.tenantId();
        UUID branchId = event.branchId();
        UUID orderId = event.orderId();
        boolean wasPrepared = event.wasPrepared();
        String wastePolicy = event.wastePolicyApplied() != null ? event.wastePolicyApplied() : "ALLOW_AUTO_BUFFER_REUSE";
        String cancellationPolicy = event.cancellationPolicy() != null && !event.cancellationPolicy().isBlank()
            ? event.cancellationPolicy().trim().toUpperCase(Locale.ROOT)
            : "KITCHEN_PREP_CHECK";
        String stockDisposition = event.stockDisposition() != null && !event.stockDisposition().isBlank()
            ? event.stockDisposition().trim().toUpperCase(Locale.ROOT)
            : (wasPrepared ? "WASTE" : "RESTOCK");

        log.info("Procesando cancelación de ticket {} en Kardex (policy={}, disposition={}, wasPrepared={}, wastePolicy={})...",
            event.ticketNumber(), cancellationPolicy, stockDisposition, wasPrepared, wastePolicy);

        if ("NO_PHYSICAL_IMPACT".equals(cancellationPolicy)) {
            return;
        }

        OrderRef order = new OrderRef(tenantId, branchId, orderId, event.ticketNumber());
        Instant cancelledAt = event.cancelledAt() != null ? event.cancelledAt() : Instant.now();
        Map<UUID, BigDecimal> qtyByItemId = collectQuantities(tenantId, event.items(), getConsumptionResolver());

        if ("RESTOCK_OR_DAMAGE".equals(cancellationPolicy)) {
            boolean restock = "RESTOCK".equals(stockDisposition);
            if (restock) {
                returnToStock(order, cancelledAt, qtyByItemId, "RETURN_IN");
            } else if (orderStockService.registerCancellationWithoutReturn(order, cancelledAt)) {
                stockLedgerEngine.recordWasteAuditBatch(tenantId, branchId, orderId, qtyByItemId, "WASTE_OUT", null);
            }
            return;
        }

        if (!wasPrepared) {
            returnToStock(order, cancelledAt, qtyByItemId, "CANCELLATION_REVERSAL");
        } else if (!orderStockService.registerCancellationWithoutReturn(order, cancelledAt)) {
            log.info("La anulación del ticket {} ya estaba procesada en Kardex", event.ticketNumber());
        } else if ("STRICT_WASTE".equalsIgnoreCase(wastePolicy)) {
            stockLedgerEngine.recordWasteAuditBatch(tenantId, branchId, orderId, qtyByItemId, "WASTE_ADJUSTMENT", null);
        } else {
            for (OrderItemSummary orderItem : event.items()) {
                for (UUID targetDishId : resolveTargetDishes(orderItem)) {
                    PreparedDishBuffer bufferItem = new PreparedDishBuffer(
                        tenantId,
                        branchId,
                        orderId,
                        targetDishId,
                        orderItem.quantity(),
                        Instant.now().plus(Duration.ofHours(8)),
                        false
                    );
                    preparedDishBufferRepository.save(bufferItem);
                }
            }
        }
    }

    private void returnToStock(
        OrderRef order,
        Instant cancelledAt,
        Map<UUID, BigDecimal> soldQuantities,
        String movementType
    ) {
        stockLedgerEngine.lockForOrder(order.tenantId(), order.branchId(), soldQuantities.keySet());
        Map<UUID, BigDecimal> toReturn = orderStockService.registerReturn(order, cancelledAt, soldQuantities);
        stockLedgerEngine.processOrderReversalBatch(
            order.tenantId(), order.branchId(), order.orderId(), toReturn, movementType, null);
        processRecovery.settle(InventoryRecovery.SALE_DEDUCTION, order.tenantId(), order.orderId());
    }

    private Map<UUID, BigDecimal> collectQuantities(
        UUID tenantId,
        List<OrderItemSummary> items,
        ConsumptionResolverPort resolver
    ) {
        Map<UUID, BigDecimal> qtyByItemId = new LinkedHashMap<>();
        for (OrderItemSummary orderItem : items) {
            BigDecimal orderQty = BigDecimal.valueOf(orderItem.quantity());
            if (resolver != null) {
                List<UUID> targets = resolveTargetDishes(orderItem);
                for (UUID targetId : targets) {
                    Optional<SellableConsumptionSpec> specOpt = resolver.resolveSellableConsumption(tenantId, targetId);
                    if (specOpt.isEmpty() || specOpt.get().policy() == CatalogConsumptionPolicy.NO_INVENTORY) {
                        continue;
                    }
                    for (ConsumptionLine line : specOpt.get().lines()) {
                        if (line.inventoryItemId() != null && line.quantityPerUnit() != null
                            && line.quantityPerUnit().compareTo(BigDecimal.ZERO) > 0) {
                            BigDecimal qty = line.quantityPerUnit().multiply(orderQty);
                            qtyByItemId.merge(line.inventoryItemId(), qty, BigDecimal::add);
                        }
                    }
                }
            }
            if (orderItem.modifiers() != null) {
                for (ModifierItemSummary mod : orderItem.modifiers()) {
                    if (mod.inventoryItemId() != null && mod.quantityConsumed() != null
                        && mod.quantityConsumed().compareTo(BigDecimal.ZERO) > 0) {
                        BigDecimal qty = mod.quantityConsumed().multiply(orderQty);
                        qtyByItemId.merge(mod.inventoryItemId(), qty, BigDecimal::add);
                    }
                }
            }
        }
        return qtyByItemId;
    }

    private List<UUID> resolveTargetDishes(OrderItemSummary orderItem) {
        if (orderItem.componentDishIds() != null && !orderItem.componentDishIds().isEmpty()) {
            return orderItem.componentDishIds();
        }
        if (orderItem.dishId() != null) {
            return List.of(orderItem.dishId());
        }
        return List.of();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<BigDecimal> getAvailableStock(UUID tenantId, UUID branchId, UUID inventoryItemId) {
        return branchStockRepository.findByTenantIdAndBranchIdAndWarehouseIdAndInventoryItemId(
                tenantId, branchId, stockLedgerEngine.salesPointOf(tenantId, branchId), inventoryItemId)
            .map(BranchStock::getCurrentQuantity);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<BigDecimal> getEffectiveSellableStock(UUID tenantId, UUID branchId, UUID inventoryItemId) {
        Optional<InventoryItem> itemOpt = inventoryItemRepository.findByIdAndTenantId(inventoryItemId, tenantId)
            .filter(i -> !i.isDeleted());
        if (itemOpt.isEmpty()) {
            return Optional.empty();
        }
        InventoryItem item = itemOpt.get();
        ExpiredLotPolicy policy = stockLedgerEngine.resolveExpiredLotPolicy(tenantId, branchId);
        if (item.isTrackLots() && item.isTrackExpiration() && policy == ExpiredLotPolicy.BLOCK_AUTO_DISPATCH) {
            LocalDate branchToday = stockLedgerEngine.resolveBranchToday(branchId);
            UUID salesPoint = stockLedgerEngine.salesPointOf(tenantId, branchId);
            List<InventoryLot> lots = inventoryLotRepository
                .findByTenantIdAndBranchIdAndInventoryItemIdAndCurrentQuantityGreaterThanOrderByCreatedAtAsc(
                    tenantId, branchId, inventoryItemId, BigDecimal.ZERO
                );
            BigDecimal sum = lots.stream()
                .filter(l -> salesPoint.equals(l.getWarehouseId()))
                .filter(l -> l.getExpirationDate() == null || !l.getExpirationDate().isBefore(branchToday))
                .map(InventoryLot::getCurrentQuantity)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(4, RoundingMode.HALF_UP);
            return Optional.of(sum);
        }
        return branchStockRepository.findByTenantIdAndBranchIdAndWarehouseIdAndInventoryItemId(
                tenantId, branchId, stockLedgerEngine.salesPointOf(tenantId, branchId), inventoryItemId)
            .map(BranchStock::getCurrentQuantity);
    }

    @Override
    @Transactional(readOnly = true)
    public List<StockBalanceDto> getBranchStockSummary(UUID tenantId, UUID branchId) {
        return getStockSummary(tenantId, branchId, null, null, false, false);
    }

    @Override
    @Transactional(readOnly = true)
    public List<StockBalanceDto> getStockSummary(
        UUID tenantId,
        UUID branchId,
        UUID categoryId,
        InventoryItemNature itemNature,
        boolean lowStockOnly,
        boolean consolidated
    ) {
        Set<UUID> allowedCategoryIds = resolveSubtreeCategoryIds(tenantId, categoryId);
        Map<UUID, String> categoryNamesById = inventoryCategoryRepository
            .findByTenantIdAndDeletedAtIsNullOrderBySortOrderAscNameAsc(tenantId)
            .stream()
            .collect(Collectors.toMap(InventoryCategory::getId, InventoryCategory::getName, (a, b) -> a));

        List<InventoryItem> items = inventoryItemRepository.findByTenantIdAndDeletedAtIsNull(tenantId).stream()
            .filter(i -> itemNature == null || itemNature == i.getItemNature())
            .filter(i -> allowedCategoryIds == null || (i.getCategoryId() != null && allowedCategoryIds.contains(i.getCategoryId())))
            .toList();

        if (items.isEmpty()) {
            return List.of();
        }

        List<BranchStock> stocks = consolidated
            ? branchStockRepository.findByTenantId(tenantId)
            : branchStockRepository.findByTenantIdAndBranchId(tenantId, branchId);

        Map<UUID, List<BranchStock>> stocksByItemId = stocks.stream()
            .collect(Collectors.groupingBy(BranchStock::getInventoryItemId));

        List<InventoryLot> allPositiveLots;
        if (consolidated) {
            allPositiveLots = stocks.stream().map(BranchStock::getBranchId).distinct()
                .flatMap(bId -> inventoryLotRepository.findByTenantIdAndBranchIdOrderByExpirationDateAscCreatedAtAsc(tenantId, bId).stream())
                .filter(l -> l.getCurrentQuantity() != null && l.getCurrentQuantity().compareTo(BigDecimal.ZERO) > 0)
                .toList();
        } else {
            allPositiveLots = inventoryLotRepository
                .findByTenantIdAndBranchIdOrderByExpirationDateAscCreatedAtAsc(tenantId, branchId).stream()
                .filter(l -> l.getCurrentQuantity() != null && l.getCurrentQuantity().compareTo(BigDecimal.ZERO) > 0)
                .toList();
        }
        Map<UUID, List<InventoryLot>> lotsByItemId = allPositiveLots.stream()
            .collect(Collectors.groupingBy(InventoryLot::getInventoryItemId));

        LocalDate branchToday = stockLedgerEngine.resolveBranchToday(consolidated ? null : branchId);
        int defaultAlertDays = resolveDefaultAlertDays(tenantId, consolidated ? null : branchId);

        List<StockBalanceDto> result = new ArrayList<>(items.size());
        for (InventoryItem item : items) {
            List<BranchStock> itemStocks = stocksByItemId.getOrDefault(item.getId(), List.of());
            BigDecimal qty;
            BigDecimal avgCost;
            BigDecimal totalVal;
            UUID rowId;
            Instant lastUpdated;

            qty = BigDecimal.ZERO;
            totalVal = BigDecimal.ZERO;
            BigDecimal positiveQty = BigDecimal.ZERO;
            BigDecimal positiveVal = BigDecimal.ZERO;
            Instant maxUpdated = null;
            for (BranchStock bs : itemStocks) {
                BigDecimal bQty = bs.getCurrentQuantity() != null ? bs.getCurrentQuantity() : BigDecimal.ZERO;
                BigDecimal bCost = bs.getAverageUnitCost() != null ? bs.getAverageUnitCost() : BigDecimal.ZERO;
                qty = qty.add(bQty);
                totalVal = totalVal.add(bQty.multiply(bCost));
                if (bQty.compareTo(BigDecimal.ZERO) > 0) {
                    positiveQty = positiveQty.add(bQty);
                    positiveVal = positiveVal.add(bQty.multiply(bCost));
                }
                if (bs.getLastUpdated() != null && (maxUpdated == null || bs.getLastUpdated().isAfter(maxUpdated))) {
                    maxUpdated = bs.getLastUpdated();
                }
            }
            if (positiveQty.compareTo(BigDecimal.ZERO) > 0) {
                avgCost = positiveVal.divide(positiveQty, 4, RoundingMode.HALF_UP);
            } else if (!itemStocks.isEmpty() && itemStocks.getFirst().getAverageUnitCost() != null) {
                avgCost = itemStocks.getFirst().getAverageUnitCost();
            } else {
                avgCost = item.getBaseUnitCost() != null ? item.getBaseUnitCost() : BigDecimal.ZERO;
            }
            // En una sucursal la fila se identifica con la primera que tenga; la empresa no tiene una sola.
            rowId = consolidated || itemStocks.isEmpty() ? null : itemStocks.getFirst().getId();
            lastUpdated = maxUpdated != null ? maxUpdated : item.getUpdatedAt();

            List<InventoryLot> itemLots = lotsByItemId.getOrDefault(item.getId(), List.of());
            int alertDays = item.getExpiryAlertDays() != null ? Math.max(0, item.getExpiryAlertDays()) : defaultAlertDays;
            BigDecimal expiredQty = BigDecimal.ZERO;
            BigDecimal expiringSoonQty = BigDecimal.ZERO;
            BigDecimal nonExpiredLotQty = BigDecimal.ZERO;
            for (InventoryLot lot : itemLots) {
                BigDecimal lQty = lot.getCurrentQuantity() != null ? lot.getCurrentQuantity() : BigDecimal.ZERO;
                if (lot.getExpirationDate() != null && lot.getExpirationDate().isBefore(branchToday)) {
                    expiredQty = expiredQty.add(lQty);
                } else {
                    nonExpiredLotQty = nonExpiredLotQty.add(lQty);
                    if (lot.getExpirationDate() != null) {
                        long days = ChronoUnit.DAYS.between(branchToday, lot.getExpirationDate());
                        if (days <= alertDays) {
                            expiringSoonQty = expiringSoonQty.add(lQty);
                        }
                    }
                }
            }
            BigDecimal availNonExpired = item.isTrackLots() ? nonExpiredLotQty : qty;
            BigDecimal minStock = item.getMinStock() != null ? item.getMinStock() : BigDecimal.ZERO;
            boolean isLow = qty.compareTo(minStock) <= 0;

            if (lowStockOnly && !isLow && qty.compareTo(BigDecimal.ZERO) > 0) {
                continue;
            }

            result.add(new StockBalanceDto(
                rowId,
                item.getId(),
                item.getCode(),
                item.getName(),
                item.getUnit(),
                item.getCategoryId(),
                item.getCategoryId() != null ? categoryNamesById.get(item.getCategoryId()) : null,
                item.getItemNature(),
                qty.setScale(4, RoundingMode.HALF_UP),
                avgCost.setScale(4, RoundingMode.HALF_UP),
                totalVal.setScale(2, RoundingMode.HALF_UP),
                minStock.setScale(4, RoundingMode.HALF_UP),
                isLow,
                availNonExpired.setScale(4, RoundingMode.HALF_UP),
                expiredQty.setScale(4, RoundingMode.HALF_UP),
                expiringSoonQty.setScale(4, RoundingMode.HALF_UP),
                itemLots.size(),
                lastUpdated
            ));
        }

        return result;
    }

    @Override
    public void registerInitialStock(UUID tenantId, UUID branchId, InitialStockRequest request) {
        if (kardexMovementRepository.existsByTenantIdAndBranchIdAndInventoryItemId(tenantId, branchId, request.inventoryItemId())) {
            throw new ResourceConflictException(
                "El artículo ya cuenta con movimientos registrados en esta sucursal. Para modificar existencias utilice Recepción de Compras o Ajuste de Inventario."
            );
        }
        InventoryItem item = inventoryItemRepository.findByIdAndTenantId(request.inventoryItemId(), tenantId)
            .filter(i -> !i.isDeleted())
            .orElseThrow(() -> new EntityNotFoundException("Artículo de inventario", request.inventoryItemId()));
        stockLedgerEngine.recordInitialStock(
            tenantId,
            branchId,
            item,
            request.quantity(),
            request.unitCost(),
            request.lotCode(),
            request.expirationDate(),
            null
        );
    }

    @Override
    public StockBalanceDto adjustStock(UUID tenantId, UUID branchId, StockAdjustmentRequest request, UUID userId) {
        InventoryItem item = inventoryItemRepository.findByIdAndTenantId(request.inventoryItemId(), tenantId)
            .filter(i -> !i.isDeleted())
            .orElseThrow(() -> new EntityNotFoundException("Artículo de inventario", request.inventoryItemId()));

        UUID salesPoint = stockLedgerEngine.salesPointOf(tenantId, branchId);
        BranchStock existing = branchStockRepository
            .findByTenantIdAndBranchIdAndWarehouseIdAndInventoryItemId(tenantId, branchId, salesPoint, item.getId())
            .orElse(null);
        BigDecimal previousQty = existing != null && existing.getCurrentQuantity() != null ? existing.getCurrentQuantity() : BigDecimal.ZERO;
        BigDecimal diff = request.newQuantity().subtract(previousQty).setScale(4, RoundingMode.HALF_UP);
        BigDecimal unitCost = request.unitCost() != null
            ? request.unitCost().setScale(4, RoundingMode.HALF_UP)
            : (existing != null && existing.getAverageUnitCost() != null ? existing.getAverageUnitCost() : item.getBaseUnitCost());

        if (diff.compareTo(BigDecimal.ZERO) > 0) {
            stockLedgerEngine.processInboundBatch(
                tenantId,
                branchId,
                List.of(new StockLedgerEngine.InboundCommand(
                    item.getId(),
                    diff,
                    unitCost,
                    unitCost.multiply(diff),
                    null,
                    null,
                    "PHYSICAL_COUNT_ADJUSTMENT",
                    null,
                    request.reason()
                )),
                null,
                userId
            );
        } else if (diff.compareTo(BigDecimal.ZERO) < 0) {
            stockLedgerEngine.processOutboundBatch(
                tenantId,
                branchId,
                List.of(new StockLedgerEngine.OutboundCommand(
                    item.getId(),
                    diff.abs(),
                    null,
                    "PHYSICAL_COUNT_ADJUSTMENT",
                    null,
                    request.reason(),
                    true,
                    true
                )),
                null,
                userId
            );
        }

        if (request.unitCost() != null) {
            BigDecimal explicitCost = request.unitCost().setScale(4, RoundingMode.HALF_UP);
            branchStockRepository
                .findByTenantIdAndBranchIdAndWarehouseIdAndInventoryItemId(tenantId, branchId, salesPoint, item.getId())
                .ifPresent(bs -> {
                    bs.setAverageUnitCost(explicitCost);
                    branchStockRepository.save(bs);
                });
            item.setBaseUnitCost(explicitCost);
            inventoryItemRepository.save(item);
        }

        return getStockSummary(tenantId, branchId, null, null, false, false).stream()
            .filter(s -> item.getId().equals(s.inventoryItemId()))
            .findFirst()
            .orElseThrow(() -> new EntityNotFoundException("Stock de artículo", item.getId()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<KardexMovementDto> getKardexMovements(UUID tenantId, UUID branchId, UUID inventoryItemId) {
        return getKardexMovements(tenantId, branchId, inventoryItemId, null, null, null);
    }

    @Transactional(readOnly = true)
    public List<KardexMovementDto> getKardexMovements(
        UUID tenantId,
        UUID branchId,
        UUID inventoryItemId,
        Instant fromInclusive,
        Instant toExclusive,
        String movementType
    ) {
        List<KardexMovement> movements;
        if (inventoryItemId != null) {
            movements = kardexMovementRepository
                .findByTenantIdAndBranchIdAndInventoryItemIdOrderByMovementDateDesc(tenantId, branchId, inventoryItemId);
        } else if (fromInclusive != null && toExclusive != null) {
            movements = kardexMovementRepository
                .findByTenantIdAndBranchIdAndMovementDateGreaterThanEqualAndMovementDateLessThanOrderByMovementDateDesc(
                    tenantId, branchId, fromInclusive, toExclusive
                );
        } else {
            movements = kardexMovementRepository.findByTenantIdAndBranchIdOrderByMovementDateDesc(tenantId, branchId);
        }

        if (fromInclusive != null) {
            movements = movements.stream().filter(m -> !m.getMovementDate().isBefore(fromInclusive)).toList();
        }
        if (toExclusive != null) {
            movements = movements.stream().filter(m -> m.getMovementDate().isBefore(toExclusive)).toList();
        }
        if (movementType != null && !movementType.isBlank()) {
            String norm = movementType.trim().toUpperCase(Locale.ROOT);
            movements = movements.stream().filter(m -> norm.equals(m.getMovementType())).toList();
        }

        Set<UUID> itemIds = movements.stream().map(KardexMovement::getInventoryItemId).collect(Collectors.toSet());
        Map<UUID, InventoryItem> itemMap = itemIds.isEmpty()
            ? Map.of()
            : inventoryItemRepository.findByTenantIdAndIdIn(tenantId, itemIds).stream()
                .collect(Collectors.toMap(InventoryItem::getId, i -> i, (a, b) -> a));

        Set<UUID> lotIds = movements.stream().map(KardexMovement::getLotId).filter(id -> id != null).collect(Collectors.toSet());
        Map<UUID, String> lotCodeMap = lotIds.isEmpty()
            ? Map.of()
            : inventoryLotRepository.findAllById(lotIds).stream()
                .collect(Collectors.toMap(InventoryLot::getId, InventoryLot::getLotCode, (a, b) -> a));

        Map<UUID, String> warehouseNames = warehouseStore.findByBranch(tenantId, branchId).stream()
            .collect(Collectors.toMap(Warehouse::id, Warehouse::name));

        return movements.stream()
            .map(m -> {
                InventoryItem item = itemMap.get(m.getInventoryItemId());
                return new KardexMovementDto(
                    m.getId(),
                    m.getInventoryItemId(),
                    item != null ? item.getCode() : "",
                    item != null ? item.getName() : "Artículo",
                    item != null ? item.getUnit() : "UND",
                    m.getMovementType(),
                    m.getMovementReason(),
                    m.getQuantity(),
                    m.getUnitCost(),
                    m.getTotalCost(),
                    m.getBalanceQuantity(),
                    m.getLotId(),
                    m.getLotId() != null ? lotCodeMap.get(m.getLotId()) : null,
                    m.getNotes(),
                    m.getReferenceId(),
                    m.getMovementDate(),
                    m.getCreatedBy(),
                    warehouseNames.get(m.getWarehouseId())
                );
            })
            .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public InventoryLotReportDto getInventoryLotsReport(
        UUID tenantId,
        UUID branchId,
        UUID categoryId,
        InventoryItemNature itemNature,
        InventoryLotStatus status,
        Integer expiringWithinDays,
        boolean expiredOnly
    ) {
        Set<UUID> allowedCategoryIds = resolveSubtreeCategoryIds(tenantId, categoryId);
        List<InventoryLot> lots = inventoryLotRepository
            .findByTenantIdAndBranchIdOrderByExpirationDateAscCreatedAtAsc(tenantId, branchId);

        Set<UUID> itemIds = lots.stream().map(InventoryLot::getInventoryItemId).collect(Collectors.toSet());
        Map<UUID, InventoryItem> itemsById = itemIds.isEmpty()
            ? Map.of()
            : inventoryItemRepository.findByTenantIdAndIdIn(tenantId, itemIds).stream()
                .collect(Collectors.toMap(InventoryItem::getId, i -> i, (a, b) -> a));

        Map<UUID, String> categoryNamesById = inventoryCategoryRepository.findByTenantIdAndDeletedAtIsNullOrderBySortOrderAscNameAsc(tenantId).stream()
            .collect(Collectors.toMap(InventoryCategory::getId, InventoryCategory::getName, (a, b) -> a));

        Map<List<UUID>, BranchStock> stockByPlace = itemIds.isEmpty()
            ? Map.of()
            : branchStockRepository.findByTenantIdAndBranchIdAndInventoryItemIdIn(tenantId, branchId, itemIds).stream()
                .collect(Collectors.toMap(
                    bs -> List.of(bs.getWarehouseId(), bs.getInventoryItemId()), bs -> bs, (a, b) -> a));

        LocalDate branchToday = stockLedgerEngine.resolveBranchToday(branchId);
        int defaultAlertDays = expiringWithinDays != null
            ? Math.max(0, expiringWithinDays)
            : resolveDefaultAlertDays(tenantId, branchId);

        int totalActiveLots = 0;
        int expiredLotsCount = 0;
        BigDecimal expiredValue = BigDecimal.ZERO;
        int expiringSoonCount = 0;
        BigDecimal expiringSoonValue = BigDecimal.ZERO;
        BigDecimal totalLotValuation = BigDecimal.ZERO;
        BigDecimal totalWacValuation = BigDecimal.ZERO;

        List<InventoryLotReportRowDto> rows = new ArrayList<>();
        for (InventoryLot lot : lots) {
            InventoryItem item = itemsById.get(lot.getInventoryItemId());
            if (item == null || item.isDeleted()) {
                continue;
            }
            if (itemNature != null && itemNature != item.getItemNature()) {
                continue;
            }
            if (allowedCategoryIds != null && (item.getCategoryId() == null || !allowedCategoryIds.contains(item.getCategoryId()))) {
                continue;
            }
            if (status != null && status != lot.getStatus()) {
                continue;
            }

            BigDecimal curQty = lot.getCurrentQuantity() != null ? lot.getCurrentQuantity() : BigDecimal.ZERO;
            BigDecimal lotUnitCost = lot.getUnitCost() != null ? lot.getUnitCost() : BigDecimal.ZERO;
            BranchStock bs = stockByPlace.get(List.of(lot.getWarehouseId(), item.getId()));
            BigDecimal wacUnitCost = bs != null && bs.getAverageUnitCost() != null
                ? bs.getAverageUnitCost()
                : item.getBaseUnitCost();

            Long daysToExp = lot.getExpirationDate() != null
                ? ChronoUnit.DAYS.between(branchToday, lot.getExpirationDate())
                : null;
            int itemAlertDays = expiringWithinDays != null
                ? Math.max(0, expiringWithinDays)
                : (item.getExpiryAlertDays() != null ? Math.max(0, item.getExpiryAlertDays()) : defaultAlertDays);

            String semaphore;
            if (daysToExp == null) {
                semaphore = "NO_EXPIRY";
            } else if (daysToExp < 0) {
                semaphore = "EXPIRED";
            } else if (daysToExp <= itemAlertDays) {
                semaphore = "WARNING";
            } else {
                semaphore = "OK";
            }

            if (expiredOnly && !"EXPIRED".equals(semaphore)) {
                continue;
            }
            if (expiringWithinDays != null && !expiredOnly) {
                if (daysToExp == null || daysToExp < 0 || daysToExp > expiringWithinDays) {
                    continue;
                }
            }

            BigDecimal lotTotalVal = curQty.multiply(lotUnitCost).setScale(2, RoundingMode.HALF_UP);
            BigDecimal wacTotalVal = curQty.multiply(wacUnitCost).setScale(2, RoundingMode.HALF_UP);

            if (curQty.compareTo(BigDecimal.ZERO) > 0) {
                totalActiveLots++;
                totalLotValuation = totalLotValuation.add(lotTotalVal);
                totalWacValuation = totalWacValuation.add(wacTotalVal);
                if ("EXPIRED".equals(semaphore)) {
                    expiredLotsCount++;
                    expiredValue = expiredValue.add(lotTotalVal);
                } else if ("WARNING".equals(semaphore)) {
                    expiringSoonCount++;
                    expiringSoonValue = expiringSoonValue.add(lotTotalVal);
                }
            }

            rows.add(new InventoryLotReportRowDto(
                lot.getId(),
                lot.getBranchId(),
                item.getId(),
                item.getCode(),
                item.getName(),
                item.getCategoryId() != null ? categoryNamesById.get(item.getCategoryId()) : null,
                item.getItemNature(),
                item.getUnit(),
                lot.getLotCode(),
                lot.getReceivedDate(),
                lot.getExpirationDate(),
                daysToExp,
                semaphore,
                curQty.setScale(4, RoundingMode.HALF_UP),
                lotUnitCost.setScale(4, RoundingMode.HALF_UP),
                wacUnitCost.setScale(4, RoundingMode.HALF_UP),
                lotTotalVal,
                wacTotalVal,
                lot.getStatus()
            ));
        }

        return new InventoryLotReportDto(
            branchId,
            totalActiveLots,
            expiredLotsCount,
            expiredValue.setScale(2, RoundingMode.HALF_UP),
            expiringSoonCount,
            expiringSoonValue.setScale(2, RoundingMode.HALF_UP),
            totalLotValuation.setScale(2, RoundingMode.HALF_UP),
            totalWacValuation.setScale(2, RoundingMode.HALF_UP),
            rows
        );
    }

    @Override
    @Transactional(readOnly = true)
    public InventoryMovementReportDto getInventoryMovementsReport(
        UUID tenantId,
        UUID branchId,
        Instant fromInclusive,
        Instant toExclusive,
        UUID categoryId,
        InventoryItemNature itemNature,
        String movementType,
        MovementReason movementReason
    ) {
        Set<UUID> allowedCategoryIds = resolveSubtreeCategoryIds(tenantId, categoryId);
        List<KardexMovement> movements = branchId != null
            ? kardexMovementRepository.findByTenantIdAndBranchIdAndMovementDateGreaterThanEqualAndMovementDateLessThanOrderByMovementDateDesc(
                tenantId, branchId, fromInclusive, toExclusive
            )
            : kardexMovementRepository.findByTenantIdAndMovementDateGreaterThanEqualAndMovementDateLessThanOrderByMovementDateDesc(
                tenantId, fromInclusive, toExclusive
            );

        Set<UUID> itemIds = movements.stream().map(KardexMovement::getInventoryItemId).collect(Collectors.toSet());
        Map<UUID, InventoryItem> itemsById = itemIds.isEmpty()
            ? Map.of()
            : inventoryItemRepository.findByTenantIdAndIdIn(tenantId, itemIds).stream()
                .collect(Collectors.toMap(InventoryItem::getId, i -> i, (a, b) -> a));

        Map<UUID, String> categoryNamesById = inventoryCategoryRepository.findByTenantIdAndDeletedAtIsNullOrderBySortOrderAscNameAsc(tenantId).stream()
            .collect(Collectors.toMap(InventoryCategory::getId, InventoryCategory::getName, (a, b) -> a));

        Set<UUID> lotIds = movements.stream().map(KardexMovement::getLotId).filter(id -> id != null).collect(Collectors.toSet());
        Map<UUID, String> lotCodeMap = lotIds.isEmpty()
            ? Map.of()
            : inventoryLotRepository.findAllById(lotIds).stream()
                .collect(Collectors.toMap(InventoryLot::getId, InventoryLot::getLotCode, (a, b) -> a));

        String normType = movementType != null && !movementType.isBlank()
            ? movementType.trim().toUpperCase(Locale.ROOT)
            : null;
        String normReason = movementReason != null ? movementReason.name() : null;

        BigDecimal purchases = BigDecimal.ZERO;
        BigDecimal posSales = BigDecimal.ZERO;
        BigDecimal opConsumption = BigDecimal.ZERO;
        BigDecimal wasteAndExpired = BigDecimal.ZERO;
        BigDecimal countNet = BigDecimal.ZERO;
        BigDecimal other = BigDecimal.ZERO;

        List<InventoryMovementReportRowDto> rows = new ArrayList<>();
        for (KardexMovement m : movements) {
            InventoryItem item = itemsById.get(m.getInventoryItemId());
            if (item == null) {
                continue;
            }
            if (itemNature != null && itemNature != item.getItemNature()) {
                continue;
            }
            if (allowedCategoryIds != null && (item.getCategoryId() == null || !allowedCategoryIds.contains(item.getCategoryId()))) {
                continue;
            }
            if (normType != null && !normType.equals(m.getMovementType())) {
                continue;
            }
            if (normReason != null && !normReason.equals(m.getMovementReason())) {
                continue;
            }

            BigDecimal val = m.getTotalCost() != null ? m.getTotalCost() : BigDecimal.ZERO;
            String mType = m.getMovementType() != null ? m.getMovementType() : "";
            switch (mType) {
                case "PURCHASE_IN", "INITIAL_STOCK", "INITIAL_INVENTORY" -> purchases = purchases.add(val);
                case "SALE_OUT", "SALE_CONSUMPTION" -> posSales = posSales.add(val);
                case "OPERATIONAL_CONSUMPTION" -> opConsumption = opConsumption.add(val);
                case "EXPIRED_WRITE_OFF", "WASTE_DAMAGE", "WASTE_ADJUSTMENT", "WASTE_OUT" -> wasteAndExpired = wasteAndExpired.add(val);
                case "PHYSICAL_COUNT_ADJUSTMENT" -> countNet = countNet.add(val);
                // Un traslado no entra ni sale de la sucursal: se lista, pero no suma en ningún total.
                case StockLedgerEngine.TRANSFER_IN, StockLedgerEngine.TRANSFER_OUT -> { }
                default -> other = other.add(val);
            }

            rows.add(new InventoryMovementReportRowDto(
                m.getId(),
                m.getBranchId(),
                item.getId(),
                item.getCode(),
                item.getName(),
                item.getCategoryId() != null ? categoryNamesById.get(item.getCategoryId()) : null,
                item.getItemNature(),
                item.getUnit(),
                m.getLotId(),
                m.getLotId() != null ? lotCodeMap.get(m.getLotId()) : null,
                m.getMovementType(),
                m.getMovementReason(),
                m.getQuantity(),
                m.getUnitCost(),
                val,
                m.getBalanceQuantity(),
                m.getReferenceId(),
                m.getNotes(),
                m.getMovementDate(),
                m.getCreatedBy()
            ));
        }

        return new InventoryMovementReportDto(
            branchId,
            fromInclusive,
            toExclusive,
            purchases.setScale(2, RoundingMode.HALF_UP),
            posSales.setScale(2, RoundingMode.HALF_UP),
            opConsumption.setScale(2, RoundingMode.HALF_UP),
            wasteAndExpired.setScale(2, RoundingMode.HALF_UP),
            countNet.setScale(2, RoundingMode.HALF_UP),
            other.setScale(2, RoundingMode.HALF_UP),
            rows
        );
    }

    @Override
    @Transactional(readOnly = true)
    public long countItemsByTenant(UUID tenantId) {
        return inventoryItemRepository.countByTenantIdAndDeletedAtIsNull(tenantId);
    }

    @Override
    @Transactional(readOnly = true)
    public TenantInventoryMetricsDto getTenantInventoryMetrics(UUID tenantId) {
        List<Object[]> rows = branchStockRepository.aggregateTenantStockMetrics(tenantId);
        if (rows == null || rows.isEmpty()) {
            return new TenantInventoryMetricsDto(0L, 0L, BigDecimal.ZERO, BigDecimal.ZERO);
        }
        Object[] row = rows.getFirst();
        long recordsCount = row[0] instanceof Number n ? n.longValue() : 0L;
        long distinctItems = row[1] instanceof Number n ? n.longValue() : 0L;
        BigDecimal totalUnits = row[2] instanceof BigDecimal bd ? bd : new BigDecimal(row[2].toString());
        BigDecimal totalValue = row[3] instanceof BigDecimal bd ? bd : new BigDecimal(row[3].toString());
        return new TenantInventoryMetricsDto(
            recordsCount,
            distinctItems,
            totalUnits.setScale(4, RoundingMode.HALF_UP),
            totalValue.setScale(2, RoundingMode.HALF_UP)
        );
    }

    private Set<UUID> resolveSubtreeCategoryIds(UUID tenantId, UUID categoryId) {
        if (categoryId == null) {
            return null;
        }
        Optional<InventoryCategory> rootOpt = inventoryCategoryRepository.findByIdAndTenantId(categoryId, tenantId)
            .filter(c -> !c.isDeleted());
        if (rootOpt.isEmpty()) {
            return Set.of();
        }
        List<InventoryCategory> subtree = inventoryCategoryRepository
            .findByTenantIdAndMaterializedPathStartingWithAndDeletedAtIsNull(tenantId, rootOpt.get().getMaterializedPath());
        Set<UUID> ids = new HashSet<>();
        for (InventoryCategory c : subtree) {
            ids.add(c.getId());
        }
        return ids;
    }

    private int resolveDefaultAlertDays(UUID tenantId, UUID branchId) {
        if (configurationPublicApi == null) {
            return 30;
        }
        try {
            return Math.max(0, configurationPublicApi.getInt(SystemParameter.INVENTORY_DEFAULT_EXPIRY_ALERT_DAYS, branchId, tenantId));
        } catch (Exception ignored) {
            return 30;
        }
    }

    private ConsumptionResolverPort getConsumptionResolver() {
        return consumptionResolverProvider != null ? consumptionResolverProvider.getIfAvailable() : null;
    }
}
