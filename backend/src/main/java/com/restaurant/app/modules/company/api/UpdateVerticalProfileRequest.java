package com.restaurant.app.modules.company.api;

import java.util.List;
import java.util.Map;

public record UpdateVerticalProfileRequest(
    String displayName,
    String description,
    Boolean enabled,
    Boolean comingSoon,
    String defaultCancellationPolicy,
    VerticalCapabilitiesDto capabilities,
    Map<String, String> labels,
    List<VerticalMenuSectionDto> menuSections
) {
    public UpdateVerticalProfileRequest {
        labels = labels != null ? Map.copyOf(labels) : null;
        menuSections = menuSections != null ? List.copyOf(menuSections) : null;
    }
}
