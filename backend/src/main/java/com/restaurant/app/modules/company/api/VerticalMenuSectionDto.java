package com.restaurant.app.modules.company.api;

import java.util.List;

public record VerticalMenuSectionDto(
    String id,
    String caption,
    Boolean visible,
    List<VerticalMenuItemDto> items
) {
    public VerticalMenuSectionDto {
        visible = visible != null ? visible : Boolean.TRUE;
        items = items != null ? List.copyOf(items) : List.of();
    }
}
