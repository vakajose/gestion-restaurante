package com.restaurant.app.modules.inventory.internal.orderstock.infrastructure;

import com.restaurant.app.modules.inventory.internal.orderstock.domain.ItemOutcome;
import com.restaurant.app.modules.inventory.internal.orderstock.domain.StockLine;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Embeddable
record StockLineRow(
    @Column(name = "inventory_item_id", nullable = false) UUID itemId,
    @Column(name = "quantity", nullable = false, precision = 12, scale = 4) BigDecimal quantity,
    @Enumerated(EnumType.STRING) @Column(name = "outcome", nullable = false, length = 30) ItemOutcome outcome,
    @Column(name = "counted_at") Instant countedAt
) {
    static StockLineRow of(StockLine line) {
        return new StockLineRow(line.itemId(), line.quantity(), line.outcome(), line.countedAt());
    }

    StockLine toDomain() {
        return new StockLine(itemId, quantity, outcome, countedAt);
    }
}
