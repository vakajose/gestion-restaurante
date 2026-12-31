package com.restaurant.app.modules.inventory.internal.orderstock;

import com.restaurant.app.modules.inventory.internal.orderstock.domain.ItemOutcome;
import com.restaurant.app.modules.inventory.internal.orderstock.domain.OrderRef;
import com.restaurant.app.modules.inventory.internal.orderstock.domain.OrderStockApplication;
import com.restaurant.app.modules.inventory.internal.orderstock.domain.StockOperation;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class OrderStockApplicationTest {

    private static final UUID ITEM = UUID.randomUUID();
    private static final Instant SOLD_AT = Instant.parse("2026-12-31T15:00:00Z");
    private static final OrderRef ORDER = new OrderRef(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), "T-1");

    @ParameterizedTest(name = "conteo {0} s respecto a la venta → {1}")
    @CsvSource({"-1, APPLIED", "0, APPLIED", "1, COVERED_BY_COUNT"})
    void onlyALaterCountCoversTheSale(long seconds, ItemOutcome expected) {
        OrderStockApplication application = applied(SOLD_AT, Map.of(ITEM, SOLD_AT.plusSeconds(seconds)));

        assertThat(application.lines()).singleElement()
            .satisfies(line -> assertThat(line.outcome()).isEqualTo(expected));
        assertThat(application.appliedQuantities().containsKey(ITEM)).isEqualTo(expected == ItemOutcome.APPLIED);
    }

    @Test
    @DisplayName("Es atrasada desde los dos minutos")
    void lateFromTwoMinutes() {
        assertThat(applied(SOLD_AT.plusSeconds(119), Map.of()).isLate()).isFalse();
        assertThat(applied(SOLD_AT.plusSeconds(120), Map.of()).isLate()).isTrue();
    }

    private static OrderStockApplication applied(Instant now, Map<UUID, Instant> counts) {
        return OrderStockApplication.apply(
            ORDER, StockOperation.DEDUCTION, SOLD_AT, now, Map.of(ITEM, BigDecimal.ONE), counts);
    }
}
