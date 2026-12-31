package com.restaurant.app.modules.finance.internal.application;

import java.time.ZoneId;
import java.util.UUID;

/** Puerto de salida: configuración de caja. Si no se puede leer, vale el comportamiento por defecto. */
public interface ShiftSettings {

    boolean onlySupervisorsOpen(UUID tenantId, UUID branchId);

    boolean oneShiftPerCashier(UUID tenantId, UUID branchId);

    boolean opensFullCatalogByDefault(UUID tenantId, UUID branchId);

    /** Regla de autoaprobación compartida con los gastos. */
    boolean allowsSelfApproval(UUID tenantId, UUID branchId);

    ZoneId timezoneOf(UUID branchId);
}
