package com.restaurant.app.modules.compensation.internal;

import com.restaurant.app.modules.compensation.api.CompensationMode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class CompensationCalculatorTest {

    @Test
    @DisplayName("Calcula monto sugerido exacto según modalidad de compensación")
    void shouldCalculateSuggestedAmountByMode() {
        BigDecimal hours = new BigDecimal("12.50");

        assertThat(CompensationCalculator.calculate(CompensationMode.MANUAL_ONLY, new BigDecimal("100"), 3, hours, 15))
            .isEqualByComparingTo("0.00");
        assertThat(CompensationCalculator.calculate(CompensationMode.FIXED_PERIOD, new BigDecimal("2500.00"), 3, hours, 15))
            .isEqualByComparingTo("2500.00");
        assertThat(CompensationCalculator.calculate(CompensationMode.HOURLY, new BigDecimal("40.00"), 3, hours, 15))
            .isEqualByComparingTo("500.00");
        assertThat(CompensationCalculator.calculate(CompensationMode.FIXED_PER_SHIFT, new BigDecimal("80.00"), 3, hours, 15))
            .isEqualByComparingTo("240.00");
        assertThat(CompensationCalculator.calculate(CompensationMode.PER_ATTENDEE, new BigDecimal("15.00"), 3, hours, 15))
            .isEqualByComparingTo("225.00");
    }
}
