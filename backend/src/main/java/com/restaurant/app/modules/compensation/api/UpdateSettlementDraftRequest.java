package com.restaurant.app.modules.compensation.api;

import jakarta.validation.Valid;

import java.math.BigDecimal;
import java.util.List;

public record UpdateSettlementDraftRequest(
    BigDecimal manualAdjustment,
    String notes,
    List<@Valid SettlementManualLineRequest> manualLines
) {
    public UpdateSettlementDraftRequest {
        manualLines = manualLines != null ? List.copyOf(manualLines) : null;
    }

    public UpdateSettlementDraftRequest(BigDecimal manualAdjustment, String notes) {
        this(manualAdjustment, notes, null);
    }
}
