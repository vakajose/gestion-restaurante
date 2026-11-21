package com.restaurant.app.modules.pos.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

public record PricingRuleDto(
    UUID id,
    UUID tenantId,
    UUID branchId,
    String name,
    String description,
    String ruleType,
    String conditionsJson,
    LocalDate startDate,
    LocalDate endDate,
    LocalTime startTime,
    LocalTime endTime,
    String discountType,
    BigDecimal discountValue,
    String targetScope,
    boolean autoApply,
    boolean isActive,
    Instant createdAt,
    Long version
) {
}
