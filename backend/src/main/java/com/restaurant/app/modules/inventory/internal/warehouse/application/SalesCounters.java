package com.restaurant.app.modules.inventory.internal.warehouse.application;

import org.springframework.stereotype.Service;

import java.util.UUID;

/** Desde qué mostrador se vende en una sucursal. */
@Service
public class SalesCounters {

    private final WarehouseStore store;

    SalesCounters(WarehouseStore store) {
        this.store = store;
    }

    public UUID salesPointOf(UUID tenantId, UUID branchId) {
        return store.findSalesPointId(tenantId, branchId).orElseGet(() -> {
            store.createDefaults(tenantId, branchId);
            return store.findSalesPointId(tenantId, branchId).orElseThrow();
        });
    }
}
