package com.restaurant.app.modules.company.api;

import java.time.Instant;

public record TenantProgramOverrideDto(
    String programCode,
    String effect,
    String reason,
    Instant updatedAt
) {
}
