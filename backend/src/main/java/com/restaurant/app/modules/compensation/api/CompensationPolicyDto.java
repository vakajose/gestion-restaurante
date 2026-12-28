package com.restaurant.app.modules.compensation.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record CompensationPolicyDto(
    UUID id,
    UUID tenantId,
    UUID branchId,
    String name,
    CompensationMode compensationMode,
    String compensationModeLabel,
    CompensationPeriodUnit periodUnit,
    String periodUnitLabel,
    BigDecimal rateAmount,
    CompensationPolicyConfigDto config,
    boolean active,
    long activeAssignmentsCount,
    String notes,
    Instant createdAt,
    Instant updatedAt
) {
}
