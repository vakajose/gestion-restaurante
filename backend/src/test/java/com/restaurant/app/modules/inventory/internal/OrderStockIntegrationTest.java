package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.common.domain.Branch;
import com.restaurant.app.core.common.domain.Tenant;
import com.restaurant.app.core.common.exception.ResourceConflictException;
import com.restaurant.app.core.common.repository.BranchRepository;
import com.restaurant.app.core.common.repository.TenantRepository;
import com.restaurant.app.modules.inventory.api.CountApplyRequest;
import com.restaurant.app.modules.inventory.api.CountPreviewLineRequest;
import com.restaurant.app.modules.inventory.api.CountPreviewRequest;
import com.restaurant.app.modules.inventory.api.InventoryItemType;
import com.restaurant.app.modules.inventory.api.StockAdjustmentRequest;
import com.restaurant.app.modules.pos.api.ModifierItemSummary;
import com.restaurant.app.modules.pos.api.OrderCancelledEvent;
import com.restaurant.app.modules.pos.api.OrderItemSummary;
import com.restaurant.app.modules.pos.api.OrderPaidEvent;
import com.restaurant.app.modules.inventory.internal.warehouse.application.SalesCounters;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** TASK-1138: una venta mueve el stock una sola vez y su anulación devuelve solo lo que salió. */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class OrderStockIntegrationTest {

    @Autowired
    private KardexService kardexService;
    @Autowired
    private InventoryCountService countService;
    @Autowired
    private SalesCounters salesCounters;

    @Autowired
    private BranchStockRepository branchStockRepository;
    @Autowired
    private InventoryItemRepository inventoryItemRepository;
    @Autowired
    private KardexMovementRepository kardexMovementRepository;
    @Autowired
    private TenantRepository tenantRepository;
    @Autowired
    private BranchRepository branchRepository;

    private UUID tenantId;
    private UUID branchId;
    private UUID beef;
    private UUID cheese;

    @BeforeEach
    void setUp() {
        tenantId = tenantRepository.save(new Tenant("Constancia", "const-" + UUID.randomUUID())).getId();
        branchId = branchRepository.save(new Branch(tenantId, "Central", "America/La_Paz")).getId();
        beef = itemWithStock("CARNE");
        cheese = itemWithStock("QUESO");
    }

    @Test
    @DisplayName("Procesar dos veces la misma venta descuenta una sola vez")
    void sameSaleTwice() {
        OrderPaidEvent sale = sale(Instant.now(), beef);

        kardexService.processOrderDeduction(sale);
        kardexService.processOrderDeduction(sale);

        assertThat(stockOf(beef)).isEqualByComparingTo("99");
    }

    @Test
    @DisplayName("Procesar dos veces la misma anulación devuelve una sola vez")
    void sameCancellationTwice() {
        OrderPaidEvent sale = sale(Instant.now(), beef);
        kardexService.processOrderDeduction(sale);
        OrderCancelledEvent cancellation = cancel(sale, "RESTOCK");

        kardexService.processOrderCancellation(cancellation);
        kardexService.processOrderCancellation(cancellation);

        assertThat(stockOf(beef)).isEqualByComparingTo("100");
    }

    @Test
    @DisplayName("Anular una venta que aún no descontó no suma stock, y el descuento atrasado ya no se aplica")
    void cancelBeforeDeduction() {
        OrderPaidEvent sale = sale(Instant.now(), beef);

        kardexService.processOrderCancellation(cancel(sale, "RESTOCK"));
        assertThat(stockOf(beef)).isEqualByComparingTo("100");

        kardexService.processOrderDeduction(sale);
        assertThat(stockOf(beef)).isEqualByComparingTo("100");
        assertThat(movementsOf(beef)).isEmpty();
    }

    @Test
    @DisplayName("Si el producto de una venta sin descontar se perdió, la merma no evita el descuento")
    void wasteBeforeDeduction() {
        OrderPaidEvent sale = sale(Instant.now(), beef);

        kardexService.processOrderCancellation(cancel(sale, "WASTE"));
        kardexService.processOrderDeduction(sale);

        assertThat(stockOf(beef)).isEqualByComparingTo("99");
        assertThat(movementsOf(beef)).extracting(KardexMovement::getMovementType)
            .containsExactlyInAnyOrder("WASTE_OUT", "SALE_CONSUMPTION");
    }

    @Test
    @DisplayName("Un producto contado después de la venta no se descuenta; los demás sí")
    void countedAfterTheSale() {
        OrderPaidEvent sale = sale(anHourAgo(), beef, cheese);
        count(beef, "90");

        kardexService.processOrderDeduction(sale);

        assertThat(stockOf(beef)).isEqualByComparingTo("90");
        assertThat(stockOf(cheese)).isEqualByComparingTo("99");

    }

    @Test
    @DisplayName("Anular después del conteo devuelve también el producto que el conteo cubrió")
    void cancelledAfterTheCount() {
        OrderPaidEvent sale = sale(anHourAgo(), beef, cheese);
        count(beef, "90");
        kardexService.processOrderDeduction(sale);

        kardexService.processOrderCancellation(cancel(sale, "RESTOCK"));

        assertThat(stockOf(beef)).isEqualByComparingTo("91");
        assertThat(stockOf(cheese)).isEqualByComparingTo("100");
    }

    @Test
    @DisplayName("Anular antes del conteo no devuelve el producto: el conteo ya lo incluía")
    void cancelledBeforeTheCount() {
        OrderPaidEvent sale = sale(anHourAgo(), beef);
        Instant cancelledAt = Instant.now().minusSeconds(60);
        count(beef, "90");
        kardexService.processOrderDeduction(sale);

        kardexService.processOrderCancellation(cancel(sale, "RESTOCK", cancelledAt));

        assertThat(stockOf(beef)).isEqualByComparingTo("90");
    }

    @Test
    @DisplayName("Un conteo sin diferencias también cubre la venta anterior")
    void countWithoutDifferences() {
        OrderPaidEvent sale = sale(anHourAgo(), beef);
        count(beef, "100");

        kardexService.processOrderDeduction(sale);

        assertThat(stockOf(beef)).isEqualByComparingTo("100");
    }

    @Test
    @DisplayName("Un ajuste manual posterior cubre la venta; uno anterior no")
    void manualAdjustment() {
        OrderPaidEvent before = sale(anHourAgo(), beef);
        kardexService.adjustStock(tenantId, branchId,
            new StockAdjustmentRequest(beef, new BigDecimal("80"), null, "Revisión"), null);

        kardexService.processOrderDeduction(before);
        assertThat(stockOf(beef)).isEqualByComparingTo("80");

        kardexService.processOrderDeduction(sale(Instant.now().plusSeconds(1), beef));
        assertThat(stockOf(beef)).isEqualByComparingTo("79");
    }

    @Test
    @DisplayName("Un conteo iniciado antes de registrar una venta atrasada pide recalcularse")
    void countInProgress() {
        OrderPaidEvent late = sale(anHourAgo(), beef);
        UUID draft = preview(beef, "99");
        kardexService.processOrderDeduction(late);

        assertThatThrownBy(() -> countService.apply(tenantId, branchId, null, apply(draft)))
            .isInstanceOf(ResourceConflictException.class)
            .hasMessageContaining("recalcule");
        assertThat(stockOf(beef)).isEqualByComparingTo("99");
    }

    @Test
    @DisplayName("Una venta hecha durante el conteo no obliga a recalcularlo")
    void saleDuringTheCount() {
        UUID draft = preview(beef, "95");
        kardexService.processOrderDeduction(sale(Instant.now().plusSeconds(1), beef));

        countService.apply(tenantId, branchId, null, apply(draft));

        assertThat(stockOf(beef)).isEqualByComparingTo("94");
    }

    @Test
    @DisplayName("Una devolución atrasada no se suma si el producto se contó después de anular")
    void lateReturnAfterCount() {
        OrderPaidEvent sale = sale(anHourAgo(), beef);
        kardexService.processOrderDeduction(sale);
        OrderCancelledEvent cancellation = cancel(sale, "RESTOCK", Instant.now().minusSeconds(60));
        count(beef, "100");

        kardexService.processOrderCancellation(cancellation);

        assertThat(stockOf(beef)).isEqualByComparingTo("100");
    }

    @Test
    @DisplayName("Una venta anterior a la constancia se devuelve según su salida en el Kardex")
    void saleFromBeforeEvidence() {
        OrderPaidEvent old = sale(anHourAgo(), beef);
        kardexMovementRepository.save(new KardexMovement(
            tenantId, branchId, salesCounters.salesPointOf(tenantId, branchId), beef, "SALE_CONSUMPTION", BigDecimal.ONE, BigDecimal.ONE, BigDecimal.ONE,
            new BigDecimal("99"), old.orderId(), old.paidAt(), null));

        kardexService.processOrderCancellation(cancel(old, "RESTOCK"));

        assertThat(stockOf(beef)).isEqualByComparingTo("101");
    }

    @Test
    @DisplayName("El movimiento de una venta atrasada indica cuándo se vendió")
    void lateMovementTellsTheSaleDate() {
        kardexService.processOrderDeduction(sale(Instant.parse("2026-12-30T18:05:00Z"), beef));

        assertThat(movementsOf(beef)).singleElement()
            .satisfies(m -> assertThat(m.getNotes()).contains("Vendido el 30/12/2026 14:05"));
    }

    private static Instant anHourAgo() {
        return Instant.now().minus(Duration.ofHours(1));
    }

    private OrderPaidEvent sale(Instant paidAt, UUID... itemIds) {
        List<OrderItemSummary> lines = Arrays.stream(itemIds)
            .map(id -> new OrderItemSummary(
                null, "Plato", 1, BigDecimal.TEN, BigDecimal.TEN, null, List.of(),
                List.of(new ModifierItemSummary(UUID.randomUUID(), "Extra", id, BigDecimal.ONE))
            ))
            .toList();
        return new OrderPaidEvent(
            UUID.randomUUID(), tenantId, branchId, UUID.randomUUID(), UUID.randomUUID(),
            "T-1", lines, BigDecimal.TEN, "CASH", paidAt
        );
    }

    private OrderCancelledEvent cancel(OrderPaidEvent sale, String disposition) {
        return cancel(sale, disposition, Instant.now().plusSeconds(1));
    }

    private OrderCancelledEvent cancel(OrderPaidEvent sale, String disposition, Instant cancelledAt) {
        return new OrderCancelledEvent(
            UUID.randomUUID(), tenantId, branchId, sale.orderId(), UUID.randomUUID(), sale.ticketNumber(),
            sale.totalAmount(), "CASH", false, null, sale.items(), cancelledAt, null, null,
            "RESTOCK_OR_DAMAGE", disposition
        );
    }

    private void count(UUID itemId, String counted) {
        countService.apply(tenantId, branchId, null, apply(preview(itemId, counted)));
    }

    private UUID preview(UUID itemId, String counted) {
        return countService.preview(tenantId, branchId, null, new CountPreviewRequest(
            branchId, null, null, null,
            List.of(new CountPreviewLineRequest(itemId, null, new BigDecimal(counted), null))
        )).id();
    }

    private CountApplyRequest apply(UUID sessionId) {
        return new CountApplyRequest(sessionId, branchId, null, null, List.of());
    }

    private UUID itemWithStock(String code) {
        BigDecimal initial = new BigDecimal("100");
        UUID id = inventoryItemRepository.save(new InventoryItem(
            tenantId, null, code, code, "UND", InventoryItemType.RAW, BigDecimal.ONE, initial, BigDecimal.ZERO, true
        )).getId();
        branchStockRepository.saveAndFlush(new BranchStock(tenantId, branchId, salesCounters.salesPointOf(tenantId, branchId), id, initial, BigDecimal.ONE));
        return id;
    }

    private BigDecimal stockOf(UUID itemId) {
        return branchStockRepository.findByTenantIdAndBranchIdAndWarehouseIdAndInventoryItemId(tenantId, branchId, salesCounters.salesPointOf(tenantId, branchId), itemId)
            .orElseThrow().getCurrentQuantity();
    }

    private List<KardexMovement> movementsOf(UUID itemId) {
        return kardexMovementRepository
            .findByTenantIdAndBranchIdAndInventoryItemIdOrderByMovementDateDesc(tenantId, branchId, itemId);
    }
}
