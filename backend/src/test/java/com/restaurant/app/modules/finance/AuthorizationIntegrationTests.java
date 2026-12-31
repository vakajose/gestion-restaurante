package com.restaurant.app.modules.finance;

import com.restaurant.app.core.common.domain.Branch;
import com.restaurant.app.core.common.domain.Tenant;
import com.restaurant.app.core.common.repository.BranchRepository;
import com.restaurant.app.core.common.repository.TenantRepository;
import com.restaurant.app.core.security.AppUser;
import com.restaurant.app.core.security.AppUserRepository;
import com.restaurant.app.core.security.JwtService;
import com.restaurant.app.core.security.SystemPermissions;
import com.restaurant.app.core.security.TenantContext;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.catalog.api.CatalogPublicApi;
import com.restaurant.app.modules.catalog.api.DishPriceDto;
import com.restaurant.app.modules.finance.api.CreateShiftAuthorizationRequest;
import com.restaurant.app.modules.finance.api.CashShiftDto;
import com.restaurant.app.modules.finance.api.FinancePublicApi;
import com.restaurant.app.modules.finance.api.OpenShiftRequest;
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
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AuthorizationIntegrationTests {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private BranchRepository branchRepository;

    @Autowired
    private AppUserRepository appUserRepository;

    @Autowired
    private CatalogPublicApi catalogPublicApi;

    @Autowired
    private FinancePublicApi financePublicApi;

    @Autowired
    private PosPublicApi posPublicApi;

    private MockMvc mockMvc;
    private UUID branchId;
    private UUID shiftId;
    private String cashierToken;
    private OrderDto qrOrder;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders
            .webAppContextSetup(context)
            .apply(springSecurity())
            .build();

        String suffix = UUID.randomUUID().toString().substring(0, 8);
        Tenant tenant = tenantRepository.save(new Tenant("Auth Test " + suffix, "NIT-A-" + suffix, "auth-test-" + suffix));
        Branch branch = branchRepository.save(new Branch(tenant.getId(), "Sucursal Auth " + suffix, "America/La_Paz"));
        this.branchId = branch.getId();

        AppUser cashier = appUserRepository.save(new AppUser(
            tenant.getId(),
            branchId,
            "cajero_" + suffix,
            "cajero_" + suffix + "@test.com",
            "hashed_pwd",
            "CASHIER"
        ));

        this.cashierToken = "Bearer " + jwtService.generateToken(
            cashier.getId(),
            cashier.getUsername(),
            cashier.getRole(),
            tenant.getId(),
            branchId,
            tenant.getSlug(),
            List.of(SystemPermissions.POS_ACCESS, SystemPermissions.FINANCE_SHIFTS)
        );

        TenantContextHolder.set(new TenantContext(tenant.getId(), branchId, cashier.getId(), cashier.getUsername(), "CASHIER"));
        catalogPublicApi.seedDemoCatalog(tenant.getId(), branchId, "FAST_FOOD");
        List<DishPriceDto> menu = catalogPublicApi.getActiveMenuForBranch(tenant.getId(), branchId);
        CashShiftDto shift = financePublicApi.openShift(new OpenShiftRequest(branchId, new BigDecimal("100.00")));
        this.shiftId = shift.id();

        this.qrOrder = posPublicApi.placeOrder(new CreateOrderRequest(
            UUID.randomUUID(),
            branchId,
            shiftId,
            "QR",
            "Comanda QR",
            List.of(new CreateOrderItemRequest(menu.get(0).dishId(), 2, new BigDecimal("40.00"), null))
        ));
    }

    @AfterEach
    void tearDown() {
        TenantContextHolder.clear();
    }

    @Test
    @DisplayName("POST /api/v1/finance/authorizations con ORDER_CANCELLATION y amount nulo deriva el monto de la orden (PB-077)")
    void createOrderCancellationAuthorizationWithNullAmountDerivesOrderTotal() throws Exception {
        String body = """
            {
                "branchId": "%s",
                "cashShiftId": "%s",
                "requestType": "ORDER_CANCELLATION",
                "referenceId": "%s",
                "justification": "Devolución por QR sin monto explícito"
            }
            """.formatted(branchId, shiftId, qrOrder.id());

        mockMvc.perform(post("/api/v1/finance/authorizations")
                .header("Authorization", cashierToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.requestType").value("ORDER_CANCELLATION"))
            .andExpect(jsonPath("$.referenceId").value(qrOrder.id().toString()))
            .andExpect(jsonPath("$.amount").value(80.0));
    }

    @Test
    @DisplayName("POST /api/v1/finance/authorizations con ORDER_CANCELLATION y amount explícito persiste el monto (PB-077)")
    void createOrderCancellationAuthorizationWithExplicitAmountSucceeds() throws Exception {
        String body = """
            {
                "branchId": "%s",
                "cashShiftId": "%s",
                "requestType": "ORDER_CANCELLATION",
                "referenceId": "%s",
                "amount": 80.00,
                "justification": "Devolución por QR con monto explícito"
            }
            """.formatted(branchId, shiftId, qrOrder.id());

        mockMvc.perform(post("/api/v1/finance/authorizations")
                .header("Authorization", cashierToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.amount").value(80.0));
    }

    @Test
    @DisplayName("POST /api/v1/finance/authorizations con EXPENSE sin monto sigue rechazando con 400 Bad Request")
    void createExpenseAuthorizationWithoutAmountFailsValidation() throws Exception {
        String body = """
            {
                "branchId": "%s",
                "cashShiftId": "%s",
                "requestType": "EXPENSE",
                "justification": "Gasto sin monto"
            }
            """.formatted(branchId, shiftId);

        mockMvc.perform(post("/api/v1/finance/authorizations")
                .header("Authorization", cashierToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("Aprobar gastos no basta para decidir una anulación: exige supervisar turnos (TASK-1128)")
    void expenseApproverCannotDecideACancellation() throws Exception {
        UUID authorizationId = financePublicApi.createAuthorizationRequest(
            qrOrder.tenantId(), TenantContextHolder.getUserId(), new CreateShiftAuthorizationRequest(
                branchId, shiftId, "ORDER_CANCELLATION", qrOrder.id(), qrOrder.totalAmount(), "Error de cobro")).id();

        mockMvc.perform(post("/api/v1/finance/authorizations/" + authorizationId + "/approve")
                .header("Authorization", tokenWith(SystemPermissions.FINANCE_EXPENSES_APPROVE)))
            .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/finance/authorizations/" + authorizationId + "/approve")
                .header("Authorization", tokenWith(SystemPermissions.FINANCE_SHIFTS_SUPERVISOR)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("APPROVED"));
    }

    @Test
    @DisplayName("GET /authorizations/self-authorization dice si quien consulta anula sin PIN (TASK-1128)")
    void selfAuthorizationTellsWhetherAPinIsNeeded() throws Exception {
        mockMvc.perform(get("/api/v1/finance/authorizations/self-authorization?branchId=" + branchId)
                .header("Authorization", cashierToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.selfAuthorizes").value(false));

        AppUser admin = appUserRepository.save(new AppUser(
            qrOrder.tenantId(), branchId, "admin_" + UUID.randomUUID(), UUID.randomUUID() + "@test.com",
            "hashed_pwd", "ADMIN_TENANT"));
        String adminToken = "Bearer " + jwtService.generateToken(
            admin.getId(), admin.getUsername(), admin.getRole(), qrOrder.tenantId(), branchId, "auth-test", List.of());

        mockMvc.perform(get("/api/v1/finance/authorizations/self-authorization?branchId=" + branchId)
                .header("Authorization", adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.selfAuthorizes").value(true));
    }

    private String tokenWith(String permission) {
        AppUser user = appUserRepository.save(new AppUser(
            qrOrder.tenantId(), branchId, "aprobador_" + UUID.randomUUID(), UUID.randomUUID() + "@test.com",
            "hashed_pwd", "SUPERVISOR_CUSTOM"));
        return "Bearer " + jwtService.generateToken(
            user.getId(), user.getUsername(), user.getRole(), qrOrder.tenantId(), branchId, "auth-test",
            List.of(permission));
    }
}
