package com.restaurant.app.modules.compensation.api;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record UpsertCompensationPolicyRequest(
    UUID branchId,
    @NotNull(message = "El colaborador es obligatorio.")
    UUID staffMemberId,
    UUID disciplineId,
    @NotNull(message = "La modalidad de compensación es obligatoria.")
    CompensationMode compensationMode,
    CompensationPeriodUnit periodUnit,
    @NotNull(message = "El monto o tarifa es obligatorio.")
    @DecimalMin(value = "0.00", message = "El monto no puede ser negativo.")
    BigDecimal rateAmount,
    LocalDate effectiveFrom,
    String notes
) {
}
