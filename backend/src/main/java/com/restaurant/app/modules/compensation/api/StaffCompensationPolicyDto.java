package com.restaurant.app.modules.compensation.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record StaffCompensationPolicyDto(
    UUID id,
    UUID tenantId,
    UUID branchId,
    UUID staffMemberId,
    String staffMemberName,
    UUID disciplineId,
    String disciplineName,
    CompensationMode compensationMode,
    String compensationModeLabel,
    CompensationPeriodUnit periodUnit,
    String periodUnitLabel,
    BigDecimal rateAmount,
    LocalDate effectiveFrom,
    boolean active,
    String notes,
    Instant createdAt,
    Instant updatedAt
) {
}
