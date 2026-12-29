package com.restaurant.app.modules.reporting.api;

public record ReportVariableDto(
    String key,
    String label,
    String group,
    String sampleValue
) {}
