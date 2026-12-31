package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.inventory.api.CatalogConsumptionPolicy;
import com.restaurant.app.modules.pos.api.OrderItemSummary;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
class CommercialNoInventoryStrategy implements InventoryDeductionStrategy {

    private static final Logger log = LoggerFactory.getLogger(CommercialNoInventoryStrategy.class);

    @Override
    public boolean supports(CatalogConsumptionPolicy policy) {
        return policy == CatalogConsumptionPolicy.NO_INVENTORY;
    }

    @Override
    public List<StockLedgerEngine.OutboundCommand> consumptionOf(UUID tenantId, OrderItemSummary item, boolean allowNegative) {
        log.debug("Ítem comercial/servicio libre '{}' ({}). Sin afectación en Kardex ni almacén.", item.dishName(), item.dishId());
        return List.of();
    }
}
