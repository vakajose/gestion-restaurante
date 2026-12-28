package com.restaurant.app.modules.compensation.api;

import java.math.BigDecimal;
import java.util.UUID;

public record PlanSessionBreakdownDto(
    UUID planId,
    String planName,
    String planModeLabel,
    int validAttendances,
    int uniqueCustomers,
    boolean courtesy,
    boolean catalogFallbackUsed,
    BigDecimal sessionReferenceValueMin,
    BigDecimal sessionReferenceValueMax,
    BigDecimal totalSessionValue,
    BigDecimal percentageApplied,
    BigDecimal calculatedCompensation
) {
}
