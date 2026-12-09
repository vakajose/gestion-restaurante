package com.restaurant.app.modules.finance.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record OrderAuditSummaryDto(
    UUID id,
    String ticketNumber,
    Instant createdAt,
    String customerName,
    String paymentMethod,
    BigDecimal totalAmount,
    String orderStatus,
    String orderType,
    String cancellationReason,
    List<OrderPaymentSummaryDto> payments,
    int receiptPrintCount,
    Instant lastPrintedAt
) {
    public OrderAuditSummaryDto {
        payments = payments != null ? List.copyOf(payments) : List.of();
        receiptPrintCount = Math.max(0, receiptPrintCount);
    }

    public OrderAuditSummaryDto(
        UUID id,
        String ticketNumber,
        Instant createdAt,
        String customerName,
        String paymentMethod,
        BigDecimal totalAmount,
        String orderStatus,
        String orderType,
        String cancellationReason,
        List<OrderPaymentSummaryDto> payments
    ) {
        this(id, ticketNumber, createdAt, customerName, paymentMethod, totalAmount, orderStatus, orderType, cancellationReason, payments, 0, null);
    }

    public OrderAuditSummaryDto(
        UUID id,
        String ticketNumber,
        Instant createdAt,
        String customerName,
        String paymentMethod,
        BigDecimal totalAmount,
        String orderStatus,
        String orderType,
        String cancellationReason
    ) {
        this(id, ticketNumber, createdAt, customerName, paymentMethod, totalAmount, orderStatus, orderType, cancellationReason, List.of(), 0, null);
    }
}
