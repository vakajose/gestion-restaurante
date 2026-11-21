package com.restaurant.app.modules.company.api;

import java.util.List;
import java.util.Map;

public record VerticalProfileDto(
    String code,
    String displayName,
    String description,
    boolean enabled,
    boolean comingSoon,
    VerticalCapabilitiesDto capabilities,
    Map<String, String> labels,
    String defaultCancellationPolicy,
    List<VerticalTemplateOptionDto> availableTemplates
) {
    public VerticalProfileDto {
        labels = labels != null ? Map.copyOf(labels) : Map.of();
        availableTemplates = availableTemplates != null ? List.copyOf(availableTemplates) : List.of();
    }
}
