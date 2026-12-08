package com.restaurant.app.modules.coaches.api;

import java.math.BigDecimal;
import java.util.List;

public record CoachCommissionReportSnapshotDto(
    long totalEntries,
    BigDecimal totalGrossAmount,
    BigDecimal totalCommissionAmount,
    BigDecimal pendingCommissionAmount,
    BigDecimal paidCommissionAmount,
    List<CoachSettlementSummaryDto> byCoach,
    List<CoachCommissionEntryDto> entries
) {
    public CoachCommissionReportSnapshotDto {
        byCoach = byCoach != null ? List.copyOf(byCoach) : List.of();
        entries = entries != null ? List.copyOf(entries) : List.of();
    }
}
