package com.restaurant.app.modules.subscriptions.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.UUID;

public record ReplacePlanTriggersRequest(
    @NotNull List<@Valid TriggerItem> triggers
) {
    public ReplacePlanTriggersRequest {
        triggers = triggers != null ? List.copyOf(triggers) : List.of();
    }

    public record TriggerItem(
        @NotNull TriggerSource triggerSource,
        UUID catalogItemId,
        CatalogItemKind catalogItemKind,
        @Min(1) Integer quantityMultiplier,
        Boolean isActive
    ) {
    }
}
