package com.restaurant.app.modules.inventory.internal.orderstock.application;

import com.restaurant.app.modules.inventory.internal.orderstock.domain.OrderStockApplication;
import com.restaurant.app.modules.inventory.internal.orderstock.domain.StockOperation;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface OrderStockStore {

    Optional<OrderStockApplication> find(UUID tenantId, UUID orderId, StockOperation operation);

    /** Falla si ya existe una constancia de la misma operación. */
    void add(OrderStockApplication application);

    /** Operaciones ocurridas antes de {@code moment} que movieron alguno de estos productos después. */
    boolean existsAppliedLate(UUID tenantId, UUID branchId, Set<UUID> itemIds, Instant moment);
}
