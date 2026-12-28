package com.restaurant.app.modules.compensation.api;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record UpdateCompensationPolicyRequest(
    UUID branchId,
    @NotBlank(message = "El nombre de la política es obligatorio.")
    @Size(max = 120, message = "El nombre no puede exceder 120 caracteres.")
    String name,
    @NotNull(message = "La modalidad de cálculo es obligatoria.")
    CompensationMode compensationMode,
    CompensationPeriodUnit periodUnit,
    @NotNull(message = "El monto o porcentaje es obligatorio.")
    @DecimalMin(value = "0.00", message = "El monto o porcentaje no puede ser negativo.")
    BigDecimal rateAmount,
    CompensationPolicyConfigDto config,
    @Size(max = 2000, message = "Las notas no pueden exceder 2000 caracteres.")
    String notes
) {
}
