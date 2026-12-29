package com.restaurant.app.modules.compensation.internal;

import com.restaurant.app.modules.compensation.api.CompensationMode;

import java.math.BigDecimal;
import java.math.RoundingMode;

final class CompensationCalculator {

    private CompensationCalculator() {
    }

    static BigDecimal calculate(
        CompensationMode mode,
        BigDecimal rateAmount,
        int shiftsCoveredCount,
        BigDecimal hoursWorked,
        int validAttendancesCount
    ) {
        if (mode == null || mode == CompensationMode.MANUAL_ONLY) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal safeRate = rateAmount != null ? rateAmount : BigDecimal.ZERO;
        BigDecimal safeHours = hoursWorked != null ? hoursWorked : BigDecimal.ZERO;
        return switch (mode) {
            case MANUAL_ONLY -> BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            case FIXED_PERIOD -> safeRate.setScale(2, RoundingMode.HALF_UP);
            case HOURLY -> safeHours.multiply(safeRate).setScale(2, RoundingMode.HALF_UP);
            case FIXED_PER_SHIFT -> safeRate.multiply(BigDecimal.valueOf(Math.max(0, shiftsCoveredCount)))
                .setScale(2, RoundingMode.HALF_UP);
            case PER_ATTENDEE -> safeRate.multiply(BigDecimal.valueOf(Math.max(0, validAttendancesCount)))
                .setScale(2, RoundingMode.HALF_UP);
            case SUBSCRIPTION_SESSION_SHARE -> BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        };
    }
}
