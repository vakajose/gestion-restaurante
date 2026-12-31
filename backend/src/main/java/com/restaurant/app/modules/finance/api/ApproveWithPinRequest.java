package com.restaurant.app.modules.finance.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record ApproveWithPinRequest(
    @NotBlank(message = "El PIN es obligatorio")
    @Pattern(regexp = "^\\d{4,6}$", message = "El PIN debe tener entre 4 y 6 dígitos")
    String pin,

    String notes,

    String refundSource
) {}
