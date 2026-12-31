package com.restaurant.app.modules.finance.internal.application;

import java.util.UUID;

/** Puerto de salida: el plan de la empresa permite operar ventas y caja. */
public interface PlanGuard {

    void assertCashOperationsAllowed(UUID tenantId);
}
