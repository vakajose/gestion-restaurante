package com.restaurant.app.modules.inventory.internal.stockout.application;

import com.restaurant.app.modules.inventory.internal.stockout.domain.StockOutPolicy;

import java.util.UUID;

/** Política general de una sucursal: la suya o, si no tiene, la de la empresa. */
public interface StockOutPolicySource {

    StockOutPolicy generalPolicy(UUID tenantId, UUID branchId);
}
