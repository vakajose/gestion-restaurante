package com.restaurant.app.modules.analytics.api;

import com.restaurant.app.modules.compensation.api.StaffSettlementBatchDto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record CoachCommissionsReportDto(
    LocalDate fromDate,
    LocalDate toDate,
    long totalEntries,
    BigDecimal totalGrossAmount,
    BigDecimal totalCommissionAmount,
    BigDecimal pendingCommissionAmount,
    BigDecimal paidCommissionAmount,
    List<CoachSummaryRow> byCoach,
    List<StaffSettlementBatchDto> entries
) {
    public CoachCommissionsReportDto {
        byCoach = byCoach != null ? List.copyOf(byCoach) : List.of();
        entries = entries != null ? List.copyOf(entries) : List.of();
    }

    public record CoachSummaryRow(
        UUID coachId,
        String coachName,
        String specialty,
        String appliedModeLabel,
        long entriesCount,
        int shiftsCoveredCount,
        BigDecimal hoursWorked,
        int validAttendancesCount,
        BigDecimal grossAmount,
        BigDecimal totalCommission,
        BigDecimal pendingCommission,
        BigDecimal paidCommission
    ) {
    }
}
