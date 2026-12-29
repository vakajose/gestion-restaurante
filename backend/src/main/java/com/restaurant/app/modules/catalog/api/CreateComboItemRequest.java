package com.restaurant.app.modules.catalog.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import java.util.UUID;

public record CreateComboItemRequest(
    @NotBlank(message = "El nombre del componente es obligatorio") String name,
    String selectionMode,
    boolean isRequired,
    UUID defaultDishId,
    @Min(value = 1, message = "La cantidad debe ser al menos 1") int quantity,
    int sortOrder,
    List<@Valid CreateComboItemOptionRequest> options,
    String selectionSource,
    CourseType courseType,
    UUID categoryId,
    @Min(value = 0, message = "El mínimo de selecciones no puede ser negativo") Integer minSelections,
    @Min(value = 0, message = "El máximo de selecciones no puede ser negativo") Integer maxSelections
) {
    public CreateComboItemRequest(
        String name,
        String selectionMode,
        boolean isRequired,
        UUID defaultDishId,
        int quantity,
        int sortOrder,
        List<CreateComboItemOptionRequest> options
    ) {
        this(
            name,
            selectionMode,
            isRequired,
            defaultDishId,
            quantity,
            sortOrder,
            options,
            "CHOICE".equalsIgnoreCase(selectionMode) ? "SPECIFIC_OPTIONS" : "FIXED",
            null,
            null,
            null,
            null
        );
    }

    public CreateComboItemRequest(
        String name,
        String selectionMode,
        boolean isRequired,
        UUID defaultDishId,
        int quantity,
        int sortOrder,
        List<CreateComboItemOptionRequest> options,
        String selectionSource,
        CourseType courseType
    ) {
        this(
            name,
            selectionMode,
            isRequired,
            defaultDishId,
            quantity,
            sortOrder,
            options,
            selectionSource,
            courseType,
            null,
            null,
            null
        );
    }

    public CreateComboItemRequest {
        options = options != null ? List.copyOf(options) : List.of();
    }

    public String resolvedSelectionSource() {
        if (selectionSource != null && !selectionSource.isBlank()) {
            return selectionSource.trim().toUpperCase();
        }
        if (categoryId != null) {
            return "CATEGORY";
        }
        return "CHOICE".equalsIgnoreCase(selectionMode) ? "SPECIFIC_OPTIONS" : "FIXED";
    }

    public int resolvedMinSelections() {
        if (minSelections != null) {
            return minSelections;
        }
        return isRequired ? 1 : 0;
    }

    public int resolvedMaxSelections() {
        if (maxSelections != null) {
            return maxSelections;
        }
        return Math.max(resolvedMinSelections(), 1);
    }

    public boolean resolvedIsRequired() {
        if (minSelections != null) {
            return minSelections > 0;
        }
        return isRequired;
    }
}
