package com.restaurant.app.modules.inventory.internal.replenishment.application;

import java.util.UUID;

/** Puerto de salida: las jornadas, que pertenecen a otro módulo. */
public interface SessionDirectory {

    boolean isOpen(UUID tenantId, UUID branchId, UUID serviceSessionId);
}
