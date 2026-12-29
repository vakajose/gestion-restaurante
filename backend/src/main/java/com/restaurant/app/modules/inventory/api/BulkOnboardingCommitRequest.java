package com.restaurant.app.modules.inventory.api;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.UUID;

public record BulkOnboardingCommitRequest(
    @NotNull(message = "El identificador idempotente clientBatchId es obligatorio")
    UUID clientBatchId,

    UUID branchId,

    @NotEmpty(message = "Debe incluir al menos una fila para confirmar")
    List<BulkOnboardingRowRequest> rows
) {
    public BulkOnboardingCommitRequest {
        rows = rows != null ? List.copyOf(rows) : List.of();
    }
}
