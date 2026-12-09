package com.restaurant.app.modules.reporting.api;

import java.util.List;

public record ReportDocumentDefinitionDto(
    String moduleCode,
    String moduleName,
    String reportType,
    String reportTypeName,
    String description,
    String usedIn,
    List<PaperFormat> supportedFormats,
    List<ReportVariableDto> variables
) {}
