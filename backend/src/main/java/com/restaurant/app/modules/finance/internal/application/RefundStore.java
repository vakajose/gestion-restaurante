package com.restaurant.app.modules.finance.internal.application;

import com.restaurant.app.modules.finance.internal.domain.Refund;

import java.util.List;
import java.util.UUID;

/** Puerto de salida: devoluciones registradas. */
public interface RefundStore {

    void save(Refund refund);

    /** Más recientes primero. */
    List<Refund> listByShift(UUID tenantId, UUID shiftId);
}
