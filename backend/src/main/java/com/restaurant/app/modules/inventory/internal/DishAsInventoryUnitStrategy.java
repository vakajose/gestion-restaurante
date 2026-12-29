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
class DishAsInventoryUnitStrategy implements InventoryDeductionStrategy {

    private static final Logger log = LoggerFactory.getLogger(DishAsInventoryUnitStrategy.class);

    private final ObjectProvider<ConsumptionResolverPort> consumptionResolverProvider;
    private final StockLedgerEngine stockLedgerEngine;

    DishAsInventoryUnitStrategy(
        ObjectProvider<ConsumptionResolverPort> consumptionResolverProvider,
        StockLedgerEngine stockLedgerEngine
    ) {
        this.consumptionResolverProvider = consumptionResolverProvider;
        this.stockLedgerEngine = stockLedgerEngine;
    }

    @Override
    public boolean supports(CatalogConsumptionPolicy policy) {
        return policy == CatalogConsumptionPolicy.DIRECT_UNIT;
    }

    @Override
    public void deduct(UUID tenantId, UUID branchId, UUID orderId, OrderItemSummary item, boolean allowNegative) {
        ConsumptionResolverPort resolver = consumptionResolverProvider != null
            ? consumptionResolverProvider.getIfAvailable()
            : null;
        if (resolver == null || item.dishId() == null) {
            return;
        }
        Optional<SellableConsumptionSpec> specOpt = resolver.resolveSellableConsumption(tenantId, item.dishId());
        if (specOpt.isEmpty() || specOpt.get().lines().isEmpty()) {
            log.warn("Ítem vendible directo '{}' ({}) sin inventory_item_id vinculado; se omite deducción.", item.dishName(), item.dishId());
            return;
        }

        BigDecimal orderQty = BigDecimal.valueOf(item.quantity());
        List<StockLedgerEngine.OutboundCommand> commands = new ArrayList<>();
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
                "Venta POS directa: " + item.dishName(),
                allowNegative,
                false
            ));
        }
        if (!commands.isEmpty()) {
            stockLedgerEngine.processOutboundBatch(tenantId, branchId, commands, orderId, null);
        }
    }
}
