package com.restaurant.app.modules.subscriptions.api;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record UpdateStartDateRequest(
    @NotNull(message = "La nueva fecha de inicio es obligatoria")
    LocalDate startDate
) {
}
