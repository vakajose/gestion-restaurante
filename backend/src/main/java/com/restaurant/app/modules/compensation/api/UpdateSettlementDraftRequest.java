package com.restaurant.app.modules.compensation.api;

import java.math.BigDecimal;

public record UpdateSettlementDraftRequest(
    BigDecimal manualAdjustment,
    String notes
) {
}
