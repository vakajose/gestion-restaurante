package com.restaurant.app.modules.compensation.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record StaffSettlementItemDto(
    UUID id,
    UUID settlementBatchId,
    SettlementItemType itemType,
    String itemTypeLabel,
    LocalDate shiftDate,
    String disciplineName,
    String timeRangeLabel,
    BigDecimal hoursWorked,
    int validAttendances,
    int uniqueCustomers,
    boolean overlapWarning,
    BigDecimal suggestedAmount,
    BigDecimal finalAmount,
    String notes,
    Instant createdAt
) {
}
