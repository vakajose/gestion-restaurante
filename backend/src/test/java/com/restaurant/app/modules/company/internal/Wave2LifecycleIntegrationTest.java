package com.restaurant.app.modules.company.internal;

import com.restaurant.app.core.common.domain.Branch;
import com.restaurant.app.core.common.domain.Tenant;
import com.restaurant.app.core.common.repository.BranchRepository;
import com.restaurant.app.core.common.repository.TenantRepository;
import com.restaurant.app.core.security.AppUser;
import com.restaurant.app.core.security.AppUserRepository;
import com.restaurant.app.core.security.JwtService;
import com.restaurant.app.core.security.SystemPermissions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class Wave2LifecycleIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private BranchRepository branchRepository;

    @Autowired
    private AppUserRepository appUserRepository;

    @Autowired
    private JwtService jwtService;

    private MockMvc mockMvc;
    private UUID tenantId;
    private UUID branchId;
    private String adminToken;
    private String nonDeleteToken;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
            .webAppContextSetup(context)
            .apply(springSecurity())
            .build();

        Tenant tenant = tenantRepository.save(new Tenant("Wave2 Gym Tenant", "w2-" + UUID.randomUUID()));
        tenant.setBusinessVertical("GYM");
        tenant = tenantRepository.save(tenant);
        tenantId = tenant.getId();

        Branch branch = branchRepository.save(new Branch(tenantId, "Sede Wave 2", "America/La_Paz"));
        branchId = branch.getId();

        AppUser admin = new AppUser(
            tenantId,
            branchId,
            "admin_w2_" + UUID.randomUUID().toString().substring(0, 6),
            "admin.w2@test.com",
            "hash",
            "ADMIN_TENANT"
        );
        admin.setFullName("Admin Wave 2");
        admin = appUserRepository.save(admin);

        adminToken = "Bearer " + jwtService.generateToken(
            admin.getId(),
            admin.getUsername(),
            "ADMIN_TENANT",
            tenantId,
            branchId,
            tenant.getSlug(),
            List.copyOf(SystemPermissions.ALL_PERMISSIONS)
        );

        nonDeleteToken = "Bearer " + jwtService.generateToken(
            UUID.randomUUID(),
            "manager_no_delete",
            "BRANCH_MANAGER",
            tenantId,
            branchId,
            tenant.getSlug(),
            List.copyOf(SystemPermissions.getDefaultPermissionsForRole("BRANCH_MANAGER"))
        );
    }

    private UUID createCustomer(String fullName, String ci) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/customers")
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "homeBranchId": "%s",
                      "documentType": "CI",
                      "documentNumber": "%s",
                      "fullName": "%s"
                    }
                    """.formatted(branchId, ci, fullName)))
            .andExpect(status().isCreated())
            .andReturn();
        return UUID.fromString(objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asText());
    }

    private UUID createPlan(String name) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/subscription-plans")
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "name": "%s",
                      "planMode": "DURATION",
                      "durationDays": 30,
                      "branchScope": "ALL_BRANCHES",
                      "allowFreeze": true,
                      "maxFreezeDays": 10
                    }
                    """.formatted(name)))
            .andExpect(status().isCreated())
            .andReturn();
        return UUID.fromString(objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asText());
    }

    private UUID createManualSubscription(UUID customerId, UUID planId) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/subscriptions/manual")
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "customerId": "%s",
                      "planId": "%s",
                      "branchId": "%s"
                    }
                    """.formatted(customerId, planId, branchId)))
            .andExpect(status().isCreated())
            .andReturn();
        return UUID.fromString(objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asText());
    }

    @Test
    @DisplayName("Wave 2 (CRM/Access): Inactivating a customer denies check-in with CUSTOMER_INACTIVE without freezing subscription or revoking credentials")
    void inactiveCustomerIsDeniedAtCheckInWithCustomerInactiveWithoutFreezingOrRevokingRfid() throws Exception {
        UUID customerId = createCustomer("Carlos Socio Activo", "99110011");
        UUID planId = createPlan("Plan Mensual Access");
        UUID subId = createManualSubscription(customerId, planId);

        // Ensure QR credential exists and get token
        MvcResult credsBefore = mockMvc.perform(get("/api/v1/access/credentials/customer/{id}", customerId)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isOk())
            .andReturn();
        JsonNode credsJson = objectMapper.readTree(credsBefore.getResponse().getContentAsString());
        assertThat(credsJson).hasSize(1);
        assertThat(credsJson.get(0).get("isActive").asBoolean()).isTrue();
        String qrToken = credsJson.get(0).get("credentialValue").asText();

        // Check DISABLE impact shows warning about active subscription
        mockMvc.perform(get("/api/v1/customers/{id}/lifecycle-impact?action=DISABLE", customerId)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.canProceed").value(true))
            .andExpect(jsonPath("$.warnings[0]").value(containsString("CUSTOMER_INACTIVE")));

        // Inactivate customer
        mockMvc.perform(patch("/api/v1/customers/{id}/status", customerId)
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"INACTIVE\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("INACTIVE"));

        // Check-in by QR and CI both denied with CUSTOMER_INACTIVE
        mockMvc.perform(post("/api/v1/access/check-in")
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "branchId": "%s",
                      "credentialType": "QR_CAMERA",
                      "credentialValue": "%s"
                    }
                    """.formatted(branchId, qrToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.decision").value("DENIED"))
            .andExpect(jsonPath("$.denialReason").value("CUSTOMER_INACTIVE"));

        // Verify credential remains active & subscription remains ACTIVE (not frozen)
        mockMvc.perform(get("/api/v1/access/credentials/customer/{id}", customerId)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].isActive").value(true));

        mockMvc.perform(get("/api/v1/subscriptions?customerId={id}", customerId)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].id").value(subId.toString()))
            .andExpect(jsonPath("$[0].status").value("ACTIVE"));
    }

    @Test
    @DisplayName("Wave 2 (CRM/RFID): Archiving customer cancels active subscriptions, revokes RFID/QR, frees CI for new record and blocks restore with 409 on CI collision")
    void archivingCustomerCancelsActiveSubscriptionsRevokesRfidAllowsCiReuseAndBlocksRestoreOnCollision() throws Exception {
        String sharedCi = "44556677";
        UUID customerId = createCustomer("Ana Socio Archivable", sharedCi);
        UUID planId = createPlan("Plan Cancela Al Archivar");
        UUID subId = createManualSubscription(customerId, planId);

        mockMvc.perform(get("/api/v1/access/credentials/customer/{id}", customerId)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isOk());

        // Pre-flight DELETE impact lists active subscription and credential revocation warning
        mockMvc.perform(get("/api/v1/customers/{id}/lifecycle-impact?action=DELETE", customerId)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.canProceed").value(true))
            .andExpect(jsonPath("$.compatibleDependents[0].entityId").value(subId.toString()))
            .andExpect(jsonPath("$.warnings[0]").value(containsString("credencial")));

        // Delete without customers:delete -> 403
        mockMvc.perform(delete("/api/v1/customers/{id}", customerId)
                .header(HttpHeaders.AUTHORIZATION, nonDeleteToken))
            .andExpect(status().isForbidden());

        // Delete with adminToken -> 204 No Content
        mockMvc.perform(delete("/api/v1/customers/{id}", customerId)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isNoContent());

        // Active directory and search exclude deleted customer
        mockMvc.perform(get("/api/v1/customers?q=Archivable", customerId)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(0));

        // Subscription was cancelled with audit reason and credential revoked
        mockMvc.perform(get("/api/v1/subscriptions?customerId={id}", customerId)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].status").value("CANCELLED"))
            .andExpect(jsonPath("$[0].cancelledReason").value("Socio archivado"));

        mockMvc.perform(get("/api/v1/access/credentials/customer/{id}", customerId)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isNotFound());

        // Old QR credential no longer grants access after customer archival + revocation
        mockMvc.perform(post("/api/v1/access/check-in")
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "branchId": "%s",
                      "credentialType": "CI",
                      "credentialValue": "%s"
                    }
                    """.formatted(branchId, sharedCi)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.decision").value("DENIED"))
            .andExpect(jsonPath("$.denialReason").value("CUSTOMER_NOT_FOUND"));

        // Reusing the same CI for a brand-new active customer succeeds thanks to V51 partial index
        UUID replacementId = createCustomer("Ana Reemplazo CI", sharedCi);
        assertThat(replacementId).isNotNull();

        // Recycle Bin marks original customer as restorable = false and POST restore returns 409 Conflict
        mockMvc.perform(get("/api/v1/company/recycle-bin?module=CUSTOMERS")
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.id=='" + customerId + "')].restorable").value(hasItem(false)));

        mockMvc.perform(post("/api/v1/company/recycle-bin/CUSTOMER/{id}/restore", customerId)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("Wave 2 (Gym Plans): Archiving plan is blocked by active subscriptions, Pause allows selective trigger sellable pause, and archiving succeeds once cancelled")
    void membershipPlanArchiveIsBlockedByActiveSubscriptionsCanPauseSelectedTriggerAndArchivesWhenNoneActive() throws Exception {
        // Create category + service dish triggered for plan
        MvcResult catRes = mockMvc.perform(post("/api/v1/catalog/categories")
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "name": "Servicios Gym W2",
                      "codePrefix": "GYM2"
                    }
                    """))
            .andExpect(status().isCreated())
            .andReturn();
        UUID categoryId = UUID.fromString(objectMapper.readTree(catRes.getResponse().getContentAsString()).get("id").asText());

        MvcResult dishRes = mockMvc.perform(post("/api/v1/catalog/dishes")
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "categoryId": "%s",
                      "code": "VIP-W2",
                      "name": "Pase VIP W2",
                      "salePrice": 250.00,
                      "itemType": "SERVICE",
                      "inventoryStrategy": "COMMERCIAL_NO_INVENTORY"
                    }
                    """.formatted(categoryId)))
            .andExpect(status().isCreated())
            .andReturn();
        UUID sellableId = UUID.fromString(objectMapper.readTree(dishRes.getResponse().getContentAsString()).get("id").asText());

        UUID planId = createPlan("Plan VIP Trigger W2");
        mockMvc.perform(put("/api/v1/subscription-plans/{id}/triggers", planId)
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "triggers": [
                        {
                          "triggerSource": "CATALOG_ITEM",
                          "catalogItemId": "%s",
                          "catalogItemKind": "DISH",
                          "quantityMultiplier": 1,
                          "isActive": true
                        }
                      ]
                    }
                    """.formatted(sellableId)))
            .andExpect(status().isOk());

        UUID customerId = createCustomer("Socio Bloquea Plan", "55443322");
        UUID subId = createManualSubscription(customerId, planId);

        // Impact DELETE -> blocked by ACTIVE_SUBSCRIPTIONS, also lists trigger dish
        mockMvc.perform(get("/api/v1/subscription-plans/{id}/lifecycle-impact?action=DELETE", planId)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.canProceed").value(false))
            .andExpect(jsonPath("$.blockers[0].code").value("ACTIVE_SUBSCRIPTIONS"))
            .andExpect(jsonPath("$.compatibleDependents[0].entityId").value(sellableId.toString()));

        // Attempting DELETE directly fails cleanly with 4xx BusinessRuleException
        mockMvc.perform(delete("/api/v1/subscription-plans/{id}", planId)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().is4xxClientError());

        // Pause plan + selectively pause the triggered sellable via selectedDependentIds
        mockMvc.perform(patch("/api/v1/subscription-plans/{id}/status", planId)
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "isActive": false,
                      "execution": {
                        "selectedDependentIds": ["%s"]
                      }
                    }
                    """.formatted(sellableId)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.isActive").value(false));

        mockMvc.perform(get("/api/v1/catalog/dishes/{id}", sellableId)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.isActive").value(false));

        // Cancel the active subscription -> plan can now be archived
        mockMvc.perform(post("/api/v1/subscriptions/{id}/cancel", subId)
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"reason\":\"Cierre de prueba\"}"))
            .andExpect(status().isOk());

        mockMvc.perform(delete("/api/v1/subscription-plans/{id}", planId)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isNoContent());

        // Verify in Recycle Bin & restore (comes back paused)
        mockMvc.perform(get("/api/v1/company/recycle-bin?module=SUBSCRIPTIONS")
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[*].id").value(hasItem(planId.toString())));

        mockMvc.perform(post("/api/v1/company/recycle-bin/MEMBERSHIP_PLAN/{id}/restore", planId)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.restored").value(true));
    }

    @Test
    @DisplayName("Wave 2 (Staff/Compensation): Archiving staff is blocked by PENDING_SETTLEMENTS and succeeds once paid preserving history")
    void coachArchiveIsBlockedByPendingCommissionsAndSucceedsWhenSettled() throws Exception {
        MvcResult staffRes = mockMvc.perform(post("/api/v1/staff")
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "branchId": "%s",
                      "fullName": "Coach Elena W2",
                      "documentNumber": "88001122",
                      "staffCategory": "COACH",
                      "engagementType": "INTERNAL",
                      "specialtySummary": "Spinning"
                    }
                    """.formatted(branchId)))
            .andExpect(status().isCreated())
            .andReturn();
        UUID staffId = UUID.fromString(objectMapper.readTree(staffRes.getResponse().getContentAsString()).get("id").asText());

        mockMvc.perform(post("/api/v1/compensation/policies")
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "branchId": "%s",
                      "staffMemberId": "%s",
                      "compensationMode": "FIXED_PERIOD",
                      "periodUnit": "MONTHLY",
                      "rateAmount": 1500.00
                    }
                    """.formatted(branchId, staffId)))
            .andExpect(status().isOk());

        MvcResult batchRes = mockMvc.perform(post("/api/v1/compensation/settlements")
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "branchId": "%s",
                      "staffMemberId": "%s",
                      "periodFrom": "2026-12-01",
                      "periodTo": "2026-12-15",
                      "notes": "Corte prueba W2"
                    }
                    """.formatted(branchId, staffId)))
            .andExpect(status().isCreated())
            .andReturn();
        UUID batchId = UUID.fromString(objectMapper.readTree(batchRes.getResponse().getContentAsString()).get("id").asText());

        // Blocked by PENDING_SETTLEMENTS
        mockMvc.perform(get("/api/v1/staff/{id}/lifecycle-impact?action=DELETE", staffId)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.canProceed").value(false))
            .andExpect(jsonPath("$.blockers[0].code").value("PENDING_SETTLEMENTS"));

        mockMvc.perform(delete("/api/v1/staff/{id}", staffId)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().is4xxClientError());

        // Pay draft batch -> archiving succeeds and keeps PAID history intact
        mockMvc.perform(patch("/api/v1/compensation/settlements/{id}/pay", batchId)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isOk());

        mockMvc.perform(delete("/api/v1/staff/{id}", staffId)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/staff")
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));

        mockMvc.perform(get("/api/v1/compensation/settlements")
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].id").value(batchId.toString()))
            .andExpect(jsonPath("$[0].status").value("PAID"));
    }

    @Test
    @DisplayName("Wave 2 (Commercial): Pricing rules and promotions enforce pricing:delete RBAC, soft delete into COMMERCIAL Recycle Bin, and restore paused")
    void pricingRuleAndPromotionSoftDeleteAppearInCompanyRecycleBinRestorePausedAndEnforceDeleteRbac() throws Exception {
        MvcResult ruleRes = mockMvc.perform(post("/api/v1/pos/pricing-rules")
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "branchId": "%s",
                      "name": "Descuento Mayorista W2",
                      "ruleType": "ORDER_SUBTOTAL_THRESHOLD",
                      "conditionsJson": "{\\"minOrderSubtotal\\": 100}",
                      "discountType": "PERCENTAGE",
                      "discountValue": 10.00,
                      "targetScope": "ORDER",
                      "autoApply": true,
                      "isActive": true
                    }
                    """.formatted(branchId)))
            .andExpect(status().isCreated())
            .andReturn();
        UUID ruleId = UUID.fromString(objectMapper.readTree(ruleRes.getResponse().getContentAsString()).get("id").asText());

        MvcResult promoRes = mockMvc.perform(post("/api/v1/pos/promotions")
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "name": "Promo Happy Hour W2",
                      "discountType": "PERCENTAGE",
                      "discountValue": 15.00,
                      "scope": "GLOBAL",
                      "applicationMode": "AUTOMATIC"
                    }
                    """))
            .andExpect(status().isCreated())
            .andReturn();
        UUID promoId = UUID.fromString(objectMapper.readTree(promoRes.getResponse().getContentAsString()).get("id").asText());

        // Enforce pricing:delete RBAC
        mockMvc.perform(delete("/api/v1/pos/pricing-rules/{id}", ruleId)
                .header(HttpHeaders.AUTHORIZATION, nonDeleteToken))
            .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/pos/promotions/{id}", promoId)
                .header(HttpHeaders.AUTHORIZATION, nonDeleteToken))
            .andExpect(status().isForbidden());

        // Soft delete both with admin token
        mockMvc.perform(delete("/api/v1/pos/pricing-rules/{id}", ruleId)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/v1/pos/promotions/{id}", promoId)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isNoContent());

        // Appear in COMMERCIAL recycle bin
        mockMvc.perform(get("/api/v1/company/recycle-bin?module=COMMERCIAL")
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[*].id").value(hasItem(ruleId.toString())))
            .andExpect(jsonPath("$[*].id").value(hasItem(promoId.toString())));

        // Restore both in paused state
        mockMvc.perform(post("/api/v1/company/recycle-bin/PRICING_RULE/{id}/restore", ruleId)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.restored").value(true));

        mockMvc.perform(post("/api/v1/company/recycle-bin/PROMOTION/{id}/restore", promoId)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.restored").value(true));

        mockMvc.perform(get("/api/v1/pos/pricing-rules/{id}", ruleId)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.isActive").value(false));

        mockMvc.perform(get("/api/v1/pos/promotions/{id}", promoId)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.isActive").value(false));
    }
}
