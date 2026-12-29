package com.restaurant.app.modules.pos.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record OrderDto(
    UUID id,
    UUID tenantId,
    UUID branchId,
    UUID cashShiftId,
    UUID cashierId,
    String cashierName,
    String ticketNumber,
    String orderStatus,
    String paymentMethod,
    BigDecimal totalAmount,
    UUID clientTransactionId,
    String notes,
    Instant createdAt,
    Instant closedAt,
    List<OrderItemDto> items,
    String orderType,
    String customerName,
    String customerPhone,
    String deliveryAddress,
    BigDecimal deliveryFee,
    String deliveryNotes,
    String cancellationReason,
    String cancellationNotes,
    Instant cancelledAt,
    UUID cancelledBy,
    UUID cancellationAuthorizedBy,
    String refundMethod,
    String wastePolicyApplied,
    BigDecimal subtotalBeforeDiscounts,
    BigDecimal itemDiscountsTotal,
    String orderDiscountType,
    BigDecimal orderDiscountValue,
    BigDecimal orderDiscountAmount,
    String appliedRuleIds,
    UUID priceOverrideBy,
    UUID customerId,
    List<OrderPaymentDto> payments,
    int receiptPrintCount,
    Instant lastPrintedAt
) {
    public OrderDto {
        items = items != null ? List.copyOf(items) : List.of();
        payments = payments != null ? List.copyOf(payments) : List.of();
        orderType = (orderType != null && !orderType.isBlank()) ? orderType : "DINE_IN";
        deliveryFee = deliveryFee != null ? deliveryFee : BigDecimal.ZERO;
        itemDiscountsTotal = itemDiscountsTotal != null ? itemDiscountsTotal : BigDecimal.ZERO;
        orderDiscountType = (orderDiscountType != null && !orderDiscountType.isBlank()) ? orderDiscountType : "NONE";
        orderDiscountValue = orderDiscountValue != null ? orderDiscountValue : BigDecimal.ZERO;
        orderDiscountAmount = orderDiscountAmount != null ? orderDiscountAmount : BigDecimal.ZERO;
        receiptPrintCount = Math.max(0, receiptPrintCount);
    }

    public OrderDto(
        UUID id, UUID tenantId, UUID branchId, UUID cashShiftId,
        UUID cashierId, String cashierName, String ticketNumber, String orderStatus,
        String paymentMethod, BigDecimal totalAmount, UUID clientTransactionId, String notes,
        Instant createdAt, Instant closedAt, List<OrderItemDto> items, String orderType,
        String customerName, String customerPhone, String deliveryAddress,
        BigDecimal deliveryFee, String deliveryNotes, String cancellationReason,
        String cancellationNotes, Instant cancelledAt, UUID cancelledBy,
        UUID cancellationAuthorizedBy, String refundMethod, String wastePolicyApplied,
        BigDecimal subtotalBeforeDiscounts, BigDecimal itemDiscountsTotal,
        String orderDiscountType, BigDecimal orderDiscountValue,
        BigDecimal orderDiscountAmount, String appliedRuleIds, UUID priceOverrideBy,
        UUID customerId, List<OrderPaymentDto> payments
    ) {
        this(
            id, tenantId, branchId, cashShiftId, cashierId, cashierName, ticketNumber, orderStatus,
            paymentMethod, totalAmount, clientTransactionId, notes, createdAt, closedAt, items,
            orderType, customerName, customerPhone, deliveryAddress, deliveryFee, deliveryNotes,
            cancellationReason, cancellationNotes, cancelledAt, cancelledBy, cancellationAuthorizedBy,
            refundMethod, wastePolicyApplied, subtotalBeforeDiscounts, itemDiscountsTotal,
            orderDiscountType, orderDiscountValue, orderDiscountAmount, appliedRuleIds, priceOverrideBy,
            customerId, payments, 0, null
        );
    }

    public OrderDto(
        UUID id, UUID tenantId, UUID branchId, UUID cashShiftId,
        UUID cashierId, String cashierName, String ticketNumber, String orderStatus,
        String paymentMethod, BigDecimal totalAmount, UUID clientTransactionId, String notes,
        Instant createdAt, Instant closedAt, List<OrderItemDto> items, String orderType,
        String customerName, String customerPhone, String deliveryAddress,
        BigDecimal deliveryFee, String deliveryNotes, String cancellationReason,
        String cancellationNotes, Instant cancelledAt, UUID cancelledBy,
        UUID cancellationAuthorizedBy, String refundMethod, String wastePolicyApplied,
        BigDecimal subtotalBeforeDiscounts, BigDecimal itemDiscountsTotal,
        String orderDiscountType, BigDecimal orderDiscountValue,
        BigDecimal orderDiscountAmount, String appliedRuleIds, UUID priceOverrideBy,
        UUID customerId
    ) {
        this(
            id, tenantId, branchId, cashShiftId, cashierId, cashierName, ticketNumber, orderStatus,
            paymentMethod, totalAmount, clientTransactionId, notes, createdAt, closedAt, items,
            orderType, customerName, customerPhone, deliveryAddress, deliveryFee, deliveryNotes,
            cancellationReason, cancellationNotes, cancelledAt, cancelledBy, cancellationAuthorizedBy,
            refundMethod, wastePolicyApplied, subtotalBeforeDiscounts, itemDiscountsTotal,
            orderDiscountType, orderDiscountValue, orderDiscountAmount, appliedRuleIds, priceOverrideBy,
            customerId, List.of()
        );
    }

    public OrderDto(
        UUID id, UUID tenantId, UUID branchId, UUID cashShiftId,
        UUID cashierId, String cashierName, String ticketNumber, String orderStatus,
        String paymentMethod, BigDecimal totalAmount, UUID clientTransactionId, String notes,
        Instant createdAt, Instant closedAt, List<OrderItemDto> items, String orderType,
        String customerName, String customerPhone, String deliveryAddress,
        BigDecimal deliveryFee, String deliveryNotes, String cancellationReason,
        String cancellationNotes, Instant cancelledAt, UUID cancelledBy,
        UUID cancellationAuthorizedBy, String refundMethod, String wastePolicyApplied,
        BigDecimal subtotalBeforeDiscounts, BigDecimal itemDiscountsTotal,
        String orderDiscountType, BigDecimal orderDiscountValue,
        BigDecimal orderDiscountAmount, String appliedRuleIds, UUID priceOverrideBy
    ) {
        this(
            id, tenantId, branchId, cashShiftId, cashierId, cashierName, ticketNumber, orderStatus,
            paymentMethod, totalAmount, clientTransactionId, notes, createdAt, closedAt, items,
            orderType, customerName, customerPhone, deliveryAddress, deliveryFee, deliveryNotes,
            cancellationReason, cancellationNotes, cancelledAt, cancelledBy, cancellationAuthorizedBy,
            refundMethod, wastePolicyApplied, subtotalBeforeDiscounts, itemDiscountsTotal,
            orderDiscountType, orderDiscountValue, orderDiscountAmount, appliedRuleIds, priceOverrideBy, null
        );
    }

    public OrderDto(
        UUID id, UUID tenantId, UUID branchId, UUID cashShiftId,
        UUID cashierId, String cashierName, String ticketNumber, String orderStatus,
        String paymentMethod, BigDecimal totalAmount, UUID clientTransactionId, String notes,
        Instant createdAt, Instant closedAt, List<OrderItemDto> items, String orderType,
        String customerName, String customerPhone, String deliveryAddress,
        BigDecimal deliveryFee, String deliveryNotes, String cancellationReason,
        String cancellationNotes, Instant cancelledAt, UUID cancelledBy,
        UUID cancellationAuthorizedBy, String refundMethod, String wastePolicyApplied
    ) {
        this(
            id, tenantId, branchId, cashShiftId, cashierId, cashierName, ticketNumber, orderStatus,
            paymentMethod, totalAmount, clientTransactionId, notes, createdAt, closedAt, items,
            orderType, customerName, customerPhone, deliveryAddress, deliveryFee, deliveryNotes,
            cancellationReason, cancellationNotes, cancelledAt, cancelledBy, cancellationAuthorizedBy,
            refundMethod, wastePolicyApplied, null, BigDecimal.ZERO, "NONE", BigDecimal.ZERO, BigDecimal.ZERO, null, null, null
        );
    }

    public OrderDto(
        UUID id, UUID tenantId, UUID branchId, UUID cashShiftId,
        UUID cashierId, String cashierName, String ticketNumber, String orderStatus,
        String paymentMethod, BigDecimal totalAmount, UUID clientTransactionId, String notes,
        Instant createdAt, Instant closedAt, List<OrderItemDto> items, String orderType,
        String customerName
    ) {
        this(id, tenantId, branchId, cashShiftId, cashierId, cashierName, ticketNumber, orderStatus,
            paymentMethod, totalAmount, clientTransactionId, notes, createdAt, closedAt, items,
            orderType, customerName, null, null, BigDecimal.ZERO, null, null, null, null, null, null, null, null);
    }

    public OrderDto(
        UUID id, UUID tenantId, UUID branchId, UUID cashShiftId,
        String ticketNumber, String orderStatus, String paymentMethod,
        BigDecimal totalAmount, UUID clientTransactionId, String notes,
        Instant createdAt, Instant closedAt, List<OrderItemDto> items
    ) {
        this(id, tenantId, branchId, cashShiftId, null, null, ticketNumber, orderStatus, paymentMethod, totalAmount, clientTransactionId, notes, createdAt, closedAt, items, "DINE_IN", null);
    }

    public OrderDto(
        UUID id, UUID tenantId, UUID branchId, UUID cashShiftId, UUID cashierId,
        String ticketNumber, String orderStatus, String paymentMethod,
        BigDecimal totalAmount, UUID clientTransactionId, String notes,
        Instant createdAt, Instant closedAt, List<OrderItemDto> items
    ) {
        this(id, tenantId, branchId, cashShiftId, cashierId, null, ticketNumber, orderStatus, paymentMethod, totalAmount, clientTransactionId, notes, createdAt, closedAt, items, "DINE_IN", null);
    }
}
