package com.restaurant.app.modules.finance.api;

public record DecideAuthorizationRequest(
    String notes,
    /** Solo para anulaciones devueltas en digital: BUSINESS_ACCOUNT o EXTERNAL. */
    String refundSource
) {}
