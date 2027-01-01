package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.config.api.TenantConfigService;
import com.restaurant.app.core.inventory.api.CatalogConsumptionPolicy;
import com.restaurant.app.core.inventory.api.ConsumptionLine;
import com.restaurant.app.core.inventory.api.ConsumptionResolverPort;
import com.restaurant.app.core.inventory.api.SellableConsumptionSpec;
import com.restaurant.app.core.inventory.api.StockAvailabilityPort;
import com.restaurant.app.modules.configuration.api.ConfigurationPublicApi;
import com.restaurant.app.modules.configuration.api.SystemParameter;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
    private final TenantConfigService tenantConfigService;
    private final ObjectProvider<ConsumptionResolverPort> consumptionResolverProvider;
    private final ObjectProvider<ConfigurationPublicApi> configurationPublicApiProvider;

    StockAvailabilityService(
        InventoryItemRepository inventoryItemRepository,
        BranchStockRepository branchStockRepository,
        InventoryLotRepository inventoryLotRepository,
        StockLedgerEngine stockLedgerEngine,
        TenantConfigService tenantConfigService,
        ObjectProvider<ConsumptionResolverPort> consumptionResolverProvider,
        ObjectProvider<ConfigurationPublicApi> configurationPublicApiProvider
    ) {
        this.inventoryItemRepository = inventoryItemRepository;
        this.branchStockRepository = branchStockRepository;
        this.inventoryLotRepository = inventoryLotRepository;
        this.stockLedgerEngine = stockLedgerEngine;
        this.tenantConfigService = tenantConfigService;
        this.consumptionResolverProvider = consumptionResolverProvider;
        this.configurationPublicApiProvider = configurationPublicApiProvider;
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

        String modeStr = resolveDeductionMode(tenantId, branchId);
        if ("MANUAL_ISOLATED".equalsIgnoreCase(modeStr)) {
            return new StockAvailabilityResult(true, List.of(), List.of());
        }

        boolean globalAllowNegative = resolveAllowNegative(tenantId, branchId, modeStr);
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

            if (demand.sellableId() != null) {
                Optional<SellableConsumptionSpec> topSpecOpt = resolver
                    .resolveSellableConsumption(tenantId, demand.sellableId());
                CatalogConsumptionPolicy topPolicy = topSpecOpt.map(SellableConsumptionSpec::policy)
                    .orElse(CatalogConsumptionPolicy.BOM_RECIPE);

                if (topPolicy != CatalogConsumptionPolicy.NO_INVENTORY) {
                    boolean topAllowNeg = topSpecOpt.flatMap(s -> Optional.ofNullable(s.allowNegativeStockOverride()))
                        .orElse(globalAllowNegative);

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
                            boolean allowNeg = existing != null ? existing.allowNegative() : globalAllowNegative;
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
        Map<UUID, InventoryItem> itemsById = inventoryItemRepository.findByTenantIdAndIdIn(tenantId, itemIds).stream()
            .collect(Collectors.toMap(InventoryItem::getId, i -> i, (a, b) -> a));

        // Solo se vende lo que está en el mostrador; lo del almacén hay que trasladarlo antes.
        UUID salesPoint = stockLedgerEngine.salesPointOf(tenantId, branchId);
        Map<UUID, BranchStock> stocksByItemId = branchStockRepository
            .findByTenantIdAndBranchIdAndWarehouseIdAndInventoryItemIdIn(tenantId, branchId, salesPoint, itemIds).stream()
            .filter(bs -> bs.getInventoryItemId() != null)
            .collect(Collectors.toMap(BranchStock::getInventoryItemId, bs -> bs, (a, b) -> a));

        Map<UUID, List<InventoryLot>> activeLotsByItemId = inventoryLotRepository
            .findByTenantIdAndBranchIdAndInventoryItemIdInAndCurrentQuantityGreaterThan(
                tenantId, branchId, itemIds, BigDecimal.ZERO
            ).stream()
            .filter(lot -> salesPoint.equals(lot.getWarehouseId()))
            .collect(Collectors.groupingBy(InventoryLot::getInventoryItemId));

        LocalDate branchToday = stockLedgerEngine.resolveBranchToday(branchId);
        ExpiredLotPolicy expiredLotPolicy = stockLedgerEngine.resolveExpiredLotPolicy(tenantId, branchId);

        List<String> deficitMessages = new ArrayList<>();
        List<String> warningMessages = new ArrayList<>();

        for (Map.Entry<UUID, DemandAggregation> entry : demandByItemId.entrySet()) {
            UUID itemId = entry.getKey();
            DemandAggregation agg = entry.getValue();
            InventoryItem item = itemsById.get(itemId);
            BranchStock stock = stocksByItemId.get(itemId);
            String label = item != null ? item.getName() : (agg.label() != null ? agg.label() : itemId.toString());

            BigDecimal effectiveStock;
            BigDecimal expiredQty = BigDecimal.ZERO;
            if (item != null && item.isTrackLots() && item.isTrackExpiration()
                && expiredLotPolicy == ExpiredLotPolicy.BLOCK_AUTO_DISPATCH) {
                List<InventoryLot> lots = activeLotsByItemId.getOrDefault(itemId, List.of());
                BigDecimal nonExpiredQty = BigDecimal.ZERO;
                for (InventoryLot lot : lots) {
                    BigDecimal q = lot.getCurrentQuantity() != null ? lot.getCurrentQuantity() : BigDecimal.ZERO;
                    if (lot.getExpirationDate() != null && lot.getExpirationDate().isBefore(branchToday)) {
                        expiredQty = expiredQty.add(q);
                    } else {
                        nonExpiredQty = nonExpiredQty.add(q);
                    }
                }
                effectiveStock = nonExpiredQty;
            } else {
                effectiveStock = stock != null && stock.getCurrentQuantity() != null
                    ? stock.getCurrentQuantity()
                    : BigDecimal.ZERO;
            }

            if (effectiveStock.compareTo(agg.needed()) < 0) {
                String msg = "Stock insuficiente para '" + label + "'. Requerido: " + agg.needed()
                    + ", disponible: " + effectiveStock;
                boolean blockedByExpiredOnly = expiredQty.compareTo(BigDecimal.ZERO) > 0
                    && !isExplicitAllowNegativeTrue(tenantId, branchId);
                if (!agg.allowNegative() || blockedByExpiredOnly) {
                    deficitMessages.add(msg);
                } else {
                    warningMessages.add(msg);
                }
            }
        }

        return new StockAvailabilityResult(deficitMessages.isEmpty(), deficitMessages, warningMessages);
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

    private String resolveDeductionMode(UUID tenantId, UUID branchId) {
        String configMode = null;
        ConfigurationPublicApi configApi = configurationPublicApiProvider != null
            ? configurationPublicApiProvider.getIfAvailable()
            : null;
        if (configApi != null) {
            try {
                configMode = configApi.getString(SystemParameter.INVENTORY_DEDUCTION_MODE, branchId, tenantId);
            } catch (Exception ignored) {
                // fallback below
            }
        }
        String legacyMode = tenantConfigService.getString(tenantId, "INVENTORY_DEDUCTION_MODE", null);
        if (configMode != null && !"AUTOMATIC_PERMISSIVE".equalsIgnoreCase(configMode)) {
            return configMode;
        }
        if (legacyMode != null && !legacyMode.isBlank()) {
            return legacyMode;
        }
        return configMode != null ? configMode : "AUTOMATIC_PERMISSIVE";
    }

    private boolean resolveAllowNegative(UUID tenantId, UUID branchId, String modeStr) {
        if ("AUTOMATIC_PERMISSIVE".equalsIgnoreCase(modeStr)) {
            return true;
        }
        return isExplicitAllowNegativeTrue(tenantId, branchId);
    }

    private boolean isExplicitAllowNegativeTrue(UUID tenantId, UUID branchId) {
        ConfigurationPublicApi configApi = configurationPublicApiProvider != null
            ? configurationPublicApiProvider.getIfAvailable()
            : null;
        if (configApi != null) {
            try {
                return configApi.getBoolean(SystemParameter.INVENTORY_ALLOW_NEGATIVE_STOCK, branchId, tenantId);
            } catch (Exception ignored) {
                return false;
            }
        }
        return false;
    }

    private record DemandAggregation(BigDecimal needed, boolean allowNegative, String label) {
    }
}
