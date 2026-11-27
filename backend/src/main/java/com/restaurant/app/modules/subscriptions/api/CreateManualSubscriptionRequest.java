package com.restaurant.app.modules.subscriptions.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

public record CreateManualSubscriptionRequest(
    @NotNull(message = "El cliente/socio es obligatorio")
    UUID customerId,

    @NotNull(message = "El plan es obligatorio")
    UUID planId,

    UUID branchId,

    LocalDate startDate
) {
}
