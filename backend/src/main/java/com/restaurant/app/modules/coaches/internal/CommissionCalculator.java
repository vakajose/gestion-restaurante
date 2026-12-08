package com.restaurant.app.modules.coaches.internal;

import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.modules.coaches.api.CommissionType;

import java.math.BigDecimal;
import java.math.RoundingMode;

final class CommissionCalculator {

    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");

    private CommissionCalculator() {
    }

    static BigDecimal calculate(
        CommissionType commissionType,
        BigDecimal policyValue,
        BigDecimal grossAmount,
        BigDecimal explicitOverride
    ) {
        BigDecimal safeGross = grossAmount != null ? grossAmount : BigDecimal.ZERO;
        if (safeGross.compareTo(BigDecimal.ZERO) < 0) {
            throw new ValidationException("El monto bruto de la operación no puede ser negativo.");
        }

        if (explicitOverride != null) {
            if (explicitOverride.compareTo(BigDecimal.ZERO) < 0) {
                throw new ValidationException("La comisión manual no puede ser negativa.");
            }
            return explicitOverride.setScale(2, RoundingMode.HALF_UP);
        }

        CommissionType safeType = commissionType != null ? commissionType : CommissionType.NONE;
        BigDecimal safePolicy = policyValue != null ? policyValue : BigDecimal.ZERO;
        if (safePolicy.compareTo(BigDecimal.ZERO) < 0) {
            throw new ValidationException("El valor de política de comisión no puede ser negativo.");
        }

        return switch (safeType) {
            case PERCENTAGE -> {
                if (safePolicy.compareTo(ONE_HUNDRED) > 0) {
                    throw new ValidationException("El porcentaje de comisión no puede superar 100%.");
                }
                yield safeGross
                    .multiply(safePolicy)
                    .divide(ONE_HUNDRED, 2, RoundingMode.HALF_UP);
            }
            case FIXED_PER_SESSION -> safePolicy.setScale(2, RoundingMode.HALF_UP);
            case NONE -> BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        };
    }
}
