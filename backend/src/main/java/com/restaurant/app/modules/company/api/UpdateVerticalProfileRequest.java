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
    List<VerticalMenuSectionDto> menuSections,
    List<String> defaultPinnedApps
) {
    public UpdateVerticalProfileRequest(
        String displayName,
        String description,
        Boolean enabled,
        Boolean comingSoon,
        String defaultCancellationPolicy,
        VerticalCapabilitiesDto capabilities,
        Map<String, String> labels,
        List<VerticalMenuSectionDto> menuSections
    ) {
        this(
            displayName,
            description,
            enabled,
            comingSoon,
            defaultCancellationPolicy,
            capabilities,
            labels,
            menuSections,
            null
        );
    }

    public UpdateVerticalProfileRequest {
        labels = labels != null ? Map.copyOf(labels) : null;
        menuSections = menuSections != null ? List.copyOf(menuSections) : null;
        defaultPinnedApps = defaultPinnedApps != null ? List.copyOf(defaultPinnedApps) : null;
    }
}
