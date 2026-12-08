package com.restaurant.app.modules.coaches.internal;

import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.modules.coaches.api.CommissionType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CommissionCalculatorTest {

    @Test
    @DisplayName("Calcula porcentaje sobre venta bruta con redondeo bancario HALF_UP a 2 decimales")
    void calculatesPercentageCommission() {
        BigDecimal result = CommissionCalculator.calculate(
            CommissionType.PERCENTAGE,
            new BigDecimal("15.50"),
            new BigDecimal("250.00"),
            null
        );
        assertThat(result).isEqualByComparingTo("38.75");

        BigDecimal rounded = CommissionCalculator.calculate(
            CommissionType.PERCENTAGE,
            new BigDecimal("33.33"),
            new BigDecimal("100.01"),
            null
        );
        assertThat(rounded).isEqualByComparingTo("33.33");
    }

    @Test
    @DisplayName("Calcula monto fijo por sesión o servicio independientemente del monto bruto")
    void calculatesFixedPerSessionCommission() {
        BigDecimal result = CommissionCalculator.calculate(
            CommissionType.FIXED_PER_SESSION,
            new BigDecimal("35.00"),
            new BigDecimal("180.00"),
            null
        );
        assertThat(result).isEqualByComparingTo("35.00");
    }

    @Test
    @DisplayName("Retorna 0.00 en modo NONE o respeta override manual positivo cuando aplica")
    void calculatesNoneAndExplicitOverride() {
        assertThat(
            CommissionCalculator.calculate(CommissionType.NONE, BigDecimal.ZERO, new BigDecimal("500.00"), null)
        ).isEqualByComparingTo("0.00");

        assertThat(
            CommissionCalculator.calculate(CommissionType.PERCENTAGE, new BigDecimal("10.00"), new BigDecimal("200.00"), new BigDecimal("45.00"))
        ).isEqualByComparingTo("45.00");
    }

    @Test
    @DisplayName("Rechaza porcentajes mayores a 100 o montos negativos")
    void rejectsInvalidBounds() {
        assertThatThrownBy(() ->
            CommissionCalculator.calculate(CommissionType.PERCENTAGE, new BigDecimal("110.00"), new BigDecimal("100.00"), null)
        ).isInstanceOf(ValidationException.class);

        assertThatThrownBy(() ->
            CommissionCalculator.calculate(CommissionType.FIXED_PER_SESSION, new BigDecimal("10.00"), new BigDecimal("-5.00"), null)
        ).isInstanceOf(ValidationException.class);

        assertThatThrownBy(() ->
            CommissionCalculator.calculate(CommissionType.PERCENTAGE, new BigDecimal("10.00"), new BigDecimal("100.00"), new BigDecimal("-1.00"))
        ).isInstanceOf(ValidationException.class);
    }
}
