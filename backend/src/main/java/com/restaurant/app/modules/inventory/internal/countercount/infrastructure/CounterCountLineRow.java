package com.restaurant.app.modules.inventory.internal.countercount.infrastructure;

import com.restaurant.app.modules.inventory.internal.countercount.domain.CounterLine;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.math.BigDecimal;
import java.util.UUID;

@Embeddable
record CounterCountLineRow(
    @Column(name = "inventory_item_id", nullable = false) UUID itemId,
    @Column(name = "system_at_open", nullable = false, precision = 14, scale = 4) BigDecimal systemAtOpen,
    @Column(name = "pending_at_open", nullable = false, precision = 14, scale = 4) BigDecimal pendingAtOpen,
    @Column(name = "opening_counted", precision = 14, scale = 4) BigDecimal openingCounted,
    @Column(name = "closing_counted", precision = 14, scale = 4) BigDecimal closingCounted,
    @Column(name = "zero_reason", length = 255) String zeroReason,
    @Column(name = "expected_quantity", precision = 14, scale = 4) BigDecimal expected,
    @Column(name = "system_at_close", precision = 14, scale = 4) BigDecimal systemAtClose,
    @Column(name = "adjusted_quantity", nullable = false, precision = 14, scale = 4) BigDecimal adjusted,
    @Column(name = "covered", nullable = false) boolean covered
) {
    static CounterCountLineRow of(CounterLine line) {
        return new CounterCountLineRow(
            line.itemId(), line.systemAtOpen(), line.pendingAtOpen(), line.openingCounted(), line.closingCounted(),
            line.zeroReason(), line.expected(), line.systemAtClose(), line.adjusted(), line.covered());
    }

    CounterLine toDomain() {
        return new CounterLine(
            itemId, systemAtOpen, pendingAtOpen, openingCounted, closingCounted, zeroReason, expected, systemAtClose,
            adjusted, covered);
    }
}
