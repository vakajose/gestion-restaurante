package com.restaurant.app.modules.inventory.internal.stockout.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class StockOutPolicyTest {

    @Test
    @DisplayName("El ajuste del producto gana a la política de la sucursal o la empresa")
    void productSettingWins() {
        assertThat(StockOutPolicy.NOT_CONTROLLED.forProduct(false)).isEqualTo(StockOutPolicy.BLOCK);
        assertThat(StockOutPolicy.BLOCK.forProduct(true)).isEqualTo(StockOutPolicy.WARN_ALLOW);
        assertThat(StockOutPolicy.WARN_ALLOW.forProduct(false)).isEqualTo(StockOutPolicy.BLOCK);
    }

    @Test
    @DisplayName("Un producto sin ajuste propio hereda la política general")
    void productWithoutSettingInherits() {
        for (StockOutPolicy general : StockOutPolicy.values()) {
            assertThat(general.forProduct(null)).isEqualTo(general);
        }
    }

    @Test
    @DisplayName("Solo Bloquear impide vender sin stock y solo No controlar deja de descontar")
    void eachPolicyDecidesSellingAndDeducting() {
        assertThat(StockOutPolicy.BLOCK.allowsNegative()).isFalse();
        assertThat(StockOutPolicy.WARN_ALLOW.allowsNegative()).isTrue();
        assertThat(StockOutPolicy.BLOCK.controlsStock()).isTrue();
        assertThat(StockOutPolicy.WARN_ALLOW.controlsStock()).isTrue();
        assertThat(StockOutPolicy.NOT_CONTROLLED.controlsStock()).isFalse();
    }

    @Test
    @DisplayName("Sin valor o con uno desconocido se avisa y se permite, como hasta ahora")
    void unknownValueWarnsAndAllows() {
        assertThat(StockOutPolicy.parse(null)).isEqualTo(StockOutPolicy.WARN_ALLOW);
        assertThat(StockOutPolicy.parse(" ")).isEqualTo(StockOutPolicy.WARN_ALLOW);
        assertThat(StockOutPolicy.parse("otra")).isEqualTo(StockOutPolicy.WARN_ALLOW);
        assertThat(StockOutPolicy.parse("block")).isEqualTo(StockOutPolicy.BLOCK);
    }
}
