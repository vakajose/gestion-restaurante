package com.restaurant.app.modules.compensation.api;

import java.math.BigDecimal;
import java.util.UUID;

public record CompensationReportSummaryDto(
    UUID staffMemberId,
    String staffMemberName,
    String specialty,
    CompensationMode appliedMode,
    String appliedModeLabel,
    long batchesCount,
    int shiftsCoveredCount,
    BigDecimal hoursWorked,
    int validAttendancesCount,
    BigDecimal pendingAmount,
    BigDecimal approvedAmount,
    BigDecimal paidAmount,
    BigDecimal totalAmount
) {
}
