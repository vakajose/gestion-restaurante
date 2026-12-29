package com.restaurant.app.modules.inventory.api;

import jakarta.validation.constraints.NotEmpty;

import java.util.List;
import java.util.UUID;

public record BulkOnboardingValidateRequest(
    UUID branchId,
    @NotEmpty(message = "Debe incluir al menos una fila para validar")
    List<BulkOnboardingRowRequest> rows
) {
    public BulkOnboardingValidateRequest {
        rows = rows != null ? List.copyOf(rows) : List.of();
    }
}
