package com.restaurant.app.modules.finance.api;

import com.restaurant.app.modules.catalog.api.BranchServiceSessionDto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public record ServiceSessionOverviewDto(
    BranchServiceSessionDto session,
    List<CashShiftDto> shifts,
    int openShiftsCount,
    int closedShiftsCount,
    BigDecimal totalInitialCash,
    BigDecimal totalCashSales,
    BigDecimal totalCardSales,
    BigDecimal totalOtherSales,
    BigDecimal totalCashExpenses,
    BigDecimal totalCashRefunds,
    BigDecimal totalExpectedCash,
    BigDecimal totalActualCash,
    BigDecimal totalDifference,
    Map<String, BigDecimal> salesByPaymentMethod
) {
    public ServiceSessionOverviewDto {
        shifts = shifts != null ? List.copyOf(shifts) : List.of();
        totalInitialCash = totalInitialCash != null ? totalInitialCash : BigDecimal.ZERO;
        totalCashSales = totalCashSales != null ? totalCashSales : BigDecimal.ZERO;
        totalCardSales = totalCardSales != null ? totalCardSales : BigDecimal.ZERO;
        totalOtherSales = totalOtherSales != null ? totalOtherSales : BigDecimal.ZERO;
        totalCashExpenses = totalCashExpenses != null ? totalCashExpenses : BigDecimal.ZERO;
        totalCashRefunds = totalCashRefunds != null ? totalCashRefunds : BigDecimal.ZERO;
        totalExpectedCash = totalExpectedCash != null ? totalExpectedCash : BigDecimal.ZERO;
        totalActualCash = totalActualCash != null ? totalActualCash : BigDecimal.ZERO;
        totalDifference = totalDifference != null ? totalDifference : BigDecimal.ZERO;
        salesByPaymentMethod = salesByPaymentMethod != null ? Map.copyOf(salesByPaymentMethod) : Map.of();
    }

    public ServiceSessionOverviewDto(
        BranchServiceSessionDto session,
        List<CashShiftDto> shifts,
        int openShiftsCount,
        int closedShiftsCount,
        BigDecimal totalInitialCash,
        BigDecimal totalCashSales,
        BigDecimal totalCardSales,
        BigDecimal totalOtherSales,
        BigDecimal totalCashExpenses,
        BigDecimal totalCashRefunds,
        BigDecimal totalExpectedCash,
        BigDecimal totalActualCash,
        BigDecimal totalDifference
    ) {
        this(
            session, shifts, openShiftsCount, closedShiftsCount,
            totalInitialCash, totalCashSales, totalCardSales, totalOtherSales,
            totalCashExpenses, totalCashRefunds, totalExpectedCash, totalActualCash,
            totalDifference, Map.of()
        );
    }
}
