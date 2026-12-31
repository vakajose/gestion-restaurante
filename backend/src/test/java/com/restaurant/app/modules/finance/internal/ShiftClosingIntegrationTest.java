package com.restaurant.app.modules.finance.internal;

import com.restaurant.app.core.common.domain.Branch;
import com.restaurant.app.core.common.domain.Tenant;
import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.common.exception.ResourceConflictException;
import com.restaurant.app.core.common.exception.ShiftRequiredException;
import com.restaurant.app.core.common.exception.UnauthorizedOperationException;
import com.restaurant.app.core.common.repository.BranchRepository;
import com.restaurant.app.core.common.repository.TenantRepository;
import com.restaurant.app.core.security.AppUser;
import com.restaurant.app.core.security.AppUserRepository;
import com.restaurant.app.core.security.JwtService;
import com.restaurant.app.core.security.SystemPermissions;
import com.restaurant.app.core.security.TenantContext;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.configuration.api.ConfigurationPublicApi;
import com.restaurant.app.modules.configuration.api.ParameterScope;
import com.restaurant.app.modules.configuration.api.SystemParameter;
import com.restaurant.app.modules.finance.api.CashShiftDto;
import com.restaurant.app.modules.finance.api.CloseShiftRequest;
import com.restaurant.app.modules.finance.api.CreateExpenseRequest;
import com.restaurant.app.modules.finance.api.OpenShiftRequest;
import com.restaurant.app.modules.finance.api.SaveShiftCountRequest;
import com.restaurant.app.modules.finance.api.ShiftEventDto;
import com.restaurant.app.modules.finance.internal.application.ServiceSessionService;
import com.restaurant.app.modules.finance.internal.application.ShiftLifecycleService;
import com.restaurant.app.modules.finance.internal.application.ShiftQueryService;
import com.restaurant.app.modules.pos.api.CreateOrderItemRequest;
import com.restaurant.app.modules.pos.api.CreateOrderRequest;
import com.restaurant.app.modules.pos.api.PosPublicApi;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Estados del turno, cierre ciego y propiedad (TASK-1137 / ADR-0045). */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ShiftClosingIntegrationTest {

    @Autowired private WebApplicationContext webContext;
    @Autowired private JwtService jwtService;
    @Autowired private ShiftLifecycleService lifecycleService;
    @Autowired private ShiftQueryService queryService;
    @Autowired private ServiceSessionService serviceSessionService;
    @Autowired private ExpenseService expenseService;
    @Autowired private PosPublicApi posPublicApi;
    @Autowired private ConfigurationPublicApi configuration;
    @Autowired private TenantRepository tenantRepository;
    @Autowired private BranchRepository branchRepository;
    @Autowired private AppUserRepository appUserRepository;

    private MockMvc mockMvc;
    private Tenant tenant;
    private UUID tenantId;
    private UUID branchId;
    private AppUser cashier;
    private AppUser otherCashier;
    private AppUser supervisor;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webContext).apply(springSecurity()).build();
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        tenant = tenantRepository.save(new Tenant("Cierre " + suffix, "NIT-C-" + suffix, "cierre-" + suffix));
        tenantId = tenant.getId();
        branchId = branchRepository.save(new Branch(tenantId, "Sucursal " + suffix, "America/La_Paz")).getId();
        cashier = user("cajero_" + suffix, "CASHIER");
        otherCashier = user("otro_" + suffix, "CASHIER");
        supervisor = user("sup_" + suffix, "BRANCH_MANAGER");
        actAs(cashier);
    }

    @AfterEach
    void tearDown() {
        TenantContextHolder.clear();
    }

    @Test
    @DisplayName("El cajero no recibe lo esperado hasta confirmar; el avance se guarda y se retoma")
    void blindCloseHidesExpectedCashUntilConfirmed() {
        UUID shiftId = openShift();
        sell(shiftId, "40.00");
        assertThat(queryService.getCurrentShift(branchId).orElseThrow().expectedCash()).isNull();

        lifecycleService.startClosing(shiftId);
        lifecycleService.saveCount(shiftId, new SaveShiftCountRequest(new BigDecimal("135.00"), "Cuento monedas"));

        CashShiftDto resumed = queryService.getCurrentShift(branchId).orElseThrow();
        assertThat(resumed.status()).isEqualTo("CLOSING");
        assertThat(resumed.actualCash()).isEqualByComparingTo("135.00");
        assertThat(resumed.cashierNotes()).isEqualTo("Cuento monedas");
        assertThat(resumed.expectedCash()).isNull();
        assertThat(resumed.difference()).isNull();
        actAsSupervisor();
        assertThat(queryService.getShiftById(shiftId).expectedCash()).isNull();

        actAs(cashier);
        CashShiftDto closed = confirm(shiftId, "135.00");
        assertThat(closed.status()).isEqualTo("IN_REVIEW");
        assertThat(closed.expectedCash()).isEqualByComparingTo("140.00");
        assertThat(closed.difference()).isEqualByComparingTo("-5.00");
        assertThat(queryService.getCurrentShift(branchId)).isEmpty();
    }

    @Test
    @DisplayName("Quien supervisa ve lo esperado de un turno abierto")
    void supervisorSeesExpectedCashOfOpenShift() {
        UUID shiftId = openShift();
        actAsSupervisor();
        assertThat(queryService.getShiftById(shiftId).expectedCash()).isEqualByComparingTo("100.00");
    }

    @Test
    @DisplayName("En cierre se pausan ventas, gastos y apertura de otro turno; al cancelar se reanudan")
    void closingPausesSalesAndMovements() {
        UUID shiftId = openShift();
        lifecycleService.startClosing(shiftId);

        assertThatThrownBy(() -> sell(shiftId, "10.00"))
            .isInstanceOf(ShiftRequiredException.class).hasMessageContaining("en cierre");
        assertThatThrownBy(() -> sell(null, "10.00"))
            .isInstanceOf(ShiftRequiredException.class).hasMessageContaining("en cierre");
        assertThatThrownBy(() -> expenseService.createExpense(new CreateExpenseRequest(
            branchId, shiftId, "DAILY_OPERATIONAL", "Hielo", BigDecimal.TEN, true, null, null, null
        ))).isInstanceOf(BusinessRuleException.class).hasMessageContaining("en cierre");
        assertThatThrownBy(this::openShift).isInstanceOf(ResourceConflictException.class);

        lifecycleService.cancelClosing(shiftId, null);
        sell(shiftId, "10.00");
        assertThat(queryService.getShiftById(shiftId).totalCashSales()).isEqualByComparingTo("10.00");
    }

    @Test
    @DisplayName("Con cajas individuales, nadie vende ni cierra en el turno de otro cajero")
    void ownShiftIsNotUsedByOthers() {
        individualShifts();
        UUID shiftId = openShift();

        actAs(otherCashier);
        assertThat(queryService.getCurrentShift(branchId)).isEmpty();
        assertThatThrownBy(() -> sell(null, "10.00")).isInstanceOf(ShiftRequiredException.class);
        assertThatThrownBy(() -> sell(shiftId, "10.00"))
            .isInstanceOf(ShiftRequiredException.class).hasMessageContaining("otro cajero");
        assertThatThrownBy(() -> lifecycleService.startClosing(shiftId))
            .isInstanceOf(UnauthorizedOperationException.class);

        actAsSupervisor();
        lifecycleService.startClosing(shiftId);
        ShiftEventDto exception = queryService.getShiftAuditDetail(shiftId).history().getLast();
        assertThat(exception.type()).isEqualTo("CLOSING_STARTED");
        assertThat(exception.actorName()).isEqualTo(supervisor.getUsername());
    }

    @Test
    @DisplayName("Cambiar a caja común con varios turnos propios abiertos avisa en lugar de fallar")
    void switchingToSharedModeWithSeveralOpenShiftsIsAControlledConflict() {
        individualShifts();
        UUID first = openShift();
        actAs(otherCashier);
        openShift();
        setMode("SINGLE_PER_BRANCH");

        assertThatThrownBy(this::openShift).isInstanceOf(ResourceConflictException.class);
        actAs(cashier);
        assertThat(queryService.getCurrentShift(branchId).orElseThrow().id()).isEqualTo(first);
        assertThat(queryService.getShiftById(first).sharingMode()).isEqualTo("INDIVIDUAL");
    }

    @Test
    @DisplayName("Una venta sin conexión va a su turno original, no al siguiente")
    void offlineSaleGoesToItsOriginalShift() throws Exception {
        UUID first = openShift();
        lifecycleService.startClosing(first);
        confirm(first, "120.00");
        UUID second = openShift();

        syncOfflineSale(first, "20.00");

        CashShiftDto reviewed = queryService.getShiftById(first);
        assertThat(reviewed.totalCashSales()).isEqualByComparingTo("20.00");
        assertThat(reviewed.expectedCash()).isEqualByComparingTo("120.00");
        assertThat(reviewed.difference()).isEqualByComparingTo("0.00");
        assertThat(queryService.getShiftById(second).totalCashSales()).isEqualByComparingTo("0.00");

        actAsSupervisor();
        lifecycleService.consolidateShift(first, null);
        syncOfflineSale(first, "15.00");
        actAsSupervisor();
        assertThat(queryService.getShiftById(first).totalCashSales()).isEqualByComparingTo("20.00");
        assertThat(queryService.getShiftAuditDetail(first).history()).extracting(ShiftEventDto::type)
            .containsExactly("OPENED", "CLOSING_STARTED", "COUNT_CONFIRMED", "LATE_SALE", "CONSOLIDATED", "LATE_SALE");
    }

    @Test
    @DisplayName("Quien vendió en un turno común lo ve al cerrarse, aunque no lo abrió ni lo cerró")
    void everyParticipantSeesTheSharedClosedShift() {
        UUID shiftId = openShift();
        actAs(otherCashier);
        sell(shiftId, "10.00");
        actAs(cashier);
        lifecycleService.startClosing(shiftId);
        confirm(shiftId, "110.00");

        actAs(otherCashier);
        assertThat(queryService.getMyClosedShifts(0, 10).items()).extracting(CashShiftDto::id).containsExactly(shiftId);
        assertThat(queryService.getShiftById(shiftId).status()).isEqualTo("IN_REVIEW");
        assertThat(queryService.getShiftsHistory(branchId, null, null, null, "ALL", "ALL", 50)).hasSize(1);

        AppUser stranger = user("nadie_" + UUID.randomUUID().toString().substring(0, 8), "CASHIER");
        actAs(stranger);
        assertThat(queryService.getMyClosedShifts(0, 10).items()).isEmpty();
        assertThatThrownBy(() -> queryService.getShiftById(shiftId)).isInstanceOf(EntityNotFoundException.class);
    }

    @Test
    @DisplayName("Un turno devuelto bloquea la jornada hasta que el cajero lo corrige")
    void returnedShiftBlocksServiceSession() {
        UUID shiftId = openShift();
        UUID sessionId = queryService.getShiftById(shiftId).serviceSessionId();
        assertThat(sessionId).isNotNull();
        lifecycleService.startClosing(shiftId);
        assertThatThrownBy(() -> serviceSessionService.closeServiceSession(sessionId))
            .isInstanceOf(BusinessRuleException.class);
        confirm(shiftId, "90.00");

        actAsSupervisor();
        lifecycleService.returnShift(shiftId, "Revisa los billetes");
        assertThatThrownBy(() -> serviceSessionService.closeServiceSession(sessionId))
            .isInstanceOf(BusinessRuleException.class).hasMessageContaining("devueltos");

        actAs(cashier);
        assertThat(queryService.getShiftById(shiftId).returnReason()).isEqualTo("Revisa los billetes");
        assertThat(confirm(shiftId, "100.00").status()).isEqualTo("IN_REVIEW");
        assertThat(serviceSessionService.closeServiceSession(sessionId).session().status()).isEqualTo("CLOSED");
    }

    @Test
    @DisplayName("Un cajero no opera turnos de otra sucursal")
    void cashierCannotOperateAnotherBranch() {
        UUID shiftId = openShift();
        UUID otherBranchId = branchRepository.save(new Branch(tenantId, "Otra sucursal", "America/La_Paz")).getId();
        TenantContextHolder.set(new TenantContext(
            tenantId, otherBranchId, otherCashier.getId(), otherCashier.getUsername(), "CASHIER", tenant.getSlug(), Set.of()
        ));

        assertThatThrownBy(() -> lifecycleService.startClosing(shiftId)).isInstanceOf(EntityNotFoundException.class);
    }

    @Test
    @DisplayName("API: el cajero cierra; devolver, consolidar y reabrir son del supervisor")
    void closingApiEnforcesPermissions() throws Exception {
        UUID shiftId = openShift();
        String cashierToken = token(cashier, SystemPermissions.FINANCE_SHIFTS);
        String supervisorToken = token(supervisor, SystemPermissions.FINANCE_SHIFTS_SUPERVISOR);
        String base = "/api/v1/finance/shifts/" + shiftId;

        mockMvc.perform(post(base + "/closing").header("Authorization", cashierToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("CLOSING"))
            .andExpect(jsonPath("$.expectedCash").doesNotExist());
        mockMvc.perform(put(base + "/closing").header("Authorization", cashierToken)
                .contentType(MediaType.APPLICATION_JSON).content("{\"actualCash\": -1}"))
            .andExpect(status().isBadRequest());
        mockMvc.perform(post(base + "/closing/cancel").header("Authorization", cashierToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("OPEN"));
        mockMvc.perform(post(base + "/closing").header("Authorization", cashierToken)).andExpect(status().isOk());
        mockMvc.perform(post(base + "/close").header("Authorization", cashierToken)
                .contentType(MediaType.APPLICATION_JSON).content("{\"actualCash\": 90}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.difference").value(-10.0));

        for (String action : List.of("/return", "/consolidate", "/reopen")) {
            mockMvc.perform(post(base + action).header("Authorization", cashierToken)
                    .contentType(MediaType.APPLICATION_JSON).content("{\"reason\": \"x\", \"notes\": \"x\"}"))
                .andExpect(status().isForbidden());
        }
        mockMvc.perform(post(base + "/consolidate").header("Authorization", supervisorToken))
            .andExpect(status().isBadRequest());
        mockMvc.perform(post(base + "/consolidate").header("Authorization", supervisorToken)
                .contentType(MediaType.APPLICATION_JSON).content("{\"notes\": \"Se descuenta\"}"))
            .andExpect(status().isOk());
        mockMvc.perform(post(base + "/reopen").header("Authorization", supervisorToken)
                .contentType(MediaType.APPLICATION_JSON).content("{\"reason\": \"Faltó un gasto\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("IN_REVIEW"));
    }

    @Test
    @DisplayName("Cerrar la jornada consolida los turnos cuadrados y deja en revisión los que tienen diferencia")
    void closingServiceSessionConsolidatesOnlyBalancedShifts() {
        individualShifts();
        UUID balanced = openShift();
        UUID sessionId = queryService.getShiftById(balanced).serviceSessionId();
        lifecycleService.startClosing(balanced);
        confirm(balanced, "100.00");
        actAs(otherCashier);
        UUID short_ = openShift();
        lifecycleService.startClosing(short_);
        confirm(short_, "90.00");

        actAsSupervisor();
        var closed = serviceSessionService.closeServiceSession(sessionId);

        assertThat(closed.session().status()).isEqualTo("CLOSED");
        assertThat(queryService.getShiftById(balanced).status()).isEqualTo("CONSOLIDATED");
        assertThat(queryService.getShiftById(balanced).consolidatedBy()).isEqualTo(supervisor.getId());
        assertThat(queryService.getShiftById(short_).status()).isEqualTo("IN_REVIEW");
        assertThat(closed.shifts()).extracting(CashShiftDto::status)
            .containsExactlyInAnyOrder("CONSOLIDATED", "IN_REVIEW");
    }

    @Test
    @DisplayName("API: consolidar cuadrados solo toca los turnos en revisión sin diferencia y es del supervisor")
    void consolidateBalancedSkipsShiftsWithDifference() throws Exception {
        individualShifts();
        UUID balanced = openShift();
        lifecycleService.startClosing(balanced);
        confirm(balanced, "100.00");
        actAs(otherCashier);
        UUID short_ = openShift();
        lifecycleService.startClosing(short_);
        confirm(short_, "90.00");
        String body = "{\"shiftIds\": [\"%s\", \"%s\"]}".formatted(balanced, short_);
        String url = "/api/v1/finance/shifts/consolidate-balanced";

        mockMvc.perform(post(url).header("Authorization", token(cashier, SystemPermissions.FINANCE_SHIFTS))
                .contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isForbidden());
        mockMvc.perform(post(url).header("Authorization", token(supervisor, SystemPermissions.FINANCE_SHIFTS_SUPERVISOR))
                .contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].id").value(balanced.toString()))
            .andExpect(jsonPath("$[0].status").value("CONSOLIDATED"));

        actAsSupervisor();
        assertThat(queryService.getShiftById(short_).status()).isEqualTo("IN_REVIEW");
    }

    @Test
    @DisplayName("API: abrir y cerrar la jornada es del supervisor, también por la vía del catálogo")
    void serviceSessionsBelongToTheSupervisor() throws Exception {
        UUID shiftId = openShift();
        UUID sessionId = queryService.getShiftById(shiftId).serviceSessionId();
        String cashierToken = token(cashier, SystemPermissions.FINANCE_SHIFTS, "catalog:read", "catalog:write");
        String body = "{\"branchId\": \"%s\", \"menuMode\": \"FULL_CATALOG\"}".formatted(branchId);

        for (String url : List.of("/api/v1/finance/service-sessions/open", "/api/v1/catalog/service-sessions/configure")) {
            mockMvc.perform(post(url).header("Authorization", cashierToken)
                    .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
        }
        mockMvc.perform(post("/api/v1/finance/service-sessions/" + sessionId + "/close")
                .header("Authorization", cashierToken))
            .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/finance/service-sessions/open")
                .header("Authorization", token(supervisor, SystemPermissions.FINANCE_SHIFTS_SUPERVISOR))
                .contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.configuredByName").value(supervisor.getUsername()));
    }

    private UUID openShift() {
        return lifecycleService.openShift(new OpenShiftRequest(branchId, new BigDecimal("100.00"))).id();
    }

    private CashShiftDto confirm(UUID shiftId, String counted) {
        return lifecycleService.closeShift(shiftId, new CloseShiftRequest(new BigDecimal(counted), null));
    }

    private void sell(UUID shiftId, String price) {
        posPublicApi.placeOrder(new CreateOrderRequest(
            UUID.randomUUID(), branchId, shiftId, "CASH", null,
            List.of(new CreateOrderItemRequest(UUID.randomUUID(), 1, new BigDecimal(price), null))
        ));
    }

    private void syncOfflineSale(UUID shiftId, String price) throws Exception {
        mockMvc.perform(post("/api/v1/pos/orders/sync")
                .header("Authorization", token(cashier, "pos:access", "pos:order_create"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"orders": [{"clientTransactionId": "%s", "branchId": "%s", "cashShiftId": "%s", "paymentMethod": "CASH",
                      "items": [{"dishId": "%s", "quantity": 1, "unitPrice": %s}]}]}
                    """.formatted(UUID.randomUUID(), branchId, shiftId, UUID.randomUUID(), price)))
            .andExpect(status().isOk());
        actAs(cashier);
    }

    private void individualShifts() {
        setMode("INDIVIDUAL_PER_CASHIER");
    }

    private void setMode(String mode) {
        configuration.setOverride(SystemParameter.FINANCE_SHIFT_CONCURRENCY_MODE, ParameterScope.BRANCH,
            tenantId, branchId, mode, supervisor.getId(), "Prueba");
    }

    private AppUser user(String username, String role) {
        return appUserRepository.save(
            new AppUser(tenantId, branchId, username, username + "@demo.com", "hash", role)
        );
    }

    private void actAsSupervisor() {
        actAs(supervisor, SystemPermissions.FINANCE_SHIFTS_SUPERVISOR);
    }

    private void actAs(AppUser user, String... permissions) {
        TenantContextHolder.set(new TenantContext(tenantId, branchId, user.getId(), user.getUsername(), user.getRole(),
            tenant.getSlug(), Set.of(permissions)));
    }

    private String token(AppUser user, String... permissions) {
        return "Bearer " + jwtService.generateToken(user.getId(), user.getUsername(), user.getRole(), tenantId, branchId,
            tenant.getSlug(), List.of(permissions));
    }
}
