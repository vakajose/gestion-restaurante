package com.restaurant.app.modules.pos.api;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record CreateOrderPaymentRequest(
    @NotBlank(message = "El método de pago es obligatorio")
    String paymentMethod,

    @NotNull(message = "El monto del pago es obligatorio")
    @DecimalMin(value = "0.01", message = "El monto del pago debe ser mayor a 0")
    BigDecimal amount
) {}
