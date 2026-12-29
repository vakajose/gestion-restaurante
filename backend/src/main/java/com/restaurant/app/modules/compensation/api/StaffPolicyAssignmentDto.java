package com.restaurant.app.modules.compensation.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record StaffPolicyAssignmentDto(
    UUID id,
    UUID tenantId,
    UUID branchId,
    UUID staffMemberId,
    String staffMemberName,
    UUID disciplineId,
    String disciplineName,
    UUID policyId,
    String policyName,
    CompensationMode compensationMode,
    String compensationModeLabel,
    CompensationPeriodUnit periodUnit,
    String periodUnitLabel,
    BigDecimal rateAmount,
    CompensationPolicyConfigDto config,
    LocalDate effectiveFrom,
    LocalDate effectiveUntil,
    boolean current,
    String notes,
    Instant createdAt
) {
}
