package com.restaurant.app.modules.reporting.api;

import java.time.Instant;
import java.util.UUID;

public record ReportTemplateAssignmentDto(
    UUID id,
    UUID tenantId,
    UUID branchId,
    String moduleCode,
    String reportType,
    UUID templateId,
    String templateCode,
    String templateName,
    PaperFormat paperFormat,
    boolean isDefault,
    Instant updatedAt
) {}
