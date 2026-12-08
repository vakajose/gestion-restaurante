package com.restaurant.app.modules.coaches.api;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record CreateCoachRequest(
    UUID branchId,
    UUID userId,
    @NotBlank @Size(max = 160) String fullName,
    @Size(max = 50) String documentNumber,
    @Size(max = 40) String phone,
    @Size(max = 160) String email,
    @Size(max = 120) String specialty,
    @NotNull CoachScheduleMode scheduleMode,
    @NotNull CommissionType commissionType,
    @NotNull @DecimalMin("0.00") BigDecimal commissionValue,
    @DecimalMin("0.00") BigDecimal baseSalary,
    @Size(max = 1000) String notes
) {
}
