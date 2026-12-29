package com.restaurant.app.modules.pos.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record OrderCancelledEvent(
    UUID eventId,
    UUID tenantId,
    UUID branchId,
    UUID orderId,
    UUID cashShiftId,
    String ticketNumber,
    BigDecimal totalAmount,
    String refundMethod,
    boolean wasPrepared,
    String wastePolicyApplied,
    List<OrderItemSummary> items,
    Instant cancelledAt,
    UUID cancelledBy,
    UUID authorizedBy,
    String cancellationPolicy,
    String stockDisposition,
    UUID customerId
) {
    public OrderCancelledEvent {
        items = items != null ? List.copyOf(items) : List.of();
    }

    public OrderCancelledEvent(
        UUID eventId,
        UUID tenantId,
        UUID branchId,
        UUID orderId,
        UUID cashShiftId,
        String ticketNumber,
        BigDecimal totalAmount,
        String refundMethod,
        boolean wasPrepared,
        String wastePolicyApplied,
        List<OrderItemSummary> items,
        Instant cancelledAt,
        UUID cancelledBy,
        UUID authorizedBy,
        String cancellationPolicy,
        String stockDisposition
    ) {
        this(
            eventId,
            tenantId,
            branchId,
            orderId,
            cashShiftId,
            ticketNumber,
            totalAmount,
            refundMethod,
            wasPrepared,
            wastePolicyApplied,
            items,
            cancelledAt,
            cancelledBy,
            authorizedBy,
            cancellationPolicy,
            stockDisposition,
            null
        );
    }

    public OrderCancelledEvent(
        UUID eventId,
        UUID tenantId,
        UUID branchId,
        UUID orderId,
        UUID cashShiftId,
        String ticketNumber,
        BigDecimal totalAmount,
        String refundMethod,
        boolean wasPrepared,
        String wastePolicyApplied,
        List<OrderItemSummary> items,
        Instant cancelledAt,
        UUID cancelledBy,
        UUID authorizedBy
    ) {
        this(
            eventId,
            tenantId,
            branchId,
            orderId,
            cashShiftId,
            ticketNumber,
            totalAmount,
            refundMethod,
            wasPrepared,
            wastePolicyApplied,
            items,
            cancelledAt,
            cancelledBy,
            authorizedBy,
            "KITCHEN_PREP_CHECK",
            wasPrepared ? "WASTE" : "RESTOCK"
        );
    }
}
