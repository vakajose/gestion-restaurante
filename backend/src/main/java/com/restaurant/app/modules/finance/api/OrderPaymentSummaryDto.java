package com.restaurant.app.modules.finance.api;

import java.math.BigDecimal;

public record OrderPaymentSummaryDto(
    String paymentMethod,
    BigDecimal amount
) {}
