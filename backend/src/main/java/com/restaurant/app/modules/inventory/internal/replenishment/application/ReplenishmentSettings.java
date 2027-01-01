package com.restaurant.app.modules.inventory.internal.replenishment.application;

import com.restaurant.app.modules.inventory.internal.replenishment.domain.InitialStockMode;
import java.util.UUID;

/** Puerto de salida: lo que la sucursal configuró. */
public interface ReplenishmentSettings {

    InitialStockMode mode(UUID tenantId, UUID branchId);

    /** Desde cuántos productos se muestra un resumen en vez de la tabla completa. */
    int summaryThreshold(UUID tenantId, UUID branchId);
}
