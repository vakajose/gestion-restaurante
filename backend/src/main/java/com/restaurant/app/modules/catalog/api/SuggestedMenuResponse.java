package com.restaurant.app.modules.catalog.api;

import java.time.LocalDate;
import java.util.UUID;

public record SuggestedMenuResponse(
    UUID branchId,
    String branchTimezone,
    LocalDate serviceDate,
    String dayOfWeek,
    DailyMenuDto suggestedMenu,
    DailyMenuDto fallbackFullCatalogMenu,
    boolean hasDefaultForToday
) {
}
