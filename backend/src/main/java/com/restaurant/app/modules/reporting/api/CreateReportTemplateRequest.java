package com.restaurant.app.modules.reporting.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateReportTemplateRequest(
    @NotBlank @Size(max = 60)
    String code,

    @NotBlank @Size(max = 120)
    String name,

    @NotBlank @Size(max = 30)
    String moduleCode,

    @NotBlank @Size(max = 50)
    String reportType,

    @NotNull
    PaperFormat paperFormat,

    @NotNull
    StylePreset stylePreset,

    @NotBlank
    String htmlTemplate,

    @NotNull
    String cssStyles,

    String visualConfig
) {
    public CreateReportTemplateRequest(
        String code,
        String name,
        String moduleCode,
        String reportType,
        PaperFormat paperFormat,
        StylePreset stylePreset,
        String htmlTemplate,
        String cssStyles
    ) {
        this(code, name, moduleCode, reportType, paperFormat, stylePreset, htmlTemplate, cssStyles, null);
    }
}
