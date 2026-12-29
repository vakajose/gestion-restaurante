package com.restaurant.app.modules.inventory.api;

import java.util.List;
import java.util.UUID;

public record BulkOnboardingRowValidationDto(
    int rowNumber,
    String code,
    String name,
    boolean valid,
    UUID resolvedCategoryId,
    InventoryItemNature resolvedItemNature,
    List<String> errors,
    List<String> warnings
) {
    public BulkOnboardingRowValidationDto {
        errors = errors != null ? List.copyOf(errors) : List.of();
        warnings = warnings != null ? List.copyOf(warnings) : List.of();
    }
}
