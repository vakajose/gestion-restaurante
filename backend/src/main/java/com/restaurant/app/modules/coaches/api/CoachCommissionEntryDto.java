package com.restaurant.app.modules.coaches.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record CoachCommissionEntryDto(
    UUID id,
    UUID tenantId,
    UUID branchId,
    UUID coachId,
    String coachName,
    LocalDate entryDate,
    CommissionSourceType sourceType,
    String sourceReference,
    String customerName,
    String serviceName,
    BigDecimal grossAmount,
    BigDecimal commissionRateOrFixed,
    BigDecimal commissionAmount,
    CommissionSettlementStatus settlementStatus,
    Instant settledAt,
    UUID settledBy,
    String notes,
    Instant createdAt
) {
}
