package com.restaurant.app.modules.inventory.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public record CountApplyRequest(
    UUID sessionId,
    UUID branchId,
    UUID categoryId,
    @Size(max = 500, message = "Las notas no pueden superar 500 caracteres")
    String notes,
    List<@Valid CountPreviewLineRequest> lines
) {
    public CountApplyRequest {
        lines = lines != null ? List.copyOf(lines) : List.of();
    }
}
