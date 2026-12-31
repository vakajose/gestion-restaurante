package com.restaurant.app.modules.finance.internal.application;

import com.restaurant.app.modules.finance.api.ExpenseDto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Puerto de salida: gastos de un turno. */
public interface ShiftExpenses {

    /** Total aprobado y pagado con efectivo de la gaveta. */
    BigDecimal approvedFromDrawer(UUID tenantId, UUID shiftId);

    int countApproved(UUID tenantId, UUID shiftId);

    int countPending(UUID tenantId, UUID shiftId);

    List<ExpenseDto> list(UUID tenantId, UUID shiftId);
}
