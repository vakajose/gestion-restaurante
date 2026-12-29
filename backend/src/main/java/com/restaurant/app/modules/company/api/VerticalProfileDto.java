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
    List<VerticalTemplateOptionDto> availableTemplates,
    List<VerticalMenuSectionDto> menuSections,
    List<String> effectiveProgramCodes,
    List<String> defaultPinnedApps
) {
    public VerticalProfileDto(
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
        this(
            code,
            displayName,
            description,
            enabled,
            comingSoon,
            capabilities,
            labels,
            defaultCancellationPolicy,
            availableTemplates,
            List.of(),
            List.of(),
            List.of()
        );
    }

    public VerticalProfileDto(
        String code,
        String displayName,
        String description,
        boolean enabled,
        boolean comingSoon,
        VerticalCapabilitiesDto capabilities,
        Map<String, String> labels,
        String defaultCancellationPolicy,
        List<VerticalTemplateOptionDto> availableTemplates,
        List<VerticalMenuSectionDto> menuSections
    ) {
        this(
            code,
            displayName,
            description,
            enabled,
            comingSoon,
            capabilities,
            labels,
            defaultCancellationPolicy,
            availableTemplates,
            menuSections,
            List.of(),
            List.of()
        );
    }

    public VerticalProfileDto(
        String code,
        String displayName,
        String description,
        boolean enabled,
        boolean comingSoon,
        VerticalCapabilitiesDto capabilities,
        Map<String, String> labels,
        String defaultCancellationPolicy,
        List<VerticalTemplateOptionDto> availableTemplates,
        List<VerticalMenuSectionDto> menuSections,
        List<String> effectiveProgramCodes
    ) {
        this(
            code,
            displayName,
            description,
            enabled,
            comingSoon,
            capabilities,
            labels,
            defaultCancellationPolicy,
            availableTemplates,
            menuSections,
            effectiveProgramCodes,
            List.of()
        );
    }

    public VerticalProfileDto {
        labels = labels != null ? Map.copyOf(labels) : Map.of();
        availableTemplates = availableTemplates != null ? List.copyOf(availableTemplates) : List.of();
        menuSections = menuSections != null ? List.copyOf(menuSections) : List.of();
        effectiveProgramCodes = effectiveProgramCodes != null ? List.copyOf(effectiveProgramCodes) : List.of();
        defaultPinnedApps = defaultPinnedApps != null ? List.copyOf(defaultPinnedApps) : List.of();
    }
}
