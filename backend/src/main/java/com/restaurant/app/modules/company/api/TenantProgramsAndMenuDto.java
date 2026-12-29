package com.restaurant.app.modules.company.api;

import java.util.List;
import java.util.UUID;

public record TenantProgramsAndMenuDto(
    UUID tenantId,
    String businessVertical,
    List<String> effectiveProgramCodes,
    List<String> inheritedProgramCodes,
    List<TenantProgramOverrideDto> overrides,
    boolean hasCustomMenu,
    List<VerticalMenuSectionDto> menuSections,
    List<SystemProgramDto> availablePrograms
) {
    public TenantProgramsAndMenuDto {
        effectiveProgramCodes = effectiveProgramCodes != null ? List.copyOf(effectiveProgramCodes) : List.of();
        inheritedProgramCodes = inheritedProgramCodes != null ? List.copyOf(inheritedProgramCodes) : List.of();
        overrides = overrides != null ? List.copyOf(overrides) : List.of();
        menuSections = menuSections != null ? List.copyOf(menuSections) : List.of();
        availablePrograms = availablePrograms != null ? List.copyOf(availablePrograms) : List.of();
    }
}
