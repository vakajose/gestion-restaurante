package com.restaurant.app.modules.finance.internal;

import com.restaurant.app.core.common.domain.Branch;
import com.restaurant.app.core.common.domain.Tenant;
import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.core.common.repository.BranchRepository;
import com.restaurant.app.core.common.repository.TenantRepository;
import com.restaurant.app.core.security.AppUser;
import com.restaurant.app.core.security.AppUserRepository;
import com.restaurant.app.core.security.JwtService;
import com.restaurant.app.core.security.SystemPermissions;
import com.restaurant.app.core.security.TenantContext;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.catalog.api.CatalogPublicApi;
import com.restaurant.app.modules.finance.api.AuthorizationApprovedEvent;
import com.restaurant.app.modules.finance.api.CloseShiftRequest;
import com.restaurant.app.modules.finance.api.CreateExpenseRequest;
import com.restaurant.app.modules.finance.api.CreateShiftAuthorizationRequest;
import com.restaurant.app.modules.finance.api.ExpenseApprovalRequest;
import com.restaurant.app.modules.finance.api.ExpenseDto;
import com.restaurant.app.modules.finance.api.OpenShiftRequest;
import com.restaurant.app.modules.finance.api.ShiftAuthorizationDto;
import com.restaurant.app.modules.finance.internal.application.CashShiftStore;
import com.restaurant.app.modules.finance.internal.application.ServiceSessionService;
import com.restaurant.app.modules.finance.internal.application.ShiftAuthorizationService;
import com.restaurant.app.modules.finance.internal.application.ShiftLifecycleService;
import com.restaurant.app.modules.finance.internal.application.ShiftQueryService;
import com.restaurant.app.modules.finance.internal.domain.CashShift;
import com.restaurant.app.modules.finance.internal.domain.SharingMode;
import com.restaurant.app.modules.finance.internal.domain.ShiftActor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Integridad de autorizaciones y alcance del histórico del cajero (BUG-1104 / TASK-1126 / TASK-1128). */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
@RecordApplicationEvents
class ShiftAuthorizationWorkflowIntegrationTest {

    private static final String SUPERVISOR_PIN = "4321";

    @Autowired private WebApplicationContext webContext;
    @Autowired private JwtService jwtService;
    @Autowired private TenantRepository tenantRepository;
    @Autowired private BranchRepository branchRepository;
    @Autowired private AppUserRepository appUserRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private CatalogPublicApi catalogPublicApi;
    @Autowired private ShiftLifecycleService lifecycleService;
    @Autowired private ShiftQueryService queryService;
    @Autowired private ServiceSessionService serviceSessionService;
    @Autowired private ExpenseService expenseService;
    @Autowired private ShiftAuthorizationService authorizationService;
    @Autowired private CashShiftStore shifts;
    @Autowired private ApplicationEvents events;

    private MockMvc mockMvc;
    private Tenant tenant;
    private UUID tenantId;
    private UUID branchId;
    private AppUser cashier;
    private AppUser otherCashier;
    private AppUser supervisor;
    private UUID shiftId;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webContext).apply(springSecurity()).build();
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        tenant = tenantRepository.save(new Tenant("Auth WF " + suffix, "NIT-W-" + suffix, "auth-wf-" + suffix));
        tenantId = tenant.getId();
        branchId = branchRepository.save(new Branch(tenantId, "Sucursal " + suffix, "America/La_Paz")).getId();
        cashier = user("cajero_" + suffix, "CASHIER");
        otherCashier = user("otro_" + suffix, "CASHIER");
        supervisor = user("sup_" + suffix, "BRANCH_MANAGER");
        supervisor.setPinHash(passwordEncoder.encode(SUPERVISOR_PIN));
        appUserRepository.save(supervisor);

        actAs(cashier);
        catalogPublicApi.seedDemoCatalog(tenantId, branchId, "FAST_FOOD");
        shiftId = lifecycleService.openShift(new OpenShiftRequest(branchId, new BigDecimal("100.00"))).id();
    }

    @AfterEach
    void tearDown() {
        TenantContextHolder.clear();
    }

    @Test
    @DisplayName("No se puede cerrar el turno con autorizaciones pendientes; al resolverlas sí (BUG-1104)")
    void pendingAuthorizationBlocksShiftClose() {
        ShiftAuthorizationDto auth = requestCancellation(shiftId);

        assertThatThrownBy(this::closeShift)
            .isInstanceOf(BusinessRuleException.class)
            .hasMessageContaining("1 autorización pendiente")
            .hasMessageContaining("Anulación de venta");
        assertThat(queryService.getShiftById(shiftId).status()).isEqualTo("OPEN");

        authorizationService.reject(tenantId, supervisor.getId(), auth.id(), "No procede", "REMOTE_SESSION");
        closeShift();
        assertThat(queryService.getShiftById(shiftId).status()).isEqualTo("IN_REVIEW");
    }

    @Test
    @DisplayName("La jornada no cierra si queda una autorización pendiente en la sucursal, aunque no tenga turno (BUG-1104)")
    void pendingAuthorizationBlocksServiceSessionClose() {
        UUID sessionId = queryService.getShiftById(shiftId).serviceSessionId();
        assertThat(sessionId).isNotNull();
        closeShift();
        ShiftAuthorizationDto auth = requestCancellation(null);

        assertThatThrownBy(() -> serviceSessionService.closeServiceSession(sessionId))
            .isInstanceOf(BusinessRuleException.class)
            .hasMessageContaining("1 autorización pendiente");
        assertThat(serviceSessionService.listServiceSessions(branchId, 5).getFirst().session().status()).isNotEqualTo("CLOSED");

        authorizationService.reject(tenantId, supervisor.getId(), auth.id(), "No procede", "REMOTE_SESSION");
        assertThat(serviceSessionService.closeServiceSession(sessionId).session().status()).isEqualTo("CLOSED");
    }

    @Test
    @DisplayName("Catálogo no ofrece una vía alterna para cerrar la jornada sin validaciones de caja (BUG-1104)")
    void catalogCannotCloseServiceSessionBypassingFinance() throws Exception {
        UUID sessionId = queryService.getShiftById(shiftId).serviceSessionId();

        mockMvc.perform(post("/api/v1/catalog/service-sessions/" + sessionId + "/close")
            .header("Authorization", token(supervisor, SystemPermissions.FINANCE_SHIFTS_SUPERVISOR)));

        actAs(cashier);
        assertThat(serviceSessionService.listServiceSessions(branchId, 5).getFirst().session().status()).isNotEqualTo("CLOSED");
    }

    @Test
    @DisplayName("Un gasto pendiente entra a la cola única y bloquea el cierre; aprobar la autorización aprueba el gasto (BUG-1104)")
    void approvingAuthorizationApprovesExpense() {
        ExpenseDto expense = expenseService.createExpense(expense("15.00", null));
        assertThat(expense.approvalStatus()).isEqualTo("PENDING_APPROVAL");
        ShiftAuthorizationDto auth = onlyPending();
        assertThat(auth.requestType()).isEqualTo("EXPENSE");
        assertThat(auth.referenceId()).isEqualTo(expense.id());
        assertThat(auth.amount()).isEqualByComparingTo("15.00");
        assertThatThrownBy(this::closeShift).isInstanceOf(BusinessRuleException.class);

        authorizationService.approve(tenantId, supervisor.getId(), auth.id(), "Ok", "REMOTE_SESSION");

        ExpenseDto approved = expenseService.getExpenseById(expense.id());
        assertThat(approved.approvalStatus()).isEqualTo("APPROVED");
        assertThat(approved.approvedBy()).isEqualTo(supervisor.getId());
        actAs(supervisor, SystemPermissions.FINANCE_SHIFTS_SUPERVISOR);
        assertThat(queryService.getShiftById(shiftId).expectedCash()).isEqualByComparingTo("85.00");
    }

    @Test
    @DisplayName("Rechazar el gasto desde Gastos también resuelve su autorización y libera el cierre (BUG-1104)")
    void decidingExpenseResolvesItsAuthorization() {
        ExpenseDto expense = expenseService.createExpense(expense("15.00", null));

        actAs(supervisor, SystemPermissions.FINANCE_EXPENSES_APPROVE);
        ExpenseDto rejected = expenseService.approveExpense(expense.id(), new ExpenseApprovalRequest("REJECTED", "Sin respaldo"));

        assertThat(rejected.approvalStatus()).isEqualTo("REJECTED");
        assertThat(rejected.approvalNotes()).isEqualTo("Sin respaldo");
        assertThat(authorizationService.list(tenantId, branchId, "PENDING")).isEmpty();
        assertThat(authorizationService.list(tenantId, branchId, "REJECTED")).hasSize(1);
        closeShift();
    }

    @Test
    @DisplayName("Gasto con PIN de supervisor queda aprobado al instante en la sesión del cajero (BUG-1104)")
    void expenseWithSupervisorPinIsApprovedInline() throws Exception {
        mockMvc.perform(post("/api/v1/finance/expenses")
                .header("Authorization", token(cashier, SystemPermissions.FINANCE_EXPENSES_CREATE))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"branchId":"%s","cashShiftId":"%s","expenseType":"DAILY_OPERATIONAL","description":"Hielo",
                     "amount":12.5,"paidFromCashDrawer":true,"supervisorPin":"%s"}
                    """.formatted(branchId, shiftId, SUPERVISOR_PIN)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.approvalStatus").value("APPROVED"))
            .andExpect(jsonPath("$.approvedBy").value(supervisor.getId().toString()));

        actAs(cashier);
        ShiftAuthorizationDto auth = authorizationService.list(tenantId, branchId, "APPROVED").getFirst();
        assertThat(auth.decisionChannel()).isEqualTo("IN_SITU_PIN");
        assertThat(auth.requestedBy()).isEqualTo(cashier.getId());
        actAs(supervisor, SystemPermissions.FINANCE_SHIFTS_SUPERVISOR);
        assertThat(queryService.getShiftById(shiftId).expectedCash()).isEqualByComparingTo("87.50");
    }

    @Test
    @DisplayName("Un PIN inválido rechaza el gasto completo sin dejar registros a medias (BUG-1104)")
    void expenseWithInvalidPinLeavesNothingBehind() {
        assertThatThrownBy(() -> expenseService.createExpense(expense("15.00", "0000")))
            .isInstanceOf(ValidationException.class)
            .hasMessageContaining("PIN de supervisor");
        assertThat(expenseService.getExpenses(null, shiftId, null, null, null)).isEmpty();
        assertThat(authorizationService.list(tenantId, branchId, null)).isEmpty();
    }

    @Test
    @DisplayName("El cajero resuelve la cola con PIN de supervisor sin cerrar sesión; un PIN malo la deja pendiente (BUG-1104)")
    void cashierApprovesQueueWithSupervisorPin() throws Exception {
        ShiftAuthorizationDto auth = requestCancellation(shiftId);
        String url = "/api/v1/finance/authorizations/" + auth.id() + "/approve-with-pin";
        String cashierToken = token(cashier, SystemPermissions.FINANCE_SHIFTS);

        mockMvc.perform(post(url).header("Authorization", cashierToken)
                .contentType(MediaType.APPLICATION_JSON).content("{\"pin\":\"0000\"}"))
            .andExpect(status().isBadRequest());
        actAs(cashier);
        assertThat(onlyPending().id()).isEqualTo(auth.id());

        mockMvc.perform(post(url).header("Authorization", cashierToken)
                .contentType(MediaType.APPLICATION_JSON).content("{\"pin\":\"" + SUPERVISOR_PIN + "\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("APPROVED"))
            .andExpect(jsonPath("$.decisionChannel").value("IN_SITU_PIN"))
            .andExpect(jsonPath("$.decidedBy").value(supervisor.getId().toString()));
    }

    @Test
    @DisplayName("Toda aprobación publica AuthorizationApprovedEvent con su payload; un rechazo no (TASK-1128)")
    void approvalPublishesEventWithPayload() {
        ShiftAuthorizationDto approved = authorizationService.createRequest(tenantId, cashier.getId(),
            new CreateShiftAuthorizationRequest(branchId, shiftId, "SUBSCRIPTION_UNPAID", null, null, "Cortesía",
                Map.of("motivo", "cortesia")));
        ShiftAuthorizationDto rejected = requestCancellation(shiftId);

        authorizationService.reject(tenantId, supervisor.getId(), rejected.id(), "No", "REMOTE_SESSION");
        authorizationService.approve(tenantId, supervisor.getId(), approved.id(), null, "REMOTE_SESSION");

        List<AuthorizationApprovedEvent> published = events.stream(AuthorizationApprovedEvent.class).toList();
        assertThat(published).hasSize(1);
        assertThat(published.getFirst().authorizationId()).isEqualTo(approved.id());
        assertThat(published.getFirst().approvedBy()).isEqualTo(supervisor.getId());
        assertThat(published.getFirst().cashShiftId()).isEqualTo(shiftId);
        assertThat(published.getFirst().payload()).containsEntry("motivo", "cortesia");
    }

    @Test
    @DisplayName("El histórico del cajero ignora cashierId ajeno: solo ve sus turnos (TASK-1126)")
    void cashierHistoryIsScopedToOwnShifts() throws Exception {
        UUID foreignShift = closedShiftOf(otherCashier);
        String url = "/api/v1/finance/shifts/history?cashierId=" + otherCashier.getId();

        mockMvc.perform(get(url).header("Authorization", token(cashier, SystemPermissions.FINANCE_SHIFTS)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.id == '%s')]".formatted(foreignShift)).isEmpty())
            .andExpect(jsonPath("$[0].id").value(shiftId.toString()));
        mockMvc.perform(get(url).header("Authorization", token(supervisor, SystemPermissions.FINANCE_SHIFTS_SUPERVISOR)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].id").value(foreignShift.toString()));
    }

    @Test
    @DisplayName("El cajero no puede abrir por ID el detalle de un turno cerrado ajeno (TASK-1126)")
    void cashierCannotReadForeignClosedShift() {
        UUID foreignShift = closedShiftOf(otherCashier);

        actAs(cashier, SystemPermissions.FINANCE_SHIFTS);
        assertThatThrownBy(() -> queryService.getShiftAuditDetail(foreignShift)).isInstanceOf(EntityNotFoundException.class);
        assertThatThrownBy(() -> queryService.getShiftSummary(foreignShift)).isInstanceOf(EntityNotFoundException.class);
        assertThat(queryService.getShifts(branchId)).extracting("id").containsExactly(shiftId);
        assertThat(queryService.getShiftAuditDetail(shiftId).shift().id()).isEqualTo(shiftId);

        actAs(supervisor, SystemPermissions.FINANCE_SHIFTS_SUPERVISOR);
        assertThat(queryService.getShiftAuditDetail(foreignShift).shift().id()).isEqualTo(foreignShift);
    }

    @Test
    @DisplayName("Mis Turnos pagina los cierres propios e incluye los que cerró aunque los abriera un supervisor (TASK-1126)")
    void myClosedShiftsArePaginated() throws Exception {
        closedShiftOf(otherCashier);
        UUID first = closedShiftOf(cashier);
        UUID openedBySupervisor = closedShift(supervisor, cashier);
        String cashierToken = token(cashier, SystemPermissions.FINANCE_SHIFTS);

        mockMvc.perform(get("/api/v1/finance/shifts/mine?page=0&size=1").header("Authorization", cashierToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(2))
            .andExpect(jsonPath("$.content.length()").value(1))
            .andExpect(jsonPath("$.content[0].id").value(openedBySupervisor.toString()));
        mockMvc.perform(get("/api/v1/finance/shifts/mine?page=1&size=1").header("Authorization", cashierToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[0].id").value(first.toString()));
    }

    private AppUser user(String name, String role) {
        return appUserRepository.save(new AppUser(tenantId, branchId, name, name + "@test.com", "hash", role));
    }

    private void actAs(AppUser user, String... permissions) {
        TenantContextHolder.set(new TenantContext(tenantId, branchId, user.getId(), user.getUsername(), user.getRole(),
            tenant.getSlug(), Set.of(permissions)));
    }

    private String token(AppUser user, String... permissions) {
        return "Bearer " + jwtService.generateToken(user.getId(), user.getUsername(), user.getRole(), tenantId, branchId,
            tenant.getSlug(), List.of(permissions));
    }

    private void closeShift() {
        lifecycleService.startClosing(shiftId);
        lifecycleService.closeShift(shiftId, new CloseShiftRequest(new BigDecimal("100.00"), null));
    }

    private ShiftAuthorizationDto requestCancellation(UUID cashShiftId) {
        return authorizationService.createRequest(tenantId, cashier.getId(), new CreateShiftAuthorizationRequest(
            branchId, cashShiftId, "ORDER_CANCELLATION", UUID.randomUUID(), new BigDecimal("20.00"), "Error de digitación"));
    }

    private ShiftAuthorizationDto onlyPending() {
        List<ShiftAuthorizationDto> pending = authorizationService.list(tenantId, branchId, "PENDING");
        assertThat(pending).hasSize(1);
        return pending.getFirst();
    }

    private CreateExpenseRequest expense(String amount, String pin) {
        return new CreateExpenseRequest(branchId, shiftId, "DAILY_OPERATIONAL", "Hielo", new BigDecimal(amount), true, null, null, pin);
    }

    private UUID closedShiftOf(AppUser owner) {
        return closedShift(owner, owner);
    }

    private UUID closedShift(AppUser openedBy, AppUser closedBy) {
        CashShift shift = CashShift.open(
            tenantId, branchId, openedBy.getId(), SharingMode.SHARED, BigDecimal.TEN, Instant.now()
        );
        ShiftActor closer = new ShiftActor(closedBy.getId(), false);
        shift.startClosing(closer, Instant.now());
        shift.confirmCount(closer, BigDecimal.TEN, null, BigDecimal.ZERO, Instant.now());
        return shifts.save(shift).id();
    }
}
