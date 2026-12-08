package com.restaurant.app.modules.coaches.api;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record RecordCoachCommissionRequest(
    UUID branchId,
    @NotNull UUID coachId,
    LocalDate entryDate,
    CommissionSourceType sourceType,
    @Size(max = 120) String sourceReference,
    @Size(max = 160) String customerName,
    @NotBlank @Size(max = 160) String serviceName,
    @NotNull @DecimalMin("0.00") BigDecimal grossAmount,
    @DecimalMin("0.00") BigDecimal overrideCommissionAmount,
    @Size(max = 1000) String notes
) {
}
