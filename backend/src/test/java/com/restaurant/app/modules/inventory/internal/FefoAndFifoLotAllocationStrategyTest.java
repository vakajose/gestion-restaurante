package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.common.exception.InsufficientStockException;
import com.restaurant.app.modules.inventory.api.InventoryItemType;
import com.restaurant.app.modules.inventory.api.InventoryLotStatus;
import com.restaurant.app.modules.inventory.api.RotationPolicy;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FefoAndFifoLotAllocationStrategyTest {

    private final FefoLotAllocationStrategy fefo = new FefoLotAllocationStrategy();
    private final FifoLotAllocationStrategy fifo = new FifoLotAllocationStrategy();
    private final NoLotAllocationStrategy none = new NoLotAllocationStrategy();

    @Test
    @DisplayName("FEFO ordena por expirationDate ASC NULLS LAST, bloquea vencidos (< branchToday) y permite los que vencen hoy (== branchToday)")
    void fefoOrdersByExpirationBlocksStrictlyExpiredAndAllowsToday() {
        UUID tenantId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        InventoryItem item = lotItem(tenantId, branchId, true, true, RotationPolicy.FEFO);
        LocalDate branchToday = LocalDate.of(2026, 12, 29);

        InventoryLot expiredYesterday = lot(tenantId, branchId, item.getId(), "LOT-EXP",
            LocalDate.of(2026, 12, 1), branchToday.minusDays(1), "10.00", "5.0000", Instant.parse("2026-12-01T10:00:00Z"));
        InventoryLot expiresToday = lot(tenantId, branchId, item.getId(), "LOT-TODAY",
            LocalDate.of(2026, 12, 5), branchToday, "12.00", "4.0000", Instant.parse("2026-12-05T10:00:00Z"));
        InventoryLot expiresLater = lot(tenantId, branchId, item.getId(), "LOT-LATER",
            LocalDate.of(2026, 12, 10), branchToday.plusDays(15), "14.00", "6.0000", Instant.parse("2026-12-10T10:00:00Z"));
        InventoryLot noExpiry = lot(tenantId, branchId, item.getId(), "LOT-NOEXP",
            LocalDate.of(2026, 11, 20), null, "9.00", "3.0000", Instant.parse("2026-11-20T10:00:00Z"));

        LotAllocationStrategy.LotAllocationResult res = fefo.allocate(new LotAllocationStrategy.LotAllocationContext(
            item,
            List.of(noExpiry, expiresLater, expiredYesterday, expiresToday),
            new BigDecimal("11.0000"),
            branchToday,
            ExpiredLotPolicy.BLOCK_AUTO_DISPATCH,
            false,
            false
        ));

        assertThat(res.warnings()).isEmpty();
        assertThat(res.slices()).hasSize(3);
        assertThat(res.slices().get(0).lotCode()).isEqualTo("LOT-TODAY");
        assertThat(res.slices().get(0).quantity()).isEqualByComparingTo("4.0000");
        assertThat(res.slices().get(1).lotCode()).isEqualTo("LOT-LATER");
        assertThat(res.slices().get(1).quantity()).isEqualByComparingTo("6.0000");
        assertThat(res.slices().get(2).lotCode()).isEqualTo("LOT-NOEXP");
        assertThat(res.slices().get(2).quantity()).isEqualByComparingTo("1.0000");
    }

    @Test
    @DisplayName("FEFO con BLOCK_AUTO_DISPATCH lanza InsufficientStockException cuando solo hay stock vencido y allowNegative=false")
    void fefoBlocksExpiredWhenStrictAndThrowsInsufficientStock() {
        UUID tenantId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        InventoryItem item = lotItem(tenantId, branchId, true, true, RotationPolicy.FEFO);
        LocalDate branchToday = LocalDate.of(2026, 12, 29);

        InventoryLot expired = lot(tenantId, branchId, item.getId(), "LOT-OLD",
            LocalDate.of(2026, 12, 1), branchToday.minusDays(2), "10.00", "8.0000", Instant.parse("2026-12-01T10:00:00Z"));

        assertThatThrownBy(() -> fefo.allocate(new LotAllocationStrategy.LotAllocationContext(
            item,
            List.of(expired),
            new BigDecimal("3.0000"),
            branchToday,
            ExpiredLotPolicy.BLOCK_AUTO_DISPATCH,
            false,
            false
        )))
            .isInstanceOf(InsufficientStockException.class)
            .hasMessageContaining("vencid");
    }

    @Test
    @DisplayName("FEFO con WARN_ONLY incluye lote vencido y emite advertencia")
    void fefoWarnOnlyIncludesExpiredLotWithWarning() {
        UUID tenantId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        InventoryItem item = lotItem(tenantId, branchId, true, true, RotationPolicy.FEFO);
        LocalDate branchToday = LocalDate.of(2026, 12, 29);

        InventoryLot expired = lot(tenantId, branchId, item.getId(), "LOT-OLD",
            LocalDate.of(2026, 12, 1), branchToday.minusDays(2), "10.00", "5.0000", Instant.parse("2026-12-01T10:00:00Z"));

        LotAllocationStrategy.LotAllocationResult res = fefo.allocate(new LotAllocationStrategy.LotAllocationContext(
            item,
            List.of(expired),
            new BigDecimal("3.0000"),
            branchToday,
            ExpiredLotPolicy.WARN_ONLY,
            false,
            false
        ));

        assertThat(res.slices()).hasSize(1);
        assertThat(res.slices().get(0).lotCode()).isEqualTo("LOT-OLD");
        assertThat(res.slices().get(0).expiredSlice()).isTrue();
        assertThat(res.warnings()).isNotEmpty();
    }

    @Test
    @DisplayName("FEFO con allowNegative=true descarga lotes elegibles sin bajar de 0 y emite slice de déficit con lotId=null")
    void fefoDeficitCreatesNullLotDeficitSliceWithoutNegativeLotQty() {
        UUID tenantId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        InventoryItem item = lotItem(tenantId, branchId, true, true, RotationPolicy.FEFO);
        LocalDate branchToday = LocalDate.of(2026, 12, 29);

        InventoryLot fresh = lot(tenantId, branchId, item.getId(), "LOT-FRESH",
            LocalDate.of(2026, 12, 10), branchToday.plusDays(10), "15.00", "4.0000", Instant.parse("2026-12-10T10:00:00Z"));

        LotAllocationStrategy.LotAllocationResult res = fefo.allocate(new LotAllocationStrategy.LotAllocationContext(
            item,
            List.of(fresh),
            new BigDecimal("7.0000"),
            branchToday,
            ExpiredLotPolicy.BLOCK_AUTO_DISPATCH,
            true,
            false
        ));

        assertThat(res.slices()).hasSize(2);
        assertThat(res.slices().get(0).lotCode()).isEqualTo("LOT-FRESH");
        assertThat(res.slices().get(0).quantity()).isEqualByComparingTo("4.0000");
        assertThat(res.slices().get(0).deficitSlice()).isFalse();
        assertThat(res.slices().get(1).lotId()).isNull();
        assertThat(res.slices().get(1).quantity()).isEqualByComparingTo("3.0000");
        assertThat(res.slices().get(1).deficitSlice()).isTrue();
    }

    @Test
    @DisplayName("FIFO ordena por receivedDate ASC y createdAt ASC, respetando expired_lot_policy si trackExpiration=true")
    void fifoOrdersByReceivedDateThenCreatedAtAndHonorsExpiryPolicy() {
        UUID tenantId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        InventoryItem item = lotItem(tenantId, branchId, true, true, RotationPolicy.FIFO);
        LocalDate branchToday = LocalDate.of(2026, 12, 29);

        InventoryLot expiredOld = lot(tenantId, branchId, item.getId(), "LOT-EXP",
            LocalDate.of(2026, 11, 1), branchToday.minusDays(1), "8.00", "10.0000", Instant.parse("2026-11-01T08:00:00Z"));
        InventoryLot secondSameDay = lot(tenantId, branchId, item.getId(), "LOT-B",
            LocalDate.of(2026, 12, 10), branchToday.plusDays(3), "12.00", "4.0000", Instant.parse("2026-12-10T12:00:00Z"));
        InventoryLot firstSameDay = lot(tenantId, branchId, item.getId(), "LOT-A",
            LocalDate.of(2026, 12, 10), branchToday.plusDays(30), "11.00", "5.0000", Instant.parse("2026-12-10T09:00:00Z"));

        LotAllocationStrategy.LotAllocationResult res = fifo.allocate(new LotAllocationStrategy.LotAllocationContext(
            item,
            List.of(secondSameDay, firstSameDay, expiredOld),
            new BigDecimal("7.0000"),
            branchToday,
            ExpiredLotPolicy.BLOCK_AUTO_DISPATCH,
            false,
            false
        ));

        assertThat(res.slices()).hasSize(2);
        assertThat(res.slices().get(0).lotCode()).isEqualTo("LOT-A");
        assertThat(res.slices().get(0).quantity()).isEqualByComparingTo("5.0000");
        assertThat(res.slices().get(1).lotCode()).isEqualTo("LOT-B");
        assertThat(res.slices().get(1).quantity()).isEqualByComparingTo("2.0000");
    }

    @Test
    @DisplayName("NONE soporta RotationPolicy.NONE y genera un único slice sin lotId")
    void noLotAllocationEmitsSingleSlice() {
        UUID tenantId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        InventoryItem item = lotItem(tenantId, branchId, false, false, RotationPolicy.NONE);

        assertThat(none.supports(RotationPolicy.NONE)).isTrue();
        LotAllocationStrategy.LotAllocationResult res = none.allocate(new LotAllocationStrategy.LotAllocationContext(
            item,
            List.of(),
            new BigDecimal("5.0000"),
            LocalDate.of(2026, 12, 29),
            ExpiredLotPolicy.BLOCK_AUTO_DISPATCH,
            true,
            false
        ));

        assertThat(res.slices()).hasSize(1);
        assertThat(res.slices().get(0).lotId()).isNull();
        assertThat(res.slices().get(0).quantity()).isEqualByComparingTo("5.0000");
    }

    private InventoryItem lotItem(UUID tenantId, UUID branchId, boolean trackLots, boolean trackExp, RotationPolicy policy) {
        InventoryItem item = new InventoryItem(
            tenantId, branchId, "SKU-1", "Producto Lotes", "UND",
            InventoryItemType.FINISHED_GOOD, BigDecimal.TEN, BigDecimal.ZERO, BigDecimal.ONE, true
        );
        item.setId(UUID.randomUUID());
        item.setTrackLots(trackLots);
        item.setTrackExpiration(trackExp);
        item.setRotationPolicy(policy);
        return item;
    }

    private InventoryLot lot(
        UUID tenantId,
        UUID branchId,
        UUID itemId,
        String code,
        LocalDate received,
        LocalDate expiration,
        String cost,
        String qty,
        Instant createdAt
    ) {
        InventoryLot lot = new InventoryLot(
            tenantId, branchId, UUID.randomUUID(), itemId, code, received, expiration,
            new BigDecimal(cost), new BigDecimal(qty), new BigDecimal(qty), InventoryLotStatus.ACTIVE, null
        );
        lot.setId(UUID.randomUUID());
        lot.setCreatedAt(createdAt);
        return lot;
    }
}
