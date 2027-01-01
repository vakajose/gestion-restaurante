package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.common.domain.Branch;
import com.restaurant.app.core.common.domain.Tenant;
import com.restaurant.app.core.common.exception.ResourceConflictException;
import com.restaurant.app.core.common.repository.BranchRepository;
import com.restaurant.app.core.common.repository.TenantRepository;
import com.restaurant.app.core.recovery.api.FailedProcessDto;
import com.restaurant.app.core.recovery.api.FailedProcessFilter;
import com.restaurant.app.core.recovery.api.FailedProcessQueryApi;
import com.restaurant.app.core.recovery.api.FailedProcessStatus;
import com.restaurant.app.core.recovery.internal.application.RecoveryService;
import com.restaurant.app.modules.configuration.api.ConfigurationPublicApi;
import com.restaurant.app.modules.configuration.api.ParameterScope;
import com.restaurant.app.modules.configuration.api.SystemParameter;
import com.restaurant.app.modules.inventory.api.InventoryItemType;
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
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

/** TASK-1138: una venta que no pudo descontar se reintenta sola, por el mismo camino que en producción. */
@SpringBootTest
@ActiveProfiles("test")
class FailedSaleRecoveryTest {

    @Autowired
    private RecoveryService recoveryService;
    @Autowired
    private FailedProcessQueryApi failedProcesses;
    @Autowired
    private ApplicationEventPublisher events;
    @Autowired
    private TransactionTemplate transaction;
    @Autowired
    private ConfigurationPublicApi configuration;
    @Autowired
    private SalesCounters salesCounters;

    @Autowired
    private BranchStockRepository branchStockRepository;
    @Autowired
    private InventoryItemRepository inventoryItemRepository;
    @Autowired
    private TenantRepository tenantRepository;
    @Autowired
    private BranchRepository branchRepository;
    @Autowired
    private JdbcTemplate jdbc;

    private UUID tenantId;
    private UUID branchId;
    private UUID beef;

    @BeforeEach
    void setUp() {
        tenantId = tenantRepository.save(new Tenant("Recuperación " + UUID.randomUUID(), "rec-" + UUID.randomUUID())).getId();
        branchId = branchRepository.save(new Branch(tenantId, "Central", "America/La_Paz")).getId();
        configuration.setOverride(SystemParameter.INVENTORY_DEDUCTION_MODE, ParameterScope.TENANT, tenantId, null,
            "AUTOMATIC_STRICT", null, "prueba");
        beef = inventoryItemRepository.save(new InventoryItem(
            tenantId, null, "CARNE", "Carne", "UND", InventoryItemType.RAW, BigDecimal.ONE, BigDecimal.ZERO, BigDecimal.ZERO, true
        )).getId();
        branchStockRepository.save(new BranchStock(tenantId, branchId, salesCounters.salesPointOf(tenantId, branchId), beef, BigDecimal.ZERO, BigDecimal.ONE));
    }

    @Test
    @DisplayName("Sin stock queda registrada; al reponer, el reintento descuenta y la resuelve")
    void failsAndRecovers() {
        OrderPaidEvent sale = publish(sale());
        FailedProcessDto failed = awaitFailure();
        assertThat(failed.process()).isEqualTo(InventoryRecovery.SALE_DEDUCTION);
        assertThat(failed.referenceId()).isEqualTo(sale.orderId());
        assertThat(failed.label()).isEqualTo("T-REC");
        assertThat(failed.detail()).isEqualTo("2 × Hamburguesa");
        assertThat(failed.lastError()).contains("Stock insuficiente").contains("Carne");

        stock("10");
        recoveryService.retryDue(failed.failedAt().plusSeconds(60));
        assertThat(stock()).as("aún no vencen los dos minutos").isEqualByComparingTo("10");

        recoveryService.retryDue(failed.failedAt().plusSeconds(180));
        awaitResolved();
        assertThat(stock()).isEqualByComparingTo("8");
        awaitNoPendingEvent();
    }

    @Test
    @DisplayName("Tras cinco reintentos requiere atención, y la plataforma puede reintentarla")
    void needsAttentionAndManualRetry() {
        publish(sale());
        FailedProcessDto failed = awaitFailure();
        for (int retry = 1; retry <= 5; retry++) {
            recoveryService.retryDue(Instant.now().plus(Duration.ofDays(1)));
            int expected = retry;
            await().atMost(Duration.ofSeconds(5)).until(() ->
                only().retries() == expected && (only().status() == FailedProcessStatus.NEEDS_ATTENTION
                    || only().nextAttemptAt().isBefore(Instant.now().plus(Duration.ofHours(13))))
                    && publicationFailed());
        }
        assertThat(only().status()).isEqualTo(FailedProcessStatus.NEEDS_ATTENTION);

        stock("10");
        recoveryService.retryDue(Instant.now().plus(Duration.ofDays(2)));
        assertThat(stock()).as("ya no se reintenta sola").isEqualByComparingTo("10");

        failedProcesses.retry(failed.id());
        awaitResolved();
        assertThat(stock()).isEqualByComparingTo("8");
    }

    @Test
    @DisplayName("Un descuento interrumpido por un apagado se retoma a los diez minutos")
    void interrupted() {
        publish(sale());
        awaitFailure();
        jdbc.update("DELETE FROM failed_processes WHERE tenant_id = ?", tenantId);
        jdbc.update("UPDATE event_publication SET status = 'PROCESSING', publication_date = ? WHERE " + PENDING,
            Timestamp.from(Instant.now().minus(Duration.ofMinutes(5))), InventoryRecovery.SALE_DEDUCTION, like());
        stock("10");

        recoveryService.retryDue(Instant.now());
        assertThat(list()).isEmpty();

        Instant later = Instant.now().plus(Duration.ofMinutes(6));
        recoveryService.retryDue(later);
        assertThat(only().lastError()).contains("se interrumpió");
        recoveryService.retryDue(later.plus(Duration.ofMinutes(3)));
        awaitResolved();
        assertThat(stock()).isEqualByComparingTo("8");
    }

    @Test
    @DisplayName("Un apagado justo después de reenviar no impide el siguiente reintento")
    void interruptedAfterResubmit() {
        publish(sale());
        awaitFailure();
        jdbc.update("UPDATE event_publication SET status = 'RESUBMITTED' WHERE " + PENDING,
            InventoryRecovery.SALE_DEDUCTION, like());
        stock("10");

        recoveryService.retryDue(Instant.now().plus(Duration.ofMinutes(3)));

        awaitResolved();
        assertThat(stock()).isEqualByComparingTo("8");
    }

    @Test
    @DisplayName("Las fallas anteriores a la mejora no se recuperan")
    void oldFailuresStayOut() {
        publish(sale());
        awaitFailure();
        jdbc.update("DELETE FROM failed_processes WHERE tenant_id = ?", tenantId);
        jdbc.update("UPDATE event_publication SET listener_id = 'InventoryEventListener.on(OrderPaidEvent)' WHERE " + PENDING,
            InventoryRecovery.SALE_DEDUCTION, like());
        stock("10");

        recoveryService.retryDue(Instant.now().plus(Duration.ofDays(1)));

        assertThat(list()).isEmpty();
        assertThat(stock()).isEqualByComparingTo("10");
    }

    @Test
    @DisplayName("Anular la venta cierra su descuento pendiente sin mover stock")
    void cancellationClosesThePendingDeduction() {
        OrderPaidEvent sale = publish(sale());
        awaitFailure();
        stock("10");

        publish(cancel(sale));
        awaitResolved();
        recoveryService.retryDue(Instant.now().truncatedTo(ChronoUnit.SECONDS).plusNanos(999_999_999));

        awaitNoPendingEvent();
        awaitResolved();
        assertThat(stock()).isEqualByComparingTo("10");
    }

    @Test
    @DisplayName("Varios reintentos a la vez descuentan una sola vez")
    void simultaneousRetries() throws Exception {
        publish(sale());
        awaitFailure();
        stock("10");
        Instant later = Instant.now().plus(Duration.ofMinutes(3));

        CountDownLatch start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(6)) {
            List<Future<?>> running = IntStream.range(0, 6).<Future<?>>mapToObj(i -> pool.submit(() -> {
                start.await();
                recoveryService.retryDue(later);
                return null;
            })).toList();
            start.countDown();
            for (Future<?> one : running) {
                one.get();
            }
        }

        awaitResolved();
        awaitNoPendingEvent();
        assertThat(stock()).isEqualByComparingTo("8");
        assertThat(jdbc.queryForObject(
            "SELECT retries FROM failed_processes WHERE tenant_id = ?", Integer.class, tenantId)).isEqualTo(1);
    }

    @Test
    @DisplayName("Lo ya resuelto no se puede reintentar a mano")
    void resolvedCannotBeRetried() {
        publish(sale());
        FailedProcessDto failed = awaitFailure();
        jdbc.update("DELETE FROM event_publication WHERE " + PENDING, InventoryRecovery.SALE_DEDUCTION, like());

        assertThatThrownBy(() -> failedProcesses.retry(failed.id())).isInstanceOf(ResourceConflictException.class);
    }

    private static final String PENDING = "completion_date IS NULL AND listener_id = ? AND serialized_event LIKE ?";

    private String like() {
        return "%" + tenantId + "%";
    }

    private OrderPaidEvent sale() {
        OrderItemSummary line = new OrderItemSummary(
            null, "Hamburguesa", 2, BigDecimal.TEN, BigDecimal.TEN, null, List.of(),
            List.of(new ModifierItemSummary(UUID.randomUUID(), "Extra", beef, BigDecimal.ONE)));
        return new OrderPaidEvent(
            UUID.randomUUID(), tenantId, branchId, UUID.randomUUID(), UUID.randomUUID(),
            "T-REC", List.of(line), BigDecimal.TEN, "CASH", Instant.now());
    }

    private OrderCancelledEvent cancel(OrderPaidEvent sale) {
        return new OrderCancelledEvent(
            UUID.randomUUID(), tenantId, branchId, sale.orderId(), UUID.randomUUID(), sale.ticketNumber(),
            sale.totalAmount(), "CASH", false, null, sale.items(), Instant.now(), null, null,
            "RESTOCK_OR_DAMAGE", "RESTOCK");
    }

    private <E> E publish(E event) {
        transaction.executeWithoutResult(status -> events.publishEvent(event));
        return event;
    }

    private List<FailedProcessDto> list() {
        return failedProcesses.list(
            new FailedProcessFilter(tenantId, null, Set.of(InventoryRecovery.SALE_DEDUCTION), null), 0, 20).getContent();
    }

    private FailedProcessDto only() {
        assertThat(list()).hasSize(1);
        return list().getFirst();
    }

    private FailedProcessDto awaitFailure() {
        await().atMost(Duration.ofSeconds(10)).until(() -> list().size() == 1 && publicationFailed());
        return only();
    }

    private void awaitResolved() {
        await().atMost(Duration.ofSeconds(10)).until(() -> list().isEmpty());
    }

    private boolean publicationFailed() {
        return pendingEvents(" AND status = 'FAILED'") == 1;
    }

    private void awaitNoPendingEvent() {
        await().atMost(Duration.ofSeconds(10)).until(() -> pendingEvents("") == 0);
    }

    private int pendingEvents(String extra) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM event_publication WHERE " + PENDING + extra,
            Integer.class, InventoryRecovery.SALE_DEDUCTION, like());
    }

    private void stock(String quantity) {
        jdbc.update("UPDATE branch_stock SET current_quantity = ? WHERE tenant_id = ?", new BigDecimal(quantity), tenantId);
    }

    private BigDecimal stock() {
        return branchStockRepository.findByTenantIdAndBranchIdAndWarehouseIdAndInventoryItemId(tenantId, branchId, salesCounters.salesPointOf(tenantId, branchId), beef)
            .orElseThrow().getCurrentQuantity();
    }
}
