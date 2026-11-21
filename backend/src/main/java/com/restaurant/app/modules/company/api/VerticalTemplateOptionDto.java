package com.restaurant.app.modules.company.api;

import java.util.List;

public record VerticalTemplateOptionDto(
    String code,
    String title,
    String subtitle,
    List<String> sampleItems,
    boolean emptyTemplate
) {
    public VerticalTemplateOptionDto {
        sampleItems = sampleItems != null ? List.copyOf(sampleItems) : List.of();
    }
}
