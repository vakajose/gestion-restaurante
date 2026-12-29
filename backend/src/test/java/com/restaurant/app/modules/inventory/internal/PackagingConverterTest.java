package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.common.exception.ValidationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PackagingConverterTest {

    @Test
    @DisplayName("Convierte Caja x 24 usando costo total exacto y calcula costo unitario base")
    void shouldConvertBoxToBaseUnitsUsingTotalCost() {
        PackagingConverter.ConversionResult result = PackagingConverter.toBaseUnits(
            new BigDecimal("3"),
            null,
            new BigDecimal("180.00"),
            new BigDecimal("24")
        );

        assertThat(result.baseQuantity()).isEqualByComparingTo("72.0000");
        assertThat(result.totalCost()).isEqualByComparingTo("180.00");
        assertThat(result.baseUnitCost()).isEqualByComparingTo("2.5000");
    }

    @Test
    @DisplayName("Convierte Pack x 12 usando costo unitario por presentación y redondea HALF_UP")
    void shouldConvertPackToBaseUnitsUsingPackageUnitCost() {
        PackagingConverter.ConversionResult result = PackagingConverter.toBaseUnits(
            new BigDecimal("2.5"),
            new BigDecimal("15.00"),
            null,
            new BigDecimal("12")
        );

        assertThat(result.baseQuantity()).isEqualByComparingTo("30.0000");
        assertThat(result.totalCost()).isEqualByComparingTo("37.50");
        assertThat(result.baseUnitCost()).isEqualByComparingTo("1.2500");
    }

    @Test
    @DisplayName("Factor unitario = 1 preserva cantidades y costos con precisión estándar")
    void shouldHandleUnitFactorOne() {
        PackagingConverter.ConversionResult result = PackagingConverter.toBaseUnits(
            new BigDecimal("10"),
            new BigDecimal("4.3333"),
            null,
            BigDecimal.ONE
        );

        assertThat(result.baseQuantity()).isEqualByComparingTo("10.0000");
        assertThat(result.totalCost()).isEqualByComparingTo("43.33");
        assertThat(result.baseUnitCost()).isEqualByComparingTo("4.3333");
    }

    @Test
    @DisplayName("Rechaza factor <= 0, cantidad <= 0 o ausencia de ambos costos")
    void shouldRejectInvalidFactorQuantityOrCosts() {
        assertThatThrownBy(() -> PackagingConverter.toBaseUnits(
            BigDecimal.ONE, BigDecimal.TEN, null, BigDecimal.ZERO
        )).isInstanceOf(ValidationException.class);

        assertThatThrownBy(() -> PackagingConverter.toBaseUnits(
            BigDecimal.ONE, BigDecimal.TEN, null, new BigDecimal("-2")
        )).isInstanceOf(ValidationException.class);

        assertThatThrownBy(() -> PackagingConverter.toBaseUnits(
            BigDecimal.ZERO, BigDecimal.TEN, null, new BigDecimal("6")
        )).isInstanceOf(ValidationException.class);

        assertThatThrownBy(() -> PackagingConverter.toBaseUnits(
            BigDecimal.ONE, null, null, new BigDecimal("6")
        )).isInstanceOf(ValidationException.class);
    }
}
