package com.restaurant.app.modules.reporting.api;

import java.time.Instant;
import java.util.UUID;

public record ReportTemplateDto(
    UUID id,
    UUID tenantId,
    String code,
    String name,
    String moduleCode,
    String reportType,
    PaperFormat paperFormat,
    StylePreset stylePreset,
    String htmlTemplate,
    String cssStyles,
    boolean isSystemPreset,
    boolean isActive,
    Instant createdAt,
    Instant updatedAt,
    Long version
) {}
