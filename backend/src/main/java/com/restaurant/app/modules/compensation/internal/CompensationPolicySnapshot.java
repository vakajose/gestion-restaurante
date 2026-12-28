package com.restaurant.app.modules.compensation.internal;

import com.restaurant.app.modules.compensation.api.CompensationMode;
import com.restaurant.app.modules.compensation.api.CompensationPeriodUnit;
import com.restaurant.app.modules.compensation.api.CompensationPolicyConfigDto;

import java.math.BigDecimal;
import java.util.UUID;

record CompensationPolicySnapshot(
    UUID policyId,
    String policyName,
    CompensationMode mode,
    CompensationPeriodUnit periodUnit,
    BigDecimal rateAmount,
    CompensationPolicyConfigDto config
) {
    CompensationPolicySnapshot {
        mode = mode != null ? mode : CompensationMode.MANUAL_ONLY;
        rateAmount = rateAmount != null ? rateAmount : BigDecimal.ZERO;
        config = config != null ? config : CompensationPolicyConfigDto.empty();
    }

    static CompensationPolicySnapshot manualDefault() {
        return new CompensationPolicySnapshot(
            null,
            "Sin política asignada (Solo evidencia)",
            CompensationMode.MANUAL_ONLY,
            null,
            BigDecimal.ZERO,
            CompensationPolicyConfigDto.empty()
        );
    }
}
