package com.restaurant.app.modules.compensation.api;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

public record AssignStaffPolicyRequest(
    UUID branchId,
    @NotNull(message = "El colaborador es obligatorio.")
    UUID staffMemberId,
    UUID disciplineId,
    @NotNull(message = "La política de compensación es obligatoria.")
    UUID policyId,
    LocalDate effectiveFrom,
    @Size(max = 500, message = "Las notas no pueden exceder 500 caracteres.")
    String notes
) {
}
