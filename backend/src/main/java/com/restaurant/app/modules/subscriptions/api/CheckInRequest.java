package com.restaurant.app.modules.subscriptions.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record CheckInRequest(
    UUID branchId,

    @NotNull(message = "El tipo de credencial es obligatorio")
    CheckInCredentialType credentialType,

    @NotBlank(message = "El identificador o código QR es obligatorio")
    @Size(max = 128)
    String credentialValue,

    UUID clientEventId
) {
}
