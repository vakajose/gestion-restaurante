package com.restaurant.app;

import com.restaurant.app.core.common.domain.Branch;
import com.restaurant.app.core.common.domain.Tenant;
import com.restaurant.app.core.common.repository.BranchRepository;
import com.restaurant.app.core.common.repository.TenantRepository;
import com.restaurant.app.core.security.AppUser;
import com.restaurant.app.core.security.AppUserRepository;
import com.restaurant.app.core.security.JwtService;
import com.restaurant.app.core.security.Role;
import com.restaurant.app.core.security.RoleRepository;
import com.restaurant.app.core.security.SystemPermissions;
import com.restaurant.app.core.security.api.UserPublicApi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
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
class Wave3LifecycleIntegrationTest {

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
    private RoleRepository roleRepository;

    @Autowired
    private UserPublicApi userPublicApi;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private MockMvc mockMvc;
    private UUID tenantId;
    private String tenantSlug;
    private UUID branchId;
    private UUID adminId;
    private String adminToken;
    private String nonDeleteToken;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
            .webAppContextSetup(context)
            .apply(springSecurity())
            .build();

        Tenant tenant = tenantRepository.save(new Tenant("Wave3 Lifecycle Tenant", "w3-" + UUID.randomUUID()));
        tenant.setBusinessVertical("GYM");
        tenant = tenantRepository.save(tenant);
        tenantId = tenant.getId();
        tenantSlug = tenant.getSlug();

        Branch branch = branchRepository.save(new Branch(tenantId, "Sede Principal W3", "America/La_Paz"));
        branchId = branch.getId();

        userPublicApi.seedDefaultRolesForTenant(tenantId, "GYM");

        AppUser admin = new AppUser(
            tenantId,
            branchId,
            "admin_w3_" + UUID.randomUUID().toString().substring(0, 6),
            "admin.w3@test.com",
            passwordEncoder.encode("Secret123!"),
            "ADMIN_TENANT"
        );
        admin.setFullName("Admin Wave 3");
        admin = appUserRepository.save(admin);
        adminId = admin.getId();

        adminToken = "Bearer " + jwtService.generateToken(
            admin.getId(),
            admin.getUsername(),
            "ADMIN_TENANT",
            tenantId,
            branchId,
            tenantSlug,
            List.copyOf(SystemPermissions.ALL_PERMISSIONS)
        );

        nonDeleteToken = "Bearer " + jwtService.generateToken(
            UUID.randomUUID(),
            "manager_w3_no_delete",
            "BRANCH_MANAGER",
            tenantId,
            branchId,
            tenantSlug,
            List.copyOf(SystemPermissions.getDefaultPermissionsForRole("BRANCH_MANAGER"))
        );
    }

    @Test
    @DisplayName("Wave 3 (Branches): Disable-only audit blocks last active branch and open cash shifts, then succeeds with user audit warnings when closed")
    void branchDisableAuditBlocksLastActiveAndOpenShiftThenSucceedsWithWarnings() throws Exception {
        // Only 1 active branch -> LAST_ACTIVE_BRANCH blocker
        mockMvc.perform(get("/api/v1/branches/{id}/lifecycle-impact", branchId)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.canProceed").value(false))
            .andExpect(jsonPath("$.blockers[0].code").value("LAST_ACTIVE_BRANCH"));

        mockMvc.perform(patch("/api/v1/branches/{id}/status", branchId)
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"isActive\":false}"))
            .andExpect(status().isUnprocessableEntity());

        // Create second branch
        MvcResult branchRes = mockMvc.perform(post("/api/v1/branches")
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "name": "Sede Norte W3",
                      "address": "Av. Banzer 400",
                      "currency": "BOB",
                      "timezone": "America/La_Paz"
                    }
                    """))
            .andExpect(status().isCreated())
            .andReturn();
        UUID secondBranchId = UUID.fromString(objectMapper.readTree(branchRes.getResponse().getContentAsString()).get("id").asText());

        // Open a cash shift on second branch -> blocks disable with OPEN_CASH_SHIFT
        MvcResult shiftRes = mockMvc.perform(post("/api/v1/finance/shifts/open")
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "branchId": "%s",
                      "initialCash": 100.00
                    }
                    """.formatted(secondBranchId)))
            .andExpect(status().isCreated())
            .andReturn();
        JsonNode shiftJson = objectMapper.readTree(shiftRes.getResponse().getContentAsString());
        UUID shiftId = UUID.fromString(shiftJson.get("id").asText());
        UUID serviceSessionId = shiftJson.hasNonNull("serviceSessionId")
            ? UUID.fromString(shiftJson.get("serviceSessionId").asText())
            : null;

        mockMvc.perform(get("/api/v1/branches/{id}/lifecycle-impact", secondBranchId)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.canProceed").value(false))
            .andExpect(jsonPath("$.blockers[*].code").value(hasItem("OPEN_CASH_SHIFT")))
            .andExpect(jsonPath("$.blockers[*].code").value(hasItem("OPEN_SERVICE_SESSION")));

        mockMvc.perform(patch("/api/v1/branches/{id}/status", secondBranchId)
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"isActive\":false}"))
            .andExpect(status().isUnprocessableEntity());

        // Close cash shift and open service session, assign a user to secondBranchId -> impact allows disable with assigned-user warning
        mockMvc.perform(post("/api/v1/finance/shifts/{id}/closing", shiftId)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/finance/shifts/{id}/close", shiftId)
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "actualCash": 100.00,
                      "notes": "Cierre previo a deshabilitar sede"
                    }
                    """))
            .andExpect(status().isOk());

        if (serviceSessionId != null) {
            mockMvc.perform(get("/api/v1/branches/{id}/lifecycle-impact", secondBranchId)
                    .header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canProceed").value(false))
                .andExpect(jsonPath("$.blockers[*].code").value(hasItem("OPEN_SERVICE_SESSION")));

            mockMvc.perform(post("/api/v1/finance/service-sessions/{id}/close", serviceSessionId)
                    .header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isOk());
        }

        mockMvc.perform(post("/api/v1/users")
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "username": "cajero_norte_w3",
                      "fullName": "Cajero Norte",
                      "email": "cajeronorte.w3@test.com",
                      "password": "Password123!",
                      "role": "CASHIER",
                      "branchId": "%s",
                      "mustChangePassword": false
                    }
                    """.formatted(secondBranchId)))
            .andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/branches/{id}/lifecycle-impact", secondBranchId)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.canProceed").value(true))
            .andExpect(jsonPath("$.warnings[0]").value(containsString("Cajero Norte")));

        mockMvc.perform(patch("/api/v1/branches/{id}/status", secondBranchId)
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"isActive\":false}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.isActive").value(false));
    }

    @Test
    @DisplayName("Wave 3 (Users): Blocks self-op, last admin and open shift; archive revokes session, frees username/email, and handles 409 collision & paused restore")
    void userLifecycleBlocksSelfLastAdminOpenShiftAndArchiveHandlesSessionsAndCollision() throws Exception {
        // 1. Self operation + Last active ADMIN_TENANT blockers on adminId
        mockMvc.perform(get("/api/v1/users/{id}/lifecycle-impact?action=DELETE", adminId)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.canProceed").value(false))
            .andExpect(jsonPath("$.blockers[*].code").value(hasItem("SELF_OPERATION")))
            .andExpect(jsonPath("$.blockers[*].code").value(hasItem("LAST_ACTIVE_ADMIN")));

        // 2. Create cashier user and login to obtain active refresh token
        String reusedUsername = "operador_w3";
        String reusedEmail = "operador.w3@test.com";
        MvcResult userRes = mockMvc.perform(post("/api/v1/users")
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "username": "%s",
                      "fullName": "Operador Wave 3",
                      "email": "%s",
                      "password": "Password123!",
                      "role": "CASHIER",
                      "branchId": "%s",
                      "mustChangePassword": false
                    }
                    """.formatted(reusedUsername, reusedEmail, branchId)))
            .andExpect(status().isCreated())
            .andReturn();
        UUID cashierId = UUID.fromString(objectMapper.readTree(userRes.getResponse().getContentAsString()).get("id").asText());

        MvcResult loginRes = mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "tenantIdentifier": "%s",
                      "login": "%s",
                      "password": "Password123!"
                    }
                    """.formatted(tenantSlug, reusedUsername)))
            .andExpect(status().isOk())
            .andReturn();
        JsonNode loginJson = objectMapper.readTree(loginRes.getResponse().getContentAsString());
        String cashierAccessToken = "Bearer " + loginJson.get("accessToken").asText();
        String cashierRefreshToken = loginJson.get("refreshToken").asText();

        // 3. Open shift as cashier -> blocks pause and archive with OPEN_CASH_SHIFT
        MvcResult shiftRes = mockMvc.perform(post("/api/v1/finance/shifts/open")
                .header(HttpHeaders.AUTHORIZATION, cashierAccessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "branchId": "%s",
                      "initialCash": 50.00
                    }
                    """.formatted(branchId)))
            .andExpect(status().isCreated())
            .andReturn();
        UUID cashierShiftId = UUID.fromString(objectMapper.readTree(shiftRes.getResponse().getContentAsString()).get("id").asText());

        mockMvc.perform(get("/api/v1/users/{id}/lifecycle-impact?action=DISABLE", cashierId)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.canProceed").value(false))
            .andExpect(jsonPath("$.blockers[0].code").value("OPEN_CASH_SHIFT"));

        mockMvc.perform(patch("/api/v1/users/{id}/status?isActive=false", cashierId)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isUnprocessableEntity());

        // Close cashier shift
        mockMvc.perform(post("/api/v1/finance/shifts/{id}/closing", cashierShiftId)
                .header(HttpHeaders.AUTHORIZATION, cashierAccessToken))
            .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/finance/shifts/{id}/close", cashierShiftId)
                .header(HttpHeaders.AUTHORIZATION, cashierAccessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"actualCash\": 50.00, \"notes\": \"Cierre turno\"}"))
            .andExpect(status().isOk());

        // 4. Delete without users:delete -> 403 Forbidden
        mockMvc.perform(delete("/api/v1/users/{id}", cashierId)
                .header(HttpHeaders.AUTHORIZATION, nonDeleteToken))
            .andExpect(status().isForbidden());

        // 5. Archive with users:delete -> 204, hidden from GET /api/v1/users, refresh revoked
        mockMvc.perform(delete("/api/v1/users/{id}", cashierId)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/users")
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.id=='" + cashierId + "')]").isEmpty());

        mockMvc.perform(post("/api/v1/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"" + cashierRefreshToken + "\"}"))
            .andExpect(status().isUnauthorized());

        // 6. Reuse username & email thanks to V52 partial unique indexes -> blocks restore with 409
        MvcResult replacementRes = mockMvc.perform(post("/api/v1/users")
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "username": "%s",
                      "fullName": "Reemplazo Operador",
                      "email": "%s",
                      "password": "Password123!",
                      "role": "CASHIER",
                      "branchId": "%s",
                      "mustChangePassword": false
                    }
                    """.formatted(reusedUsername, reusedEmail, branchId)))
            .andExpect(status().isCreated())
            .andReturn();
        UUID replacementId = UUID.fromString(objectMapper.readTree(replacementRes.getResponse().getContentAsString()).get("id").asText());

        mockMvc.perform(get("/api/v1/company/recycle-bin?module=SECURITY")
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.id=='" + cashierId + "')].restorable").value(hasItem(false)));

        mockMvc.perform(post("/api/v1/company/recycle-bin/USER/{id}/restore", cashierId)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isConflict());

        // 7. Archive replacement user, now restore original cashier -> succeeds in paused state (isActive=false)
        mockMvc.perform(delete("/api/v1/users/{id}", replacementId)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/v1/company/recycle-bin/USER/{id}/restore", cashierId)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.restored").value(true));

        mockMvc.perform(get("/api/v1/users/{id}", cashierId)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.isActive").value(false));
    }

    @Test
    @DisplayName("Wave 3 (Roles): Protects system roles, enforces REASSIGN_TO for assigned users, archives preserving permissions, and validates restore collision")
    void roleLifecycleProtectsSystemRoleRequiresReassignmentAndRestoresIntact() throws Exception {
        Role cashierRole = roleRepository.findByTenantIdAndCodeAndDeletedAtIsNull(tenantId, "CASHIER")
            .orElseThrow();

        // 1. System role blocked
        mockMvc.perform(get("/api/v1/roles/{id}/lifecycle-impact", cashierRole.getId())
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.canProceed").value(false))
            .andExpect(jsonPath("$.blockers[0].code").value("SYSTEM_ROLE"));

        // 2. Create custom role & user assigned to it
        MvcResult roleRes = mockMvc.perform(post("/api/v1/roles")
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "code": "RECEPCION_W3",
                      "name": "Recepción W3",
                      "description": "Rol personalizado",
                      "permissions": ["pos:access", "customers:read"]
                    }
                    """))
            .andExpect(status().isCreated())
            .andReturn();
        UUID customRoleId = UUID.fromString(objectMapper.readTree(roleRes.getResponse().getContentAsString()).get("id").asText());

        MvcResult userRes = mockMvc.perform(post("/api/v1/users")
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "username": "recep_user_w3",
                      "email": "recep.w3@test.com",
                      "password": "Password123!",
                      "role": "RECEPCION_W3",
                      "branchId": "%s",
                      "mustChangePassword": false
                    }
                    """.formatted(branchId)))
            .andExpect(status().isCreated())
            .andReturn();
        UUID assignedUserId = UUID.fromString(objectMapper.readTree(userRes.getResponse().getContentAsString()).get("id").asText());

        // 3. Impact lists assigned user & offers REASSIGN_TO (ROLE)
        mockMvc.perform(get("/api/v1/roles/{id}/lifecycle-impact", customRoleId)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.canProceed").value(true))
            .andExpect(jsonPath("$.strictDependents[0].entityId").value(assignedUserId.toString()))
            .andExpect(jsonPath("$.availableResolutions[0].strategy").value("REASSIGN_TO"))
            .andExpect(jsonPath("$.availableResolutions[0].targetEntityType").value("ROLE"));

        // Delete without roles:delete -> 403
        mockMvc.perform(delete("/api/v1/roles/{id}", customRoleId)
                .header(HttpHeaders.AUTHORIZATION, nonDeleteToken))
            .andExpect(status().isForbidden());

        // Delete without REASSIGN_TO -> 409 Conflict
        mockMvc.perform(delete("/api/v1/roles/{id}", customRoleId)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isConflict());

        // 4. Execute DELETE with REASSIGN_TO CASHIER -> user reassigned & role archived
        mockMvc.perform(delete("/api/v1/roles/{id}", customRoleId)
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "resolution": "REASSIGN_TO",
                      "targetRoleId": "%s"
                    }
                    """.formatted(cashierRole.getId())))
            .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/users/{id}", assignedUserId)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.role").value("CASHIER"));

        // 5. Recreate custom role with same code -> Recycle Bin shows restorable=false & POST restore returns 409
        MvcResult dupRoleRes = mockMvc.perform(post("/api/v1/roles")
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "code": "RECEPCION_W3",
                      "name": "Recepción Duplicada",
                      "description": "Nuevo rol con mismo código",
                      "permissions": ["pos:access"]
                    }
                    """))
            .andExpect(status().isCreated())
            .andReturn();
        UUID dupRoleId = UUID.fromString(objectMapper.readTree(dupRoleRes.getResponse().getContentAsString()).get("id").asText());

        mockMvc.perform(get("/api/v1/company/recycle-bin?module=SECURITY")
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.id=='" + customRoleId + "')].restorable").value(hasItem(false)));

        mockMvc.perform(post("/api/v1/company/recycle-bin/ROLE/{id}/restore", customRoleId)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isConflict());

        // Delete duplicate -> restore original -> permissions intact
        mockMvc.perform(delete("/api/v1/roles/{id}", dupRoleId)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/v1/company/recycle-bin/ROLE/{id}/restore", customRoleId)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.restored").value(true));

        mockMvc.perform(get("/api/v1/roles/{id}", customRoleId)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.permissions", hasItem("pos:access")))
            .andExpect(jsonPath("$.permissions", hasItem("customers:read")));
    }

    @Test
    @DisplayName("Wave 3 (Reporting): Protects system presets, resolves assignments with REASSIGN_TO / DETACH_AND_CONTINUE, and validates REPORTING recycle bin")
    void reportingTemplateLifecycleProtectsPresetsResolvesAssignmentsAndRestoresPaused() throws Exception {
        UUID systemPresetId = UUID.fromString("a0000000-0000-0000-0000-000000000001");

        // 1. System preset blocked
        mockMvc.perform(get("/api/v1/reporting/templates/{id}/lifecycle-impact", systemPresetId)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.canProceed").value(false))
            .andExpect(jsonPath("$.blockers[0].code").value("SYSTEM_PRESET"));

        // 2. Create two custom templates
        MvcResult tpl1Res = mockMvc.perform(post("/api/v1/reporting/templates")
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "code": "CUSTOM_TICKET_W3_A",
                      "name": "Ticket Custom A",
                      "moduleCode": "POS",
                      "reportType": "SALES_RECEIPT",
                      "paperFormat": "ROLL_80MM",
                      "stylePreset": "MINIMALIST",
                      "htmlTemplate": "<div>{{brandName}}</div>",
                      "cssStyles": "body { font-size: 11px; }"
                    }
                    """))
            .andExpect(status().isCreated())
            .andReturn();
        UUID tpl1Id = UUID.fromString(objectMapper.readTree(tpl1Res.getResponse().getContentAsString()).get("id").asText());

        MvcResult tpl2Res = mockMvc.perform(post("/api/v1/reporting/templates")
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "code": "CUSTOM_TICKET_W3_B",
                      "name": "Ticket Custom B",
                      "moduleCode": "POS",
                      "reportType": "SALES_RECEIPT",
                      "paperFormat": "ROLL_80MM",
                      "stylePreset": "DETAILED",
                      "htmlTemplate": "<div>{{brandName}} B</div>",
                      "cssStyles": "body { font-size: 12px; }"
                    }
                    """))
            .andExpect(status().isCreated())
            .andReturn();
        UUID tpl2Id = UUID.fromString(objectMapper.readTree(tpl2Res.getResponse().getContentAsString()).get("id").asText());

        // Assign tpl1 as company default
        mockMvc.perform(put("/api/v1/reporting/assignments")
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "moduleCode": "POS",
                      "reportType": "SALES_RECEIPT",
                      "templateId": "%s"
                    }
                    """.formatted(tpl1Id)))
            .andExpect(status().isOk());

        // 3. Impact on tpl1 shows assignment & both DETACH_AND_CONTINUE and REASSIGN_TO
        mockMvc.perform(get("/api/v1/reporting/templates/{id}/lifecycle-impact?action=DELETE", tpl1Id)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.canProceed").value(true))
            .andExpect(jsonPath("$.compatibleDependents").isNotEmpty())
            .andExpect(jsonPath("$.availableResolutions[*].strategy").value(hasItem("DETACH_AND_CONTINUE")))
            .andExpect(jsonPath("$.availableResolutions[*].strategy").value(hasItem("REASSIGN_TO")));

        // Delete without reporting:delete -> 403
        mockMvc.perform(delete("/api/v1/reporting/templates/{id}", tpl1Id)
                .header(HttpHeaders.AUTHORIZATION, nonDeleteToken))
            .andExpect(status().isForbidden());

        // Archive tpl1 with REASSIGN_TO tpl2 -> assignment moves to tpl2
        mockMvc.perform(delete("/api/v1/reporting/templates/{id}", tpl1Id)
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "resolution": "REASSIGN_TO",
                      "targetTemplateId": "%s"
                    }
                    """.formatted(tpl2Id)))
            .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/reporting/resolve?moduleCode=POS&reportType=SALES_RECEIPT&branchId=" + branchId)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(tpl2Id.toString()));

        // 4. Archive tpl2 with DETACH_AND_CONTINUE -> resolves back to system preset
        mockMvc.perform(delete("/api/v1/reporting/templates/{id}", tpl2Id)
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "resolution": "DETACH_AND_CONTINUE"
                    }
                    """))
            .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/reporting/resolve?moduleCode=POS&reportType=SALES_RECEIPT&branchId=" + branchId)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.isSystemPreset").value(true));

        // 5. Recreate tpl1 code -> REPORTING Recycle Bin shows collision (409), restore tpl2 succeeds paused
        mockMvc.perform(post("/api/v1/reporting/templates")
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "code": "CUSTOM_TICKET_W3_A",
                      "name": "Ticket Reemplazo A",
                      "moduleCode": "POS",
                      "reportType": "SALES_RECEIPT",
                      "paperFormat": "ROLL_80MM",
                      "stylePreset": "MINIMALIST",
                      "htmlTemplate": "<div>Nuevo</div>",
                      "cssStyles": "body {}"
                    }
                    """))
            .andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/company/recycle-bin?module=REPORTING")
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.id=='" + tpl1Id + "')].restorable").value(hasItem(false)))
            .andExpect(jsonPath("$[?(@.id=='" + tpl2Id + "')].restorable").value(hasItem(true)));

        mockMvc.perform(post("/api/v1/company/recycle-bin/REPORT_TEMPLATE/{id}/restore", tpl1Id)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isConflict());

        mockMvc.perform(post("/api/v1/company/recycle-bin/REPORT_TEMPLATE/{id}/restore", tpl2Id)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.restored").value(true));

        mockMvc.perform(get("/api/v1/reporting/templates/{id}", tpl2Id)
                .header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.isActive").value(false));
    }
}
