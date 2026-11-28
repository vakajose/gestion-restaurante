package com.restaurant.app.modules.company.api;

import java.util.List;

public record UpdateTenantProgramsRequest(
    List<OverrideEntry> overrides
) {
    public UpdateTenantProgramsRequest {
        overrides = overrides != null ? List.copyOf(overrides) : List.of();
    }

    public record OverrideEntry(
        String programCode,
        String effect,
        String reason
    ) {
    }
}
