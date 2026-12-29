package com.restaurant.app.modules.inventory.api;

import java.util.List;

public record BulkOnboardingValidateResponse(
    int totalRows,
    int validRows,
    int invalidRows,
    boolean canCommit,
    List<BulkOnboardingRowValidationDto> rows
) {
    public BulkOnboardingValidateResponse {
        rows = rows != null ? List.copyOf(rows) : List.of();
    }
}
