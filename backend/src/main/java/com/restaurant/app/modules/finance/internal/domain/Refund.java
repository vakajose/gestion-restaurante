package com.restaurant.app.modules.finance.internal.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Devolución registrada en el turno abierto de quien la ejecuta. */
public record Refund(
    UUID id,
    UUID tenantId,
    UUID branchId,
    UUID orderId,
    String ticketNumber,
    UUID shiftId,
    UUID saleShiftId,
    RefundMethod method,
    RefundSource source,
    BigDecimal amount,
    String reason,
    UUID authorizationId,
    UUID requestedBy,
    UUID authorizedBy,
    Instant createdAt
) {

    public Refund {
        amount = Money.of(amount);
    }

    public boolean leavesTheDrawer() {
        return source == RefundSource.DRAWER;
    }

    /** La venta se cobró en un turno distinto del que la devuelve. */
    public boolean fromEarlierShift() {
        return saleShiftId != null && !saleShiftId.equals(shiftId);
    }
}
