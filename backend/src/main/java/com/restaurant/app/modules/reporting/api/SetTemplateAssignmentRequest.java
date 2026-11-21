package com.restaurant.app.modules.reporting.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record SetTemplateAssignmentRequest(
    UUID branchId,

    @NotBlank @Size(max = 30)
    String moduleCode,

    @NotBlank @Size(max = 50)
    String reportType,

    @NotNull
    UUID templateId
) {}
