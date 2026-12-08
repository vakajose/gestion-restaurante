package com.restaurant.app.modules.pos.api;

import java.math.BigDecimal;

public record OrderPaymentDto(
    String paymentMethod,
    BigDecimal amount
) {}
