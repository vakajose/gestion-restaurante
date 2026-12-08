package com.restaurant.app.modules.analytics.api;

import com.restaurant.app.modules.coaches.api.CoachCommissionEntryDto;
import com.restaurant.app.modules.coaches.api.CoachSettlementSummaryDto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record CoachCommissionsReportDto(
    LocalDate fromDate,
    LocalDate toDate,
    long totalEntries,
    BigDecimal totalGrossAmount,
    BigDecimal totalCommissionAmount,
    BigDecimal pendingCommissionAmount,
    BigDecimal paidCommissionAmount,
    List<CoachSettlementSummaryDto> byCoach,
    List<CoachCommissionEntryDto> entries
) {
    public CoachCommissionsReportDto {
        byCoach = byCoach != null ? List.copyOf(byCoach) : List.of();
        entries = entries != null ? List.copyOf(entries) : List.of();
    }
}
