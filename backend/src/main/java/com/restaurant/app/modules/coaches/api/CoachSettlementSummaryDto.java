package com.restaurant.app.modules.coaches.api;

import java.math.BigDecimal;
import java.util.UUID;

public record CoachSettlementSummaryDto(
    UUID coachId,
    String coachName,
    String specialty,
    CoachScheduleMode scheduleMode,
    CommissionType commissionType,
    BigDecimal commissionValue,
    long entriesCount,
    BigDecimal grossAmount,
    BigDecimal totalCommission,
    BigDecimal pendingCommission,
    BigDecimal paidCommission
) {
}
