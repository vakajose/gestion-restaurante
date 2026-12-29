package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.inventory.api.CatalogConsumptionPolicy;
import com.restaurant.app.core.inventory.api.ConsumptionLine;
import com.restaurant.app.core.inventory.api.ConsumptionResolverPort;
import com.restaurant.app.core.inventory.api.SellableConsumptionSpec;
import com.restaurant.app.modules.pos.api.OrderItemSummary;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
class RecipeBomStrictStrategy implements InventoryDeductionStrategy {

    private static final Logger log = LoggerFactory.getLogger(RecipeBomStrictStrategy.class);

    private final ObjectProvider<ConsumptionResolverPort> consumptionResolverProvider;
    private final StockLedgerEngine stockLedgerEngine;

    RecipeBomStrictStrategy(
        ObjectProvider<ConsumptionResolverPort> consumptionResolverProvider,
        StockLedgerEngine stockLedgerEngine
    ) {
        this.consumptionResolverProvider = consumptionResolverProvider;
        this.stockLedgerEngine = stockLedgerEngine;
    }

    @Override
    public boolean supports(CatalogConsumptionPolicy policy) {
        return policy == CatalogConsumptionPolicy.BOM_RECIPE;
    }

    @Override
    public void deduct(UUID tenantId, UUID branchId, UUID orderId, OrderItemSummary item, boolean allowNegative) {
        ConsumptionResolverPort resolver = consumptionResolverProvider != null
            ? consumptionResolverProvider.getIfAvailable()
            : null;
        if (resolver == null) {
            log.debug("ConsumptionResolverPort no disponible; omitiendo deducción BOM para orden {}.", orderId);
            return;
        }

        List<UUID> targetSellables = new ArrayList<>();
        if (item.componentDishIds() != null && !item.componentDishIds().isEmpty()) {
            targetSellables.addAll(item.componentDishIds());
        } else if (item.dishId() != null) {
            targetSellables.add(item.dishId());
        }

        BigDecimal orderQty = BigDecimal.valueOf(item.quantity());
        List<StockLedgerEngine.OutboundCommand> commands = new ArrayList<>();

        for (UUID targetSellableId : targetSellables) {
            Optional<SellableConsumptionSpec> specOpt = resolver.resolveSellableConsumption(tenantId, targetSellableId);
            if (specOpt.isEmpty() || specOpt.get().lines().isEmpty()) {
                log.warn("Ítem vendible {} marcado como BOM_RECIPE pero sin líneas de consumo definidas.", targetSellableId);
                continue;
            }

            for (ConsumptionLine line : specOpt.get().lines()) {
                if (line.inventoryItemId() == null) {
                    continue;
                }
                BigDecimal neededQty = line.quantityPerUnit().multiply(orderQty);
                commands.add(new StockLedgerEngine.OutboundCommand(
                    line.inventoryItemId(),
                    neededQty,
                    null,
                    "SALE_OUT",
                    null,
                    "Consumo BOM: " + item.dishName(),
                    allowNegative,
                    false
                ));
            }
        }

        if (!commands.isEmpty()) {
            stockLedgerEngine.processOutboundBatch(tenantId, branchId, commands, orderId, null);
        }
    }
}
