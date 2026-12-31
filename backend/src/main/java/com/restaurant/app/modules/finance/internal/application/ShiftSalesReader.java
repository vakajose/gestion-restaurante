package com.restaurant.app.modules.finance.internal.application;

import com.restaurant.app.modules.finance.internal.domain.MethodAmount;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Puerto de salida: ventas de un turno. */
public interface ShiftSalesReader {

    record SoldOrder(
        UUID id,
        String ticketNumber,
        Instant createdAt,
        String customerName,
        String paymentMethod,
        BigDecimal totalAmount,
        String orderStatus,
        String orderType,
        String cancellationReason,
        Integer receiptPrintCount,
        Instant lastPrintedAt
    ) {}

    record OrderPayment(UUID orderId, String paymentMethod, BigDecimal amount) {}

    /** Solo ventas pagadas. */
    List<MethodAmount> paidByMethod(UUID tenantId, UUID shiftId);

    List<SoldOrder> orders(UUID tenantId, UUID shiftId);

    List<OrderPayment> payments(UUID tenantId, UUID shiftId);
}
