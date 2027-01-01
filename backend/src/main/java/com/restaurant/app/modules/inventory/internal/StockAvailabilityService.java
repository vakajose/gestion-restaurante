package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.modules.inventory.internal.warehouse.application.SalesCounters;
import com.restaurant.app.core.inventory.api.CatalogConsumptionPolicy;
import com.restaurant.app.core.inventory.api.ConsumptionLine;
import com.restaurant.app.core.inventory.api.ConsumptionResolverPort;
import com.restaurant.app.core.inventory.api.SellableConsumptionSpec;
import com.restaurant.app.core.inventory.api.StockAvailabilityPort;
import com.restaurant.app.modules.inventory.internal.stockout.application.StockOutPolicySource;
import com.restaurant.app.modules.inventory.internal.stockout.domain.StockOutPolicy;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.Collection;
import java.math.RoundingMode;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
class StockAvailabilityService implements StockAvailabilityPort {

    private final InventoryItemRepository inventoryItemRepository;
    private final BranchStockRepository branchStockRepository;
    private final InventoryLotRepository inventoryLotRepository;
    private final StockLedgerEngine stockLedgerEngine;
    private final ObjectProvider<ConsumptionResolverPort> consumptionResolverProvider;
    private final StockOutPolicySource stockOutPolicies;
    private final SalesCounters salesCounters;
    private final ShiftSellingCounter shiftCounter;

    StockAvailabilityService(
        InventoryItemRepository inventoryItemRepository,
        BranchStockRepository branchStockRepository,
        InventoryLotRepository inventoryLotRepository,
        StockLedgerEngine stockLedgerEngine,
        ObjectProvider<ConsumptionResolverPort> consumptionResolverProvider,
        StockOutPolicySource stockOutPolicies,
        SalesCounters salesCounters,
        ShiftSellingCounter shiftCounter
    ) {
        this.inventoryItemRepository = inventoryItemRepository;
        this.branchStockRepository = branchStockRepository;
        this.inventoryLotRepository = inventoryLotRepository;
        this.stockLedgerEngine = stockLedgerEngine;
        this.consumptionResolverProvider = consumptionResolverProvider;
        this.stockOutPolicies = stockOutPolicies;
        this.salesCounters = salesCounters;
        this.shiftCounter = shiftCounter;
    }

    @Override
    public StockAvailabilityResult checkSellableAvailability(
        UUID tenantId,
        UUID branchId,
        List<SellableStockDemand> demands
    ) {
        if (tenantId == null || branchId == null || demands == null || demands.isEmpty()) {
            return new StockAvailabilityResult(true, List.of(), List.of());
        }
        return salesCounters.sellingFrom(
            shiftCounter.ofCurrentUser(tenantId, branchId), () -> availabilityAtSellingCounter(tenantId, branchId, demands));
    }

    private StockAvailabilityResult availabilityAtSellingCounter(
        UUID tenantId, UUID branchId, List<SellableStockDemand> demands
    ) {

        StockOutPolicy generalPolicy = stockOutPolicies.generalPolicy(tenantId, branchId);
        ConsumptionResolverPort resolver = consumptionResolverProvider != null
            ? consumptionResolverProvider.getIfAvailable()
            : null;
        if (resolver == null) {
            return new StockAvailabilityResult(true, List.of(), List.of());
        }

        Map<UUID, DemandAggregation> demandByItemId = new LinkedHashMap<>();

        for (SellableStockDemand demand : demands) {
            if (demand == null || demand.quantity() <= 0) {
                continue;
            }
            BigDecimal orderQty = BigDecimal.valueOf(demand.quantity());
            Optional<SellableConsumptionSpec> topSpecOpt = demand.sellableId() != null
                ? resolver.resolveSellableConsumption(tenantId, demand.sellableId())
                : Optional.empty();
            StockOutPolicy policyOfProduct = generalPolicy.forProduct(
                topSpecOpt.map(SellableConsumptionSpec::allowNegativeStockOverride).orElse(null));
            if (!policyOfProduct.controlsStock()) {
                continue;
            }

            if (demand.sellableId() != null) {
                CatalogConsumptionPolicy topPolicy = topSpecOpt.map(SellableConsumptionSpec::policy)
                    .orElse(CatalogConsumptionPolicy.BOM_RECIPE);

                if (topPolicy != CatalogConsumptionPolicy.NO_INVENTORY) {
                    boolean topAllowNeg = policyOfProduct.allowsNegative();

                    if (!demand.componentDishIds().isEmpty()) {
                        for (UUID compId : demand.componentDishIds()) {
                            Optional<SellableConsumptionSpec> compSpecOpt = resolver
                                .resolveSellableConsumption(tenantId, compId);
                            if (compSpecOpt.isPresent() && compSpecOpt.get().policy() != CatalogConsumptionPolicy.NO_INVENTORY) {
                                boolean compAllowNeg = Optional.ofNullable(compSpecOpt.get().allowNegativeStockOverride())
                                    .orElse(topAllowNeg);
                                accumulateSpecLines(compSpecOpt.get().lines(), orderQty, compAllowNeg, demandByItemId);
                            }
                        }
                    } else if (topSpecOpt.isPresent()) {
                        accumulateSpecLines(topSpecOpt.get().lines(), orderQty, topAllowNeg, demandByItemId);
                    }
                }
            }

            if (demand.modifiers() != null) {
                for (ModifierStockDemand mod : demand.modifiers()) {
                    if (mod.inventoryItemId() != null && mod.quantityPerUnit() != null
                        && mod.quantityPerUnit().compareTo(BigDecimal.ZERO) > 0) {
                        BigDecimal needed = mod.quantityPerUnit().multiply(orderQty);
                        demandByItemId.compute(mod.inventoryItemId(), (id, existing) -> {
                            BigDecimal total = existing != null ? existing.needed().add(needed) : needed;
                            boolean allowNeg = existing != null
                                ? existing.allowNegative() && policyOfProduct.allowsNegative()
                                : policyOfProduct.allowsNegative();
                            String label = existing != null ? existing.label() : mod.modifierName();
                            return new DemandAggregation(total, allowNeg, label);
                        });
                    }
                }
            }
        }

        if (demandByItemId.isEmpty()) {
            return new StockAvailabilityResult(true, List.of(), List.of());
        }

        Set<UUID> itemIds = demandByItemId.keySet();
        Map<UUID, InventoryItem> itemsById = itemsOf(tenantId, itemIds);

        // Solo se vende lo que está en el mostrador; lo del almacén hay que trasladarlo antes.
        Map<UUID, CounterLevel> levels = levelsAt(
            tenantId, branchId, stockLedgerEngine.salesPointOf(tenantId, branchId), itemsById, itemIds);

        List<String> deficitMessages = new ArrayList<>();
        List<String> warningMessages = new ArrayList<>();

        for (Map.Entry<UUID, DemandAggregation> entry : demandByItemId.entrySet()) {
            UUID itemId = entry.getKey();
            DemandAggregation agg = entry.getValue();
            InventoryItem item = itemsById.get(itemId);
            String label = item != null ? item.getName() : (agg.label() != null ? agg.label() : itemId.toString());

            BigDecimal effectiveStock = levels.get(itemId).available();
            BigDecimal expiredQty = levels.get(itemId).expired();

            if (effectiveStock.compareTo(agg.needed()) < 0) {
                String msg = "Stock insuficiente para '" + label + "'. Requerido: " + agg.needed()
                    + ", disponible: " + effectiveStock;
                // Lo vencido lo gobierna su propia política: avisar y permitir no lo vende.
                boolean blockedByExpiredOnly = expiredQty.compareTo(BigDecimal.ZERO) > 0;
                if (!agg.allowNegative() || blockedByExpiredOnly) {
                    deficitMessages.add(msg);
                } else {
                    warningMessages.add(msg);
                }
            }
        }

        return new StockAvailabilityResult(deficitMessages.isEmpty(), deficitMessages, warningMessages);
    }

    @Override
    public Map<UUID, Integer> counterServings(UUID tenantId, UUID branchId, Collection<UUID> sellableIds) {
        ConsumptionResolverPort resolver = consumptionResolverProvider.getIfAvailable();
        if (resolver == null || sellableIds.isEmpty()) {
            return Map.of();
        }
        StockOutPolicy general = stockOutPolicies.generalPolicy(tenantId, branchId);
        Map<UUID, ConsumptionLine> directSales = new LinkedHashMap<>();
        for (UUID sellableId : sellableIds) {
            // Solo venta directa: limitar los platos con receta por sus ingredientes está sin decidir.
            resolver.resolveSellableConsumption(tenantId, sellableId)
                .filter(spec -> spec.policy() == CatalogConsumptionPolicy.DIRECT_UNIT)
                .filter(spec -> general.forProduct(spec.allowNegativeStockOverride()).controlsStock())
                .flatMap(spec -> spec.lines().stream().findFirst())
                .filter(line -> line.quantityPerUnit() != null && line.quantityPerUnit().signum() > 0)
                .ifPresent(line -> directSales.put(sellableId, line));
        }
        if (directSales.isEmpty()) {
            return Map.of();
        }
        Set<UUID> itemIds = directSales.values().stream().map(ConsumptionLine::inventoryItemId).collect(Collectors.toSet());
        // Consulta de solo lectura: si la sucursal aún no tiene mostrador, no hay nada en él.
        UUID counter = salesCounters.findCounterOf(tenantId, branchId, shiftCounter.ofCurrentUser(tenantId, branchId));
        Map<UUID, CounterLevel> levels = levelsAt(tenantId, branchId, counter, itemsOf(tenantId, itemIds), itemIds);
        return directSales.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey, entry -> levels
            .get(entry.getValue().inventoryItemId()).available()
            .divide(entry.getValue().quantityPerUnit(), 0, RoundingMode.FLOOR)
            .max(BigDecimal.ZERO)
            .intValue()));
    }

    private Map<UUID, InventoryItem> itemsOf(UUID tenantId, Set<UUID> itemIds) {
        return inventoryItemRepository.findByTenantIdAndIdIn(tenantId, itemIds).stream()
            .collect(Collectors.toMap(InventoryItem::getId, i -> i, (a, b) -> a));
    }

    /** Lo que hay de cada artículo en un lugar; lo vencido no cuenta si su política impide despacharlo. */
    private Map<UUID, CounterLevel> levelsAt(
        UUID tenantId, UUID branchId, UUID warehouseId, Map<UUID, InventoryItem> itemsById, Set<UUID> itemIds
    ) {
        Map<UUID, BranchStock> stocksByItemId = branchStockRepository
            .findByTenantIdAndBranchIdAndWarehouseIdAndInventoryItemIdIn(tenantId, branchId, warehouseId, itemIds).stream()
            .filter(bs -> bs.getInventoryItemId() != null)
            .collect(Collectors.toMap(BranchStock::getInventoryItemId, bs -> bs, (a, b) -> a));

        Map<UUID, List<InventoryLot>> activeLotsByItemId = inventoryLotRepository
            .findByTenantIdAndBranchIdAndInventoryItemIdInAndCurrentQuantityGreaterThan(
                tenantId, branchId, itemIds, BigDecimal.ZERO
            ).stream()
            .filter(lot -> Objects.equals(warehouseId, lot.getWarehouseId()))
            .collect(Collectors.groupingBy(InventoryLot::getInventoryItemId));

        LocalDate branchToday = stockLedgerEngine.resolveBranchToday(branchId);
        ExpiredLotPolicy expiredLotPolicy = stockLedgerEngine.resolveExpiredLotPolicy(tenantId, branchId);

        Map<UUID, CounterLevel> levels = new LinkedHashMap<>();
        for (UUID itemId : itemIds) {
            InventoryItem item = itemsById.get(itemId);
            if (item != null && item.isTrackLots() && item.isTrackExpiration()
                && expiredLotPolicy == ExpiredLotPolicy.BLOCK_AUTO_DISPATCH) {
                BigDecimal expired = BigDecimal.ZERO;
                BigDecimal usable = BigDecimal.ZERO;
                for (InventoryLot lot : activeLotsByItemId.getOrDefault(itemId, List.of())) {
                    BigDecimal quantity = lot.getCurrentQuantity() != null ? lot.getCurrentQuantity() : BigDecimal.ZERO;
                    if (lot.getExpirationDate() != null && lot.getExpirationDate().isBefore(branchToday)) {
                        expired = expired.add(quantity);
                    } else {
                        usable = usable.add(quantity);
                    }
                }
                levels.put(itemId, new CounterLevel(usable, expired));
            } else {
                BranchStock stock = stocksByItemId.get(itemId);
                BigDecimal onHand = stock != null && stock.getCurrentQuantity() != null
                    ? stock.getCurrentQuantity()
                    : BigDecimal.ZERO;
                levels.put(itemId, new CounterLevel(onHand, BigDecimal.ZERO));
            }
        }
        return levels;
    }

    private record CounterLevel(BigDecimal available, BigDecimal expired) {
    }

    private void accumulateSpecLines(
        List<ConsumptionLine> lines,
        BigDecimal orderQty,
        boolean allowNegative,
        Map<UUID, DemandAggregation> demandByItemId
    ) {
        for (ConsumptionLine line : lines) {
            UUID targetItemId = line.inventoryItemId();
            if (targetItemId == null || line.quantityPerUnit() == null
                || line.quantityPerUnit().compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            BigDecimal needed = line.quantityPerUnit().multiply(orderQty);
            demandByItemId.compute(targetItemId, (id, existing) -> {
                BigDecimal total = existing != null ? existing.needed().add(needed) : needed;
                boolean mergedAllowNeg = existing != null ? (existing.allowNegative() && allowNegative) : allowNegative;
                String label = existing != null ? existing.label() : line.itemName();
                return new DemandAggregation(total, mergedAllowNeg, label);
            });
        }
    }


    private record DemandAggregation(BigDecimal needed, boolean allowNegative, String label) {
    }
}
