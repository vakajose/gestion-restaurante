package com.restaurant.app.modules.finance.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record CashShiftDto(
    UUID id,
    UUID tenantId,
    UUID branchId,
    UUID openedBy,
    String openedByName,
    UUID closedBy,
    String closedByName,
    Instant openedAt,
    Instant closedAt,
    BigDecimal initialCash,
    BigDecimal totalCashSales,
    BigDecimal totalCardSales,
    BigDecimal totalOtherSales,
    BigDecimal totalCashExpenses,
    BigDecimal totalCashRefunds,
    BigDecimal expectedCash,
    BigDecimal actualCash,
    BigDecimal difference,
    String status,
    UUID consolidatedBy,
    String consolidatedByName,
    Instant consolidatedAt,
    String consolidationNotes,
    UUID serviceSessionId,
    Map<String, BigDecimal> salesByPaymentMethod,
    String sharingMode,
    String cashierNotes,
    String returnReason,
    CounterStateDto counter,
    /** Mostrador propio; nulo si vende desde el principal. */
    UUID counterId
) {
    public CashShiftDto {
        salesByPaymentMethod = salesByPaymentMethod != null ? Map.copyOf(salesByPaymentMethod) : Map.of();
    }

    public CashShiftDto(
        UUID id,
        UUID tenantId,
        UUID branchId,
        UUID openedBy,
        String openedByName,
        UUID closedBy,
        String closedByName,
        Instant openedAt,
        Instant closedAt,
        BigDecimal initialCash,
        BigDecimal totalCashSales,
        BigDecimal totalCardSales,
        BigDecimal totalOtherSales,
        BigDecimal totalCashExpenses,
        BigDecimal totalCashRefunds,
        BigDecimal expectedCash,
        BigDecimal actualCash,
        BigDecimal difference,
        String status,
        UUID consolidatedBy,
        String consolidatedByName,
        Instant consolidatedAt,
        String consolidationNotes,
        UUID serviceSessionId
    ) {
        this(
            id, tenantId, branchId, openedBy, openedByName, closedBy, closedByName,
            openedAt, closedAt, initialCash, totalCashSales, totalCardSales, totalOtherSales,
            totalCashExpenses, totalCashRefunds, expectedCash, actualCash, difference,
            status, consolidatedBy, consolidatedByName, consolidatedAt, consolidationNotes,
            serviceSessionId, Map.of(), null, null, null, null, null
        );
    }
    public CashShiftDto(
        UUID id,
        UUID tenantId,
        UUID branchId,
        UUID openedBy,
        String openedByName,
        UUID closedBy,
        String closedByName,
        Instant openedAt,
        Instant closedAt,
        BigDecimal initialCash,
        BigDecimal totalCashSales,
        BigDecimal totalCardSales,
        BigDecimal totalOtherSales,
        BigDecimal totalCashExpenses,
        BigDecimal totalCashRefunds,
        BigDecimal expectedCash,
        BigDecimal actualCash,
        BigDecimal difference,
        String status,
        UUID consolidatedBy,
        String consolidatedByName,
        Instant consolidatedAt,
        String consolidationNotes
    ) {
        this(
            id, tenantId, branchId, openedBy, openedByName, closedBy, closedByName,
            openedAt, closedAt, initialCash, totalCashSales, totalCardSales, totalOtherSales,
            totalCashExpenses, totalCashRefunds, expectedCash, actualCash, difference,
            status, consolidatedBy, consolidatedByName, consolidatedAt, consolidationNotes, null
        );
    }

    public CashShiftDto(
        UUID id,
        UUID tenantId,
        UUID branchId,
        UUID openedBy,
        String openedByName,
        UUID closedBy,
        String closedByName,
        Instant openedAt,
        Instant closedAt,
        BigDecimal initialCash,
        BigDecimal totalCashSales,
        BigDecimal totalCardSales,
        BigDecimal totalOtherSales,
        BigDecimal totalCashExpenses,
        BigDecimal expectedCash,
        BigDecimal actualCash,
        BigDecimal difference,
        String status,
        UUID consolidatedBy,
        String consolidatedByName,
        Instant consolidatedAt,
        String consolidationNotes
    ) {
        this(
            id, tenantId, branchId, openedBy, openedByName, closedBy, closedByName,
            openedAt, closedAt, initialCash, totalCashSales, totalCardSales, totalOtherSales,
            totalCashExpenses, BigDecimal.ZERO, expectedCash, actualCash, difference,
            status, consolidatedBy, consolidatedByName, consolidatedAt, consolidationNotes, null
        );
    }
}
