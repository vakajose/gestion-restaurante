package com.restaurant.app.modules.inventory.internal.warehouse.application;

import com.restaurant.app.modules.inventory.internal.warehouse.domain.Warehouse;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WarehouseStore {

    /** Ordenados: primero el mostrador principal y después por antigüedad. */
    List<Warehouse> findByBranch(UUID tenantId, UUID branchId);

    Optional<Warehouse> findById(UUID tenantId, UUID warehouseId);

    Optional<UUID> findSalesPointId(UUID tenantId, UUID branchId);

    Warehouse save(Warehouse warehouse);

    /** Crea «Mostrador» y «Almacén» si la sucursal todavía no tiene lugares. Se puede repetir. */
    void createDefaults(UUID tenantId, UUID branchId);
}
