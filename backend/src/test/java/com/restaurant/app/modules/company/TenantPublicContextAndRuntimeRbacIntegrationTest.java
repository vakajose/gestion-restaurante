package com.restaurant.app.modules.company;

import com.restaurant.app.core.common.domain.Branch;
import com.restaurant.app.core.common.domain.Tenant;
import com.restaurant.app.core.common.repository.BranchRepository;
import com.restaurant.app.core.common.repository.TenantRepository;
import com.restaurant.app.core.security.AppUser;
import com.restaurant.app.core.security.AppUserRepository;
import com.restaurant.app.core.security.JwtService;
import com.restaurant.app.core.security.Role;
import com.restaurant.app.core.security.RolePermission;
import com.restaurant.app.core.security.RolePermissionRepository;
import com.restaurant.app.core.security.RoleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class TenantPublicContextAndRuntimeRbacIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private BranchRepository branchRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private RolePermissionRepository rolePermissionRepository;

    @Autowired
    private AppUserRepository appUserRepository;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
            .apply(springSecurity())
            .build();
    }

    @Test
    @DisplayName("BUG-1102: CASHIER sin company:read/settings:read/subscription_plans:read accede a contexto público, runtime params y solo planes activos, mientras admin endpoints siguen en 403")
    void cashierLeastPrivilegeUsesPublicTenantContextAndRuntimeEndpoints() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String slug = "rbac-gym-" + suffix;

        // 1. Crear tenant GYM vía onboarding
        MvcResult onboardRes = mockMvc.perform(post("/api/v1/auth/onboarding")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "company": { "legalName": "RBAC Gym %s", "nitOrTaxId": "77%s", "slug": "%s" },
                        "businessVertical": "GYM",
                        "businessTemplate": "EMPTY",
                        "defaultTheme": "ocean-dark",
                        "adminUser": { "username": "adm_%s", "password": "Password123!" }
                    }
                    """.formatted(suffix, suffix.replaceAll("[^0-9]", "1"), slug, suffix)))
            .andExpect(status().isCreated())
            .andReturn();

        var root = objectMapper.readTree(onboardRes.getResponse().getContentAsString());
        UUID tenantId = UUID.fromString(root.get("tenantId").asText());
        UUID branchId = UUID.fromString(root.get("branchId").asText());
        String adminToken = "Bearer " + root.get("accessToken").asText();

        // 2. Crear 1 plan activo y 1 plan inactivo como admin
        MvcResult activePlanRes = mockMvc.perform(post("/api/v1/subscription-plans")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "name": "Plan Activo %s",
                        "planMode": "DURATION",
                        "durationDays": 30,
                        "branchScope": "ALL_BRANCHES",
                        "allowFreeze": false,
                        "maxFreezeDays": 0,
                        "selectionPriority": 1
                    }
                    """.formatted(suffix)))
            .andExpect(status().isCreated())
            .andReturn();
        String activePlanId = objectMapper.readTree(activePlanRes.getResponse().getContentAsString()).get("id").asText();

        MvcResult inactivePlanRes = mockMvc.perform(post("/api/v1/subscription-plans")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "name": "Plan Inactivo %s",
                        "planMode": "DURATION",
                        "durationDays": 30,
                        "branchScope": "ALL_BRANCHES",
                        "allowFreeze": false,
                        "maxFreezeDays": 0,
                        "selectionPriority": 2
                    }
                    """.formatted(suffix)))
            .andExpect(status().isCreated())
            .andReturn();
        String inactivePlanId = objectMapper.readTree(inactivePlanRes.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(patch("/api/v1/subscription-plans/{id}/status", inactivePlanId)
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    { "isActive": false }
                    """))
            .andExpect(status().isOk());

        // 3. Crear usuario CASHIER con permisos mínimos (SIN company:read, settings:read ni subscription_plans:read)
        Role cashierRole = roleRepository.findByTenantIdAndCode(tenantId, "CASHIER")
            .orElseGet(() -> roleRepository.save(new Role(tenantId, "CASHIER", "Cajero", "Operación mostrador", true)));
        List<String> minimalPerms = List.of(
            "pos:access", "finance:shifts", "customers:read", "subscriptions:read", "access:checkin"
        );
        for (String perm : minimalPerms) {
            boolean exists = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM role_permissions WHERE tenant_id = ? AND role_id = ? AND permission = ?",
                Integer.class, tenantId, cashierRole.getId(), perm
            ) > 0;
            if (!exists) {
                rolePermissionRepository.save(new RolePermission(tenantId, cashierRole.getId(), perm));
            }
        }
        AppUser cashier = appUserRepository.save(
            new AppUser(tenantId, branchId, "recep_" + suffix, null, "hash", "CASHIER")
        );
        String cashierToken = "Bearer " + jwtService.generateToken(cashier, slug, minimalPerms);

        // 4. GET /api/v1/company/context -> 200 OK sin NIT ni datos fiscales
        mockMvc.perform(get("/api/v1/company/context")
                .header("Authorization", cashierToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.slug").value(slug))
            .andExpect(jsonPath("$.commercialName").value("RBAC Gym " + suffix))
            .andExpect(jsonPath("$.businessVertical").value("GYM"))
            .andExpect(jsonPath("$.nitOrTaxId").doesNotExist());

        // 5. GET /api/v1/company (admin completo) -> sigue siendo 403 Forbidden
        mockMvc.perform(get("/api/v1/company")
                .header("Authorization", cashierToken))
            .andExpect(status().isForbidden());

        // 6. GET /api/v1/parameters/runtime -> 200 OK con allowlist estricta
        mockMvc.perform(get("/api/v1/parameters/runtime")
                .header("Authorization", cashierToken)
                .param("scope", "TENANT")
                .param("category", "SECURITY"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[*].key", hasItem("security.session_inactivity_timeout_minutes")))
            .andExpect(jsonPath("$[*].key", not(hasItem("security.require_user_email"))))
            .andExpect(jsonPath("$[*].key", not(hasItem("security.enforce_password_change_on_reset"))));

        mockMvc.perform(get("/api/v1/parameters/runtime")
                .header("Authorization", cashierToken)
                .param("scope", "TENANT")
                .param("category", "GENERAL"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.key=='company.default_theme')].effectiveValue").value(contains("ocean-dark")))
            .andExpect(jsonPath("$[*].key", not(hasItem("company.currency"))));

        mockMvc.perform(get("/api/v1/parameters/runtime")
                .header("Authorization", cashierToken)
                .param("scope", "BRANCH")
                .param("category", "GYM"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[*].key", hasItem("gym.kiosk_auto_reset_seconds")))
            .andExpect(jsonPath("$[*].key", hasItem("gym.access_reception_audio_enabled")))
            .andExpect(jsonPath("$[*].key", not(hasItem("gym.subscription_cancel_used_policy"))));

        // 7. GET /api/v1/parameters (admin) -> sigue siendo 403 Forbidden para SECURITY
        mockMvc.perform(get("/api/v1/parameters")
                .header("Authorization", cashierToken)
                .param("scope", "TENANT")
                .param("category", "SECURITY"))
            .andExpect(status().isForbidden());

        // 8. GET /api/v1/subscription-plans?activeOnly=false -> 200 OK PERO solo devuelve el plan activo
        mockMvc.perform(get("/api/v1/subscription-plans")
                .header("Authorization", cashierToken)
                .param("activeOnly", "false"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[*].id", hasItem(activePlanId)))
            .andExpect(jsonPath("$[*].id", not(hasItem(inactivePlanId))));

        // 9. Endpoints administrativos de planes siguen en 403 Forbidden
        mockMvc.perform(get("/api/v1/subscription-plans/{id}/lifecycle-impact", activePlanId)
                .header("Authorization", cashierToken))
            .andExpect(status().isForbidden());
    }
}
