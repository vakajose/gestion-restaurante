package com.restaurant.app.modules.inventory.internal.warehouse.application;

import org.springframework.stereotype.Service;

import java.util.UUID;
import java.util.function.Supplier;

/** Desde qué mostrador se vende: el principal, salvo dentro de una venta de un turno con puesto propio. */
@Service
public class SalesCounters {

    private static final ScopedValue<UUID> OWN_COUNTER = ScopedValue.newInstance();

    private final WarehouseStore store;

    SalesCounters(WarehouseStore store) {
        this.store = store;
    }

    public UUID salesPointOf(UUID tenantId, UUID branchId) {
        return OWN_COUNTER.isBound() ? OWN_COUNTER.get() : mainCounterOf(tenantId, branchId);
    }

    /** El mostrador {@code ownId} o el principal, sin crear nada; nulo si la sucursal aún no tiene. */
    public UUID findCounterOf(UUID tenantId, UUID branchId, UUID ownId) {
        return ownId != null ? ownId : store.findSalesPointId(tenantId, branchId).orElse(null);
    }

    public UUID mainCounterOf(UUID tenantId, UUID branchId) {
        return store.findSalesPointId(tenantId, branchId).orElseGet(() -> {
            store.createDefaults(tenantId, branchId);
            return store.findSalesPointId(tenantId, branchId).orElseThrow();
        });
    }

    /** Ejecuta la operación vendiendo desde {@code counterId}; nulo deja el principal. */
    public <T> T sellingFrom(UUID counterId, Supplier<T> operation) {
        return counterId == null ? operation.get() : ScopedValue.where(OWN_COUNTER, counterId).call(operation::get);
    }

    public void sellingFrom(UUID counterId, Runnable operation) {
        sellingFrom(counterId, () -> {
            operation.run();
            return null;
        });
    }
}
