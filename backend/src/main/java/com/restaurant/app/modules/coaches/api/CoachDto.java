package com.restaurant.app.modules.coaches.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record CoachDto(
    UUID id,
    UUID tenantId,
    UUID branchId,
    UUID userId,
    String fullName,
    String documentNumber,
    String phone,
    String email,
    String specialty,
    CoachScheduleMode scheduleMode,
    CommissionType commissionType,
    BigDecimal commissionValue,
    BigDecimal baseSalary,
    CoachStatus status,
    String notes,
    Instant createdAt,
    Instant updatedAt
) {
}
