package com.restaurant.app.modules.finance.internal.domain;

import com.restaurant.app.core.common.exception.ValidationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** De dónde sale el dinero de una devolución (especificación §3.3). */
class RefundSourceTest {

    @Test
    @DisplayName("El efectivo sale siempre de la caja")
    void cashLeavesTheDrawer() {
        assertThat(RefundSource.of(RefundMethod.parse("cash"), null)).isEqualTo(RefundSource.DRAWER);
        assertThat(RefundSource.of(RefundMethod.CASH, "EXTERNAL")).isEqualTo(RefundSource.DRAWER);
    }

    @Test
    @DisplayName("En digital se respeta lo que eligió quien autoriza")
    void digitalFollowsTheAuthorizer() {
        assertThat(RefundSource.of(RefundMethod.DIGITAL, "business_account")).isEqualTo(RefundSource.BUSINESS_ACCOUNT);
        assertThat(RefundSource.of(RefundMethod.DIGITAL, "EXTERNAL")).isEqualTo(RefundSource.EXTERNAL);
    }

    @Test
    @DisplayName("En digital no hay origen por defecto ni se admite uno que no se elige")
    void digitalHasNoDefaultSource() {
        for (String chosen : new String[] {null, "", "DRAWER", "NOT_RECORDED", "BANCO"}) {
            assertThatThrownBy(() -> RefundSource.of(RefundMethod.DIGITAL, chosen))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("de dónde sale el dinero");
        }
    }

    @Test
    @DisplayName("El medio de devolución es efectivo o digital")
    void refundMethodIsCashOrDigital() {
        assertThat(RefundMethod.parse(null)).isEqualTo(RefundMethod.CASH);
        assertThatThrownBy(() -> RefundMethod.parse("CHEQUE")).isInstanceOf(ValidationException.class);
    }
}
