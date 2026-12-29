package com.restaurant.app.modules.company.api;

import java.util.List;

public record UpdateTenantMenuRequest(
    List<VerticalMenuSectionDto> menuSections
) {
    public UpdateTenantMenuRequest {
        menuSections = menuSections != null ? List.copyOf(menuSections) : List.of();
    }
}
