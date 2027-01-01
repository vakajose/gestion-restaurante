package com.restaurant.app.modules.finance.api;

import java.util.List;
import java.util.UUID;

/** Puestos de venta de una sucursal. Caja define el puerto e Inventario lo implementa. */
public interface SalesCounterDirectory {

    record Counter(UUID id, String name) {}

    /** Mostradores activos, con el principal primero. Vacío si el negocio no cuadra mostrador. */
    List<Counter> activeCounters(UUID tenantId, UUID branchId);
}
