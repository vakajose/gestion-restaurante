package com.restaurant.app.modules.reporting.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateReportTemplateRequest(
    @NotBlank @Size(max = 120)
    String name,

    @NotNull
    PaperFormat paperFormat,

    @NotNull
    StylePreset stylePreset,

    @NotBlank
    String htmlTemplate,

    @NotNull
    String cssStyles,

    Boolean isActive
) {}
