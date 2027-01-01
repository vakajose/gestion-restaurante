package com.restaurant.app.modules.finance.api;

import java.util.UUID;

/** La jornada vista desde otros módulos: solo si sigue abierta. */
public interface ServiceSessionAccess {

    boolean isOpen(UUID tenantId, UUID branchId, UUID serviceSessionId);
}
