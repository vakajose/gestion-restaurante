package com.restaurant.app.modules.finance.api;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** Caja define el puerto e Inventario lo implementa: Caja nunca conoce el inventario. */
public interface ShiftStockIncidents {

    /** Las ventas sin resolver entre las indicadas. */
    List<StockIncidentDto> ofOrders(UUID tenantId, Collection<UUID> orderIds);
}
