package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.inventory.api.CatalogConsumptionPolicy;
import com.restaurant.app.modules.pos.api.OrderItemSummary;

import java.util.UUID;

interface InventoryDeductionStrategy {

    boolean supports(CatalogConsumptionPolicy policy);

    void deduct(UUID tenantId, UUID branchId, UUID orderId, OrderItemSummary item, boolean allowNegative);
}
