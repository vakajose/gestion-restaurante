package com.restaurant.app.modules.compensation.api;

import java.math.BigDecimal;
import java.util.List;

public record CompensationReportSnapshotDto(
    long totalEntries,
    BigDecimal totalCalculatedAmount,
    BigDecimal totalFinalAmount,
    BigDecimal pendingAmount,
    BigDecimal paidAmount,
    List<CompensationReportSummaryDto> byStaff,
    List<StaffSettlementBatchDto> batches
) {
    public CompensationReportSnapshotDto {
        byStaff = byStaff != null ? List.copyOf(byStaff) : List.of();
        batches = batches != null ? List.copyOf(batches) : List.of();
    }
}
