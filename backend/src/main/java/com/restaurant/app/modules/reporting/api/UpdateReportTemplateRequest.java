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

    Boolean isActive,

    String visualConfig
) {
    public UpdateReportTemplateRequest(
        String name,
        PaperFormat paperFormat,
        StylePreset stylePreset,
        String htmlTemplate,
        String cssStyles,
        Boolean isActive
    ) {
        this(name, paperFormat, stylePreset, htmlTemplate, cssStyles, isActive, null);
    }
}
