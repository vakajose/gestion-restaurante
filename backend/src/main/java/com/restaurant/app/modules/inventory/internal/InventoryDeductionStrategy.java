package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.inventory.api.CatalogConsumptionPolicy;
import com.restaurant.app.modules.pos.api.OrderItemSummary;

import java.util.List;
import java.util.UUID;

interface InventoryDeductionStrategy {

    boolean supports(CatalogConsumptionPolicy policy);

    /** Salidas de stock que corresponden a una línea de venta. */
    List<StockLedgerEngine.OutboundCommand> consumptionOf(UUID tenantId, OrderItemSummary item, boolean allowNegative);
}
