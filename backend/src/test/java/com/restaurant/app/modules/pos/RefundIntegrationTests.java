package com.restaurant.app.modules.pos;

import com.restaurant.app.core.common.domain.Branch;
import com.restaurant.app.core.common.domain.Tenant;
import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.ShiftRequiredException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.core.common.repository.BranchRepository;
import com.restaurant.app.core.common.repository.TenantRepository;
import com.restaurant.app.core.security.AppUser;
import com.restaurant.app.core.security.AppUserRepository;
import com.restaurant.app.core.security.TenantContext;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.catalog.api.CatalogPublicApi;
import com.restaurant.app.modules.configuration.api.ConfigurationPublicApi;
import com.restaurant.app.modules.configuration.api.ParameterScope;
import com.restaurant.app.modules.configuration.api.SystemParameter;
import com.restaurant.app.modules.finance.api.CashShiftDto;
import com.restaurant.app.modules.finance.api.CloseShiftRequest;
import com.restaurant.app.modules.finance.api.CreateShiftAuthorizationRequest;
import com.restaurant.app.modules.finance.api.FinancePublicApi;
import com.restaurant.app.modules.finance.api.OpenShiftRequest;
import com.restaurant.app.modules.finance.api.RefundDto;
import com.restaurant.app.modules.finance.api.ShiftAuditDetailDto;
import com.restaurant.app.modules.finance.internal.application.ShiftLifecycleService;
import com.restaurant.app.modules.finance.internal.application.ShiftQueryService;
import com.restaurant.app.modules.pos.api.CancelOrderRequest;
import com.restaurant.app.modules.pos.api.CreateOrderItemRequest;
import com.restaurant.app.modules.pos.api.CreateOrderRequest;
import com.restaurant.app.modules.pos.api.OrderDto;
import com.restaurant.app.modules.pos.api.PosPublicApi;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Devoluciones (TASK-1128, especificación §3.2 P5 y §3.3). */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class RefundIntegrationTests {

    private static final String SUPERVISOR_PIN = "4321";
    private static final String VOID_ONLY_PIN = "7788";

    @Autowired private PosPublicApi posPublicApi;
    @Autowired private FinancePublicApi financePublicApi;
    @Autowired private CatalogPublicApi catalogPublicApi;
    @Autowired private ConfigurationPublicApi configurationPublicApi;
    @Autowired private ShiftLifecycleService lifecycleService;
    @Autowired private ShiftQueryService queryService;
    @Autowired private TenantRepository tenantRepository;
    @Autowired private BranchRepository branchRepository;
    @Autowired private AppUserRepository appUserRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JdbcClient jdbcClient;

    private UUID tenantId;
    private UUID branchId;
    private UUID dishId;
    private AppUser cashier;
    private AppUser manager;

    @BeforeEach
    void setUp() {
        tenantId = tenantRepository.save(new Tenant("Devoluciones", "refunds-" + UUID.randomUUID())).getId();
        branchId = branchRepository.save(new Branch(tenantId, "Central", "America/La_Paz")).getId();
        manager = user("encargado", "BRANCH_MANAGER", SUPERVISOR_PIN);
        cashier = user("cajero", "CASHIER", VOID_ONLY_PIN);
        actAs(cashier);
        catalogPublicApi.seedDemoCatalog(tenantId, branchId, "FAST_FOOD");
        dishId = catalogPublicApi.getActiveMenuForBranch(tenantId, branchId).getFirst().dishId();
    }

    @AfterEach
    void tearDown() {
        TenantContextHolder.clear();
    }

    @Test
    @DisplayName("El efectivo de una venta de un turno cerrado sale de la caja del turno abierto")
    void cashRefundOfAnEarlierShiftLeavesTheOpenDrawer() {
        UUID earlier = openShift();
        OrderDto sale = sell(earlier, "CASH");
        close(earlier);
        UUID current = openShift();

        cancel(sale, "CASH", SUPERVISOR_PIN, null);

        assertThat(shift(current).totalCashRefunds()).isEqualByComparingTo(sale.totalAmount());
        assertThat(shift(earlier).totalCashRefunds()).isEqualByComparingTo("0");
        assertThat(shift(earlier).salesByPaymentMethod().get("CASH")).isEqualByComparingTo(sale.totalAmount());
        assertThat(refunds(earlier)).isEmpty();
        assertThat(refunds(current)).singleElement().satisfies(refund -> {
            assertThat(refund.orderId()).isEqualTo(sale.id());
            assertThat(refund.ticketNumber()).isEqualTo(sale.ticketNumber());
            assertThat(refund.amount()).isEqualByComparingTo(sale.totalAmount());
            assertThat(refund.method()).isEqualTo("CASH");
            assertThat(refund.source()).isEqualTo("DRAWER");
            assertThat(refund.fromEarlierShift()).isTrue();
            assertThat(refund.requestedByName()).isEqualTo("cajero");
            assertThat(refund.authorizedByName()).isEqualTo("encargado");
        });
    }

    @Test
    @DisplayName("Sin un turno abierto no se devuelve y la venta sigue pagada")
    void refundNeedsAnOpenShift() {
        UUID earlier = openShift();
        OrderDto sale = sell(earlier, "CASH");
        close(earlier);

        assertThatThrownBy(() -> cancel(sale, "CASH", SUPERVISOR_PIN, null))
            .isInstanceOf(ShiftRequiredException.class)
            .hasMessageContaining("Abre un turno");
        assertThat(jdbcClient.sql("SELECT order_status FROM orders WHERE id = :id").param("id", sale.id())
            .query(String.class).single()).isEqualTo("PAID");
    }

    @Test
    @DisplayName("La venta anulada en su propio turno sigue contando como vendida y resta como devolución")
    void cancelledSaleStaysSoldAndIsSubtractedAsRefund() {
        UUID shiftId = openShift();
        OrderDto kept = sell(shiftId, "CASH");
        OrderDto cancelled = sell(shiftId, "CASH");

        cancel(cancelled, "CASH", SUPERVISOR_PIN, null);

        ShiftAuditDetailDto detail = queryService.getShiftAuditDetail(shiftId);
        assertThat(detail.cashSales()).isEqualByComparingTo(kept.totalAmount().add(cancelled.totalAmount()));
        assertThat(detail.shift().totalCashRefunds()).isEqualByComparingTo(cancelled.totalAmount());
        assertThat(detail.refunds()).singleElement()
            .satisfies(refund -> assertThat(refund.fromEarlierShift()).isFalse());
    }

    @Test
    @DisplayName("Una devolución digital exige que quien autoriza diga de dónde sale el dinero")
    void digitalRefundNeedsASource() {
        UUID shiftId = openShift();
        OrderDto sale = sell(shiftId, "QR");

        assertThatThrownBy(() -> cancel(sale, "DIGITAL", SUPERVISOR_PIN, null))
            .isInstanceOf(ValidationException.class)
            .hasMessageContaining("de dónde sale el dinero");

        cancel(sale, "DIGITAL", SUPERVISOR_PIN, "EXTERNAL");

        assertThat(shift(shiftId).totalCashRefunds()).isEqualByComparingTo("0");
        assertThat(refunds(shiftId)).singleElement().satisfies(refund -> {
            assertThat(refund.method()).isEqualTo("DIGITAL");
            assertThat(refund.source()).isEqualTo("EXTERNAL");
        });
    }

    @Test
    @DisplayName("En la aprobación remota decide el origen quien autoriza, no el cajero")
    void remoteApproverChoosesTheSource() {
        UUID shiftId = openShift();
        OrderDto sale = sell(shiftId, "QR");
        UUID authorizationId = requestCancellation(sale, shiftId, "DIGITAL");

        assertThatThrownBy(() -> approve(authorizationId, null))
            .isInstanceOf(ValidationException.class)
            .hasMessageContaining("de dónde sale el dinero");

        approve(authorizationId, "BUSINESS_ACCOUNT");
        actAs(cashier);
        posPublicApi.cancelOrder(tenantId, sale.id(), request("DIGITAL", null, authorizationId, "EXTERNAL"), cashier.getId());

        assertThat(refunds(shiftId)).singleElement()
            .satisfies(refund -> assertThat(refund.source()).isEqualTo("BUSINESS_ACCOUNT"));
    }

    @Test
    @DisplayName("Una autorización para devolver en digital no sirve para sacar efectivo")
    void authorizationIsBoundToTheRefundMethod() {
        UUID shiftId = openShift();
        OrderDto sale = sell(shiftId, "QR");
        UUID authorizationId = requestCancellation(sale, shiftId, "DIGITAL");
        approve(authorizationId, "BUSINESS_ACCOUNT");
        actAs(cashier);

        assertThatThrownBy(() -> posPublicApi.cancelOrder(
            tenantId, sale.id(), request("CASH", null, authorizationId, null), cashier.getId()))
            .isInstanceOf(BusinessRuleException.class)
            .hasMessageContaining("otro medio");
    }

    @Test
    @DisplayName("Anular ítems no basta para autorizar una devolución con PIN")
    void voidItemPermissionCannotAuthorizeARefund() {
        UUID shiftId = openShift();
        OrderDto sale = sell(shiftId, "CASH");

        assertThatThrownBy(() -> cancel(sale, "CASH", VOID_ONLY_PIN, null))
            .isInstanceOf(ValidationException.class)
            .hasMessageContaining("PIN de supervisor");
    }

    @Test
    @DisplayName("El administrador anula sin PIN porque su autorización es automática")
    void administratorSelfAuthorizes() {
        AppUser admin = user("admin", "ADMIN_TENANT", null);
        actAs(admin);
        UUID shiftId = openShift();
        OrderDto sale = sell(shiftId, "CASH");

        OrderDto cancelled = cancel(sale, "CASH", null, null);

        assertThat(cancelled.cancellationAuthorizedBy()).isEqualTo(admin.getId());
    }

    @Test
    @DisplayName("Quien supervisa se autoriza a sí mismo solo si la sucursal lo permite")
    void supervisorSelfAuthorizationFollowsTheExpenseSetting() {
        actAs(manager, "finance:shifts_supervisor");
        UUID shiftId = openShift();
        OrderDto sale = sell(shiftId, "CASH");

        assertThatThrownBy(() -> cancel(sale, "CASH", null, null))
            .isInstanceOf(ValidationException.class)
            .hasMessageContaining("PIN");

        configurationPublicApi.setOverride(
            SystemParameter.FINANCE_EXPENSE_ALLOW_SELF_APPROVAL, ParameterScope.BRANCH,
            tenantId, branchId, "true", manager.getId(), "Prueba");

        assertThat(cancel(sale, "CASH", null, null).cancellationAuthorizedBy()).isEqualTo(manager.getId());
    }

    private AppUser user(String username, String role, String pin) {
        AppUser user = new AppUser(
            tenantId, branchId, username, username + "-" + UUID.randomUUID() + "@test.com",
            passwordEncoder.encode("Secreta123"), role);
        if (pin != null) {
            user.setPinHash(passwordEncoder.encode(pin));
        }
        return appUserRepository.save(user);
    }

    private void actAs(AppUser user, String... permissions) {
        TenantContextHolder.set(new TenantContext(
            tenantId, branchId, user.getId(), user.getUsername(), user.getRole(), null, java.util.Set.of(permissions)));
    }

    private UUID openShift() {
        return financePublicApi.openShift(new OpenShiftRequest(branchId, new BigDecimal("100.00"))).id();
    }

    private void close(UUID shiftId) {
        lifecycleService.startClosing(shiftId);
        lifecycleService.closeShift(shiftId, new CloseShiftRequest(new BigDecimal("100.00"), null));
    }

    private OrderDto sell(UUID shiftId, String paymentMethod) {
        return posPublicApi.placeOrder(new CreateOrderRequest(
            UUID.randomUUID(), branchId, shiftId, paymentMethod, null,
            List.of(new CreateOrderItemRequest(dishId, 1, new BigDecimal("25.00"), null))));
    }

    private OrderDto cancel(OrderDto sale, String method, String pin, String source) {
        return posPublicApi.cancelOrder(
            tenantId, sale.id(), request(method, pin, null, source), TenantContextHolder.getUserId());
    }

    private static CancelOrderRequest request(String method, String pin, UUID authorizationId, String source) {
        return new CancelOrderRequest(
            "TYPING_ERROR", null, method, false, pin, authorizationId, null, null, source);
    }

    private UUID requestCancellation(OrderDto sale, UUID shiftId, String method) {
        return financePublicApi.createAuthorizationRequest(tenantId, cashier.getId(), new CreateShiftAuthorizationRequest(
            branchId, shiftId, "ORDER_CANCELLATION", sale.id(), sale.totalAmount(), "Error de cobro",
            Map.of("refundMethod", method))).id();
    }

    private void approve(UUID authorizationId, String source) {
        financePublicApi.approveAuthorization(tenantId, manager.getId(), authorizationId, null, "REMOTE_SESSION", source);
    }

    private CashShiftDto shift(UUID shiftId) {
        return queryService.getShiftById(shiftId);
    }

    private List<RefundDto> refunds(UUID shiftId) {
        return queryService.getShiftAuditDetail(shiftId).refunds();
    }
}
