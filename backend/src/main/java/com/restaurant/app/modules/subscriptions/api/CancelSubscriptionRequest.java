package com.restaurant.app.modules.subscriptions.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CancelSubscriptionRequest(
    @NotBlank(message = "El motivo de anulación es obligatorio")
    @Size(max = 200)
    String reason
) {
}
