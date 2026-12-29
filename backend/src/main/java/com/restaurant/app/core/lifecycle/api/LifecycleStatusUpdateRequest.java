package com.restaurant.app.core.lifecycle.api;

import jakarta.validation.constraints.NotNull;

public record LifecycleStatusUpdateRequest(
    @NotNull(message = "El estado isActive es obligatorio")
    Boolean isActive,
    LifecycleExecutionRequest execution
) {
}
