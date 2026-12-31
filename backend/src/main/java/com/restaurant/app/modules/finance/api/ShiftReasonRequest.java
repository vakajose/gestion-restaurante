package com.restaurant.app.modules.finance.api;

import jakarta.validation.constraints.Size;

public record ShiftReasonRequest(
    @Size(max = 1000, message = "El motivo no puede superar los 1000 caracteres")
    String reason
) {}
