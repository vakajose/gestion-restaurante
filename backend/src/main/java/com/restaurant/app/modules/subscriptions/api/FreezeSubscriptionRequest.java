package com.restaurant.app.modules.subscriptions.api;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record FreezeSubscriptionRequest(
    @NotNull(message = "La fecha de inicio de congelamiento es obligatoria")
    LocalDate freezeStartDate,

    @NotNull(message = "La fecha de fin de congelamiento es obligatoria")
    LocalDate freezeEndDate,

    @Size(max = 500)
    String reason
) {
}
