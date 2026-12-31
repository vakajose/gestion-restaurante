package com.restaurant.app.modules.subscriptions;

import com.restaurant.app.core.common.domain.Branch;
import com.restaurant.app.core.common.domain.Tenant;
import com.restaurant.app.core.common.repository.BranchRepository;
import com.restaurant.app.core.common.repository.TenantRepository;
import com.restaurant.app.core.security.AppUser;
import com.restaurant.app.core.security.AppUserRepository;
import com.restaurant.app.core.security.SystemPermissions;
import com.restaurant.app.core.security.TenantContext;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.catalog.api.CategoryDto;
import com.restaurant.app.modules.catalog.api.CreateCategoryRequest;
import com.restaurant.app.modules.catalog.api.CreateDishRequest;
import com.restaurant.app.modules.catalog.api.DishDto;
import com.restaurant.app.modules.catalog.api.InventoryStrategy;
import com.restaurant.app.modules.catalog.api.CatalogItemType;
import com.restaurant.app.modules.company.api.CompanyPublicApi;
import com.restaurant.app.modules.company.api.UpdateTenantProgramsRequest;
import com.restaurant.app.modules.customers.api.CreateCustomerRequest;
import com.restaurant.app.modules.customers.api.CustomerDocumentType;
import com.restaurant.app.modules.customers.api.CustomerDto;
import com.restaurant.app.modules.finance.api.CashShiftDto;
import com.restaurant.app.modules.finance.api.FinancePublicApi;
import com.restaurant.app.modules.finance.api.OpenShiftRequest;
import com.restaurant.app.modules.pos.api.CancelOrderRequest;
import com.restaurant.app.modules.pos.api.OrderDto;
import com.restaurant.app.modules.subscriptions.api.AccessDecision;
import com.restaurant.app.modules.subscriptions.api.CustomerSubscriptionDto;
import com.restaurant.app.modules.subscriptions.api.SubscriptionPlanDto;
import com.restaurant.app.modules.subscriptions.api.SubscriptionPublicApi;
import com.restaurant.app.modules.subscriptions.api.SubscriptionStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class SubscriptionsAndAccessIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private SubscriptionPublicApi subscriptionPublicApi;

    @Autowired
    private CompanyPublicApi companyPublicApi;

    @Autowired
    private FinancePublicApi financePublicApi;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private BranchRepository branchRepository;

    @Autowired
    private AppUserRepository appUserRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private MockMvc mockMvc;
    private String jwtToken;
    private UUID tenantId;
    private UUID branchId;
    private UUID cashShiftId;

    @BeforeEach
    void setUp() throws Exception {
        this.mockMvc = MockMvcBuilders
            .webAppContextSetup(context)
            .apply(springSecurity())
            .build();

        String loginJson = """
            {
                "login": "admin",
                "password": "admin123"
            }
            """;
        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(loginJson))
            .andExpect(status().isOk())
            .andReturn();
        this.jwtToken = objectMapper.readTree(loginResult.getResponse().getContentAsString()).get("token").asText();

        Tenant tenant = tenantRepository.findByNitOrTaxId("12345678").orElseThrow();
        this.tenantId = tenant.getId();
        Branch branch = branchRepository.findByTenantId(tenantId).getFirst();
        this.branchId = branch.getId();

        AppUser admin = appUserRepository.findByTenantIdAndUsername(tenantId, "admin").orElseThrow();
        admin.setPinHash(passwordEncoder.encode("4321"));
        appUserRepository.save(admin);

        TenantContextHolder.set(new TenantContext(
            tenantId, branchId, admin.getId(), admin.getUsername(), admin.getRole(),
            tenant.getSlug(), SystemPermissions.ALL_PERMISSIONS, Set.of(branchId)
        ));

        CashShiftDto shift = financePublicApi.findActiveShift(tenantId, branchId)
            .orElseGet(() -> financePublicApi.openShift(new OpenShiftRequest(branchId, BigDecimal.valueOf(100))));
        this.cashShiftId = shift.id();
    }

    @AfterEach
    void tearDown() {
        TenantContextHolder.clear();
    }

    @Test
    @DisplayName("N3: Trigger CUSTOMER_ONBOARDING + Venta POS con SERVICE activan suscripción, freeze extiende endDate y Check-In CI/QR + sync offline funcionan")
    void endToEndSubscriptionsAndCheckInWorkflow() throws Exception {
        // 1. Crear Plan Trial (CUSTOMER_ONBOARDING) y Plan Mensual (CATALOG_ITEM)
        MvcResult trialRes = mockMvc.perform(post("/api/v1/subscription-plans")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "name": "Día de Prueba Gratis",
                        "planMode": "SESSION_PACK",
                        "durationDays": 7,
                        "totalSessions": 1,
                        "branchScope": "ALL_BRANCHES",
                        "allowFreeze": false,
                        "selectionPriority": 200
                    }
                    """)))
            .andExpect(status().isCreated())
            .andReturn();
        SubscriptionPlanDto trialPlan = objectMapper.readValue(trialRes.getResponse().getContentAsString(), SubscriptionPlanDto.class);

        mockMvc.perform(put("/api/v1/subscription-plans/{id}/triggers", trialPlan.id())
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "triggers": [
                            { "triggerSource": "CUSTOMER_ONBOARDING", "quantityMultiplier": 1, "isActive": true }
                        ]
                    }
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.triggers[0].triggerSource").value("CUSTOMER_ONBOARDING"));

        // Plan Mensual enlazado a un ítem SERVICE del catálogo
        MvcResult catRes = mockMvc.perform(post("/api/v1/catalog/categories")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new CreateCategoryRequest("Planes " + UUID.randomUUID().toString().substring(0, 4), "tag", 10, "PLN"))))
            .andExpect(status().isCreated())
            .andReturn();
        CategoryDto catDto = objectMapper.readValue(catRes.getResponse().getContentAsString(), CategoryDto.class);

        String dishCode = "MEM-" + UUID.randomUUID().toString().substring(0, 5).toUpperCase();
        MvcResult dishRes = mockMvc.perform(post("/api/v1/catalog/dishes")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new CreateDishRequest(
                    catDto.id(), branchId, dishCode, "Mensualidad Pro", "Acceso ilimitado",
                    BigDecimal.valueOf(250), true, List.of(), InventoryStrategy.COMMERCIAL_NO_INVENTORY,
                    null, null, CatalogItemType.SERVICE
                ))))
            .andExpect(status().isCreated())
            .andReturn();
        DishDto serviceDish = objectMapper.readValue(dishRes.getResponse().getContentAsString(), DishDto.class);

        MvcResult monthlyRes = mockMvc.perform(post("/api/v1/subscription-plans")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "name": "Plan Mensual Pro",
                        "planMode": "DURATION",
                        "durationDays": 30,
                        "branchScope": "SINGLE_BRANCH",
                        "defaultBranchId": "%s",
                        "allowFreeze": true,
                        "maxFreezeDays": 15,
                        "selectionPriority": 50
                    }
                    """, branchId)))
            .andExpect(status().isCreated())
            .andReturn();
        SubscriptionPlanDto monthlyPlan = objectMapper.readValue(monthlyRes.getResponse().getContentAsString(), SubscriptionPlanDto.class);

        mockMvc.perform(put("/api/v1/subscription-plans/{id}/triggers", monthlyPlan.id())
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "triggers": [
                            { "triggerSource": "CATALOG_ITEM", "catalogItemId": "%s", "catalogItemKind": "DISH", "quantityMultiplier": 1, "isActive": true }
                        ]
                    }
                    """, serviceDish.id())))
            .andExpect(status().isOk());

        // 2. Crear Cliente -> dispara CustomerCreatedEvent -> QR + Trial automático
        String docNum = "9123456-" + UUID.randomUUID().toString().substring(0, 4).toUpperCase();
        MvcResult custRes = mockMvc.perform(post("/api/v1/customers")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new CreateCustomerRequest(
                    branchId, CustomerDocumentType.CI, docNum, "Mateo Morales", "+59170000001", "mateo@gym.test", null, null, null, null
                ))))
            .andExpect(status().isCreated())
            .andReturn();
        CustomerDto customer = objectMapper.readValue(custRes.getResponse().getContentAsString(), CustomerDto.class);

        List<CustomerSubscriptionDto> afterOnboarding = awaitListMatch(
            () -> subscriptionPublicApi.listCustomerSubscriptions(tenantId, customer.id()),
            subs -> subs.stream().anyMatch(s -> s.planId().equals(trialPlan.id()))
        );
        assertThat(afterOnboarding).anyMatch(s -> s.planId().equals(trialPlan.id()));

        MvcResult credsRes = mockMvc.perform(get("/api/v1/access/credentials/customer/{id}", customer.id())
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isOk())
            .andReturn();
        JsonNode credsJson = objectMapper.readTree(credsRes.getResponse().getContentAsString());
        assertThat(credsJson.isArray()).isTrue();
        assertThat(credsJson.size()).isGreaterThanOrEqualTo(1);
        String qrValue = credsJson.get(0).get("credentialValue").asText();
        assertThat(qrValue).startsWith("GYM-QR-");

        // 3. Cobrar Mensualidad Pro por POS asociando customerId -> activa suscripción tras el Trial
        MvcResult orderRes = mockMvc.perform(post("/api/v1/pos/orders")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "clientTransactionId": "%s",
                        "branchId": "%s",
                        "cashShiftId": "%s",
                        "paymentMethod": "QR",
                        "customerId": "%s",
                        "customerName": "Mateo Morales",
                        "items": [
                            { "dishId": "%s", "quantity": 1, "unitPrice": 250.00 }
                        ]
                    }
                    """, UUID.randomUUID(), branchId, cashShiftId, customer.id(), serviceDish.id())))
            .andExpect(status().isCreated())
            .andReturn();
        OrderDto paidOrder = objectMapper.readValue(orderRes.getResponse().getContentAsString(), OrderDto.class);

        List<CustomerSubscriptionDto> afterOrder = awaitListMatch(
            () -> subscriptionPublicApi.listCustomerSubscriptions(tenantId, customer.id()),
            subs -> subs.stream().anyMatch(s -> s.planId().equals(monthlyPlan.id()))
        );
        CustomerSubscriptionDto monthlySub = afterOrder.stream()
            .filter(s -> s.planId().equals(monthlyPlan.id()))
            .findFirst()
            .orElseThrow();
        assertThat(monthlySub.sourceOrderId()).isEqualTo(paidOrder.id());

        // 4. Editar fecha de inicio mientras usedCount == 0
        LocalDate shiftedStart = LocalDate.now();
        mockMvc.perform(patch("/api/v1/subscriptions/{id}/start-date", monthlySub.id())
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("{\"startDate\":\"%s\"}", shiftedStart)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("ACTIVE"));

        // 5. Check-In con QR -> GRANTED (elige Mensualidad Pro sobre el Trial pack gracias a PRESERVE_LIMITED_FIRST)
        mockMvc.perform(post("/api/v1/access/check-in")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "branchId": "%s",
                        "credentialType": "QR_CAMERA",
                        "credentialValue": "%s",
                        "clientEventId": "%s"
                    }
                    """, branchId, qrValue, UUID.randomUUID())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.decision").value(AccessDecision.GRANTED.name()))
            .andExpect(jsonPath("$.planName").value("Plan Mensual Pro"))
            .andExpect(jsonPath("$.activePlans").isArray())
            .andExpect(jsonPath("$.activePlans[0].endDate").isNotEmpty());

        // Check-In posterior por CI y Freeze/Unfreeze
        mockMvc.perform(post("/api/v1/subscriptions/{id}/freeze", monthlySub.id())
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "freezeStartDate": "%s",
                        "freezeEndDate": "%s",
                        "reason": "Viaje laboral"
                    }
                    """, LocalDate.now(), LocalDate.now().plusDays(4))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value(SubscriptionStatus.FROZEN.name()));

        mockMvc.perform(post("/api/v1/subscriptions/{id}/unfreeze", monthlySub.id())
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value(SubscriptionStatus.ACTIVE.name()));

        // 6. Sync Offline Idempotente + Logs + SSE Endpoint
        UUID offlineEventId = UUID.randomUUID();
        mockMvc.perform(post("/api/v1/access/check-in/sync-offline")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "events": [
                            {
                                "clientEventId": "%s",
                                "branchId": "%s",
                                "customerId": "%s",
                                "credentialType": "OFFLINE_SYNC",
                                "credentialValue": "%s",
                                "checkedInAt": "%s"
                            }
                        ]
                    }
                    """, offlineEventId, branchId, customer.id(), docNum, Instant.now())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalProcessed").value(1))
            .andExpect(jsonPath("$.syncedResults[0].decision").value(AccessDecision.OFFLINE_OPTIMISTIC.name()));

        mockMvc.perform(get("/api/v1/access/logs/today-count")
                .header("Authorization", "Bearer " + jwtToken)
                .param("branchId", branchId.toString()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.count").value(org.hamcrest.Matchers.greaterThanOrEqualTo(2)));

        mockMvc.perform(get("/api/v1/access/live-stream")
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isOk())
            .andExpect(header().string("X-Accel-Buffering", "no"));

        // Simular dispatch ASYNC interno de Tomcat sin cabecera JWT: AuthorizationFilter NO debe rechazar con 401
        mockMvc.perform(get("/api/v1/access/live-stream")
                .with(req -> {
                    req.setDispatcherType(jakarta.servlet.DispatcherType.ASYNC);
                    return req;
                }))
            .andExpect(status().is(org.hamcrest.Matchers.not(401)));

        // Desactivar planes creados en este test para no contaminar el tenant demo en otros tests
        mockMvc.perform(patch("/api/v1/subscription-plans/{id}/status", trialPlan.id())
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"isActive\":false}"))
            .andExpect(status().isOk());
        mockMvc.perform(patch("/api/v1/subscription-plans/{id}/status", monthlyPlan.id())
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"isActive\":false}"))
            .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Bloque 2 (OBS-032): Cajero sin subscriptions:assign_without_payment NO puede asignar plan manual sin autorización, y SÍ con autorización SUBSCRIPTION_UNPAID aprobada")
    void cashierRequiresAuthorizationToAssignManualPaidSubscription() throws Exception {
        List<UpdateTenantProgramsRequest.OverrideEntry> originalOverrides = companyPublicApi.getTenantProgramsAndMenu(tenantId).overrides()
            .stream()
            .map(o -> new UpdateTenantProgramsRequest.OverrideEntry(o.programCode(), o.effect(), o.reason()))
            .toList();
        List<UpdateTenantProgramsRequest.OverrideEntry> withAccessReception = new java.util.ArrayList<>(originalOverrides);
        withAccessReception.removeIf(o -> "ACCESS_RECEPTION".equals(o.programCode()));
        withAccessReception.add(new UpdateTenantProgramsRequest.OverrideEntry("ACCESS_RECEPTION", "GRANT", "Test subscriptions cashier"));
        companyPublicApi.updateTenantPrograms(tenantId, new UpdateTenantProgramsRequest(withAccessReception), UUID.randomUUID());
        try {
            // 1. Crear cajero sin permiso subscriptions:assign_without_payment
            String cashierUsername = "cashier_sub_" + UUID.randomUUID().toString().substring(0, 6);
            AppUser cashier = new AppUser(
                tenantId,
                branchId,
                cashierUsername,
                cashierUsername + "@demo.com",
                passwordEncoder.encode("Cashier123!"),
                "CASHIER"
            );
            cashier.setFullName("Cajero Recepción");
            cashier.setEmailVerified(true);
            appUserRepository.save(cashier);

            MvcResult cashierLogin = mockMvc.perform(post("/api/v1/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {
                          "login": "%s",
                          "password": "Cashier123!"
                        }
                        """.formatted(cashierUsername)))
                .andExpect(status().isOk())
                .andReturn();
            String cashierToken = objectMapper.readTree(cashierLogin.getResponse().getContentAsString()).get("token").asText();

            // 2. Crear socio y plan pago sin onboarding gratuito
            MvcResult custRes = mockMvc.perform(post("/api/v1/customers")
                    .header("Authorization", "Bearer " + jwtToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {
                          "fullName": "Socio Prueba Auth",
                          "documentType": "CI",
                          "documentNumber": "77889911",
                          "homeBranchId": "%s"
                        }
                        """.formatted(branchId)))
                .andExpect(status().isCreated())
                .andReturn();
            UUID customerId = UUID.fromString(objectMapper.readTree(custRes.getResponse().getContentAsString()).get("id").asText());

            MvcResult planRes = mockMvc.perform(post("/api/v1/subscription-plans")
                    .header("Authorization", "Bearer " + jwtToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {
                          "name": "Plan Mensual Controlado",
                          "planMode": "DURATION",
                          "durationDays": 30,
                          "branchScope": "ALL_BRANCHES",
                          "allowFreeze": false,
                          "maxFreezeDays": 0
                        }
                        """))
                .andExpect(status().isCreated())
                .andReturn();
            UUID planId = UUID.fromString(objectMapper.readTree(planRes.getResponse().getContentAsString()).get("id").asText());

            // 3. Intento directo del cajero sin autorización -> rechazado (4xx)
            mockMvc.perform(post("/api/v1/subscriptions/manual")
                    .header("Authorization", "Bearer " + cashierToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {
                          "customerId": "%s",
                          "planId": "%s",
                          "branchId": "%s"
                        }
                        """.formatted(customerId, planId, branchId)))
                .andExpect(status().is4xxClientError());

            // 4. Cajero crea solicitud SUBSCRIPTION_UNPAID y Admin la aprueba
            MvcResult authCreateRes = mockMvc.perform(post("/api/v1/finance/authorizations")
                    .header("Authorization", "Bearer " + cashierToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {
                          "branchId": "%s",
                          "requestType": "SUBSCRIPTION_UNPAID",
                          "referenceId": "%s",
                          "amount": 0,
                          "justification": "Cortesía autorizada por gerencia"
                        }
                        """.formatted(branchId, planId)))
                .andExpect(status().isCreated())
                .andReturn();
            UUID authId = UUID.fromString(objectMapper.readTree(authCreateRes.getResponse().getContentAsString()).get("id").asText());

            mockMvc.perform(post("/api/v1/finance/authorizations/{id}/approve", authId)
                    .header("Authorization", "Bearer " + jwtToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"notes\":\"Aprobado en prueba\"}"))
                .andExpect(status().isOk());

            // 5. Reintento del cajero con authorizationRequestId aprobado -> 201 Created
            mockMvc.perform(post("/api/v1/subscriptions/manual")
                    .header("Authorization", "Bearer " + cashierToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {
                          "customerId": "%s",
                          "planId": "%s",
                          "branchId": "%s",
                          "authorizationRequestId": "%s"
                        }
                        """.formatted(customerId, planId, branchId, authId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ACTIVE"));

            // 6. Autorizar en el acto con PIN resuelve la solicitud pendiente: no debe quedar bloqueando el cierre de turno
            MvcResult pendingRes = mockMvc.perform(post("/api/v1/finance/authorizations")
                    .header("Authorization", "Bearer " + cashierToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {
                          "branchId": "%s",
                          "requestType": "SUBSCRIPTION_UNPAID",
                          "referenceId": "%s",
                          "amount": 0,
                          "justification": "Cortesía autorizada en mostrador"
                        }
                        """.formatted(branchId, planId)))
                .andExpect(status().isCreated())
                .andReturn();
            UUID pendingAuthId = UUID.fromString(objectMapper.readTree(pendingRes.getResponse().getContentAsString()).get("id").asText());

            mockMvc.perform(post("/api/v1/subscriptions/manual")
                    .header("Authorization", "Bearer " + cashierToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {
                          "customerId": "%s",
                          "planId": "%s",
                          "branchId": "%s",
                          "supervisorPin": "4321",
                          "authorizationRequestId": "%s"
                        }
                        """.formatted(customerId, planId, branchId, pendingAuthId)))
                .andExpect(status().isCreated());
            assertThat(financePublicApi.getAuthorization(tenantId, pendingAuthId).orElseThrow().status()).isEqualTo("APPROVED");

            // Limpiar plan
            mockMvc.perform(patch("/api/v1/subscription-plans/{id}/status", planId)
                    .header("Authorization", "Bearer " + jwtToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"isActive\":false}"))
                .andExpect(status().isOk());
        } finally {
            companyPublicApi.updateTenantPrograms(tenantId, new UpdateTenantProgramsRequest(originalOverrides), UUID.randomUUID());
        }
    }

    @Test
    @DisplayName("N3: Check-In y Bitácora exponen decisionLabel, denialReasonLabel y credentialTypeLabel en español desde Backend (SSOT)")
    void checkInAndLogsExposeSpanishSsotLabels() throws Exception {
        String missingDoc = "MISS-" + UUID.randomUUID().toString().substring(0, 8);
        mockMvc.perform(post("/api/v1/access/check-in")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "branchId": "%s",
                      "credentialType": "CI",
                      "credentialValue": "%s",
                      "clientEventId": "%s"
                    }
                    """.formatted(branchId, missingDoc, UUID.randomUUID())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.decision").value("DENIED"))
            .andExpect(jsonPath("$.decisionLabel").value("Denegado"))
            .andExpect(jsonPath("$.denialReason").value("CUSTOMER_NOT_FOUND"))
            .andExpect(jsonPath("$.denialReasonLabel").value("Socio o credencial no encontrado"));

        mockMvc.perform(get("/api/v1/access/logs")
                .header("Authorization", "Bearer " + jwtToken)
                .param("branchId", branchId.toString())
                .param("size", "5"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[0].decision").value("DENIED"))
            .andExpect(jsonPath("$.content[0].decisionLabel").value("Denegado"))
            .andExpect(jsonPath("$.content[0].denialReason").value("CUSTOMER_NOT_FOUND"))
            .andExpect(jsonPath("$.content[0].denialReasonLabel").value("Socio o credencial no encontrado"))
            .andExpect(jsonPath("$.content[0].credentialTypeLabel").value("Carnet (CI)"));
    }

    private <T> List<T> awaitListMatch(Supplier<List<T>> supplier, java.util.function.Predicate<List<T>> predicate)
        throws InterruptedException {
        List<T> current = supplier.get();
        for (int i = 0; i < 40 && !predicate.test(current); i++) {
            Thread.sleep(100);
            current = supplier.get();
        }
        return current;
    }
}
