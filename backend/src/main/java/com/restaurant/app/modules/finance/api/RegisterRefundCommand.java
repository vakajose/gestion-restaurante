package com.restaurant.app.modules.finance.api;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Devolución de una venta anulada. {@code method} es CASH o DIGITAL; {@code source} solo aplica a la
 * digital y lo elige quien autoriza: BUSINESS_ACCOUNT o EXTERNAL.
 */
public record RegisterRefundCommand(
    UUID tenantId,
    UUID branchId,
    UUID orderId,
    String ticketNumber,
    UUID saleShiftId,
    BigDecimal amount,
    String method,
    String source,
    String reason,
    UUID authorizationId,
    UUID requestedBy,
    UUID authorizedBy
) {}
