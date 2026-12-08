package com.restaurant.app.modules.coaches.api;

import jakarta.validation.constraints.NotEmpty;

import java.util.List;
import java.util.UUID;

public record SettleCommissionsRequest(
    @NotEmpty List<UUID> entryIds,
    String notes
) {
    public SettleCommissionsRequest {
        entryIds = entryIds != null ? List.copyOf(entryIds) : List.of();
    }
}
