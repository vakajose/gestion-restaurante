package com.restaurant.app.modules.backoffice.internal;

import com.restaurant.app.core.common.domain.Tenant;
import com.restaurant.app.core.common.repository.TenantRepository;
import com.restaurant.app.core.security.JwtService;
import com.restaurant.app.modules.company.api.CompanyPublicApi;
import com.restaurant.app.modules.company.api.UpdateVerticalProfileRequest;
import com.restaurant.app.modules.company.api.VerticalMenuChildDto;
import com.restaurant.app.modules.company.api.VerticalMenuItemDto;
import com.restaurant.app.modules.company.api.VerticalMenuSectionDto;
import com.restaurant.app.modules.company.api.VerticalProfileDto;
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
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class BackofficeVerticalIntegrationTest {

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private PlatformAdminRepository adminRepository;
    @Autowired
    private PlatformAuditLogRepository auditLogRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private PlatformJwtService platformJwtService;
    @Autowired
    private CompanyPublicApi companyPublicApi;
    @Autowired
    private TenantRepository tenantRepository;
    @Autowired
    private JwtService tenantJwtService;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private MockMvc mockMvc;
    private String superAdminToken;
    private String operatorToken;
    private PlatformAdmin superAdmin;
    private PlatformAdmin operator;
    private Tenant gymTenant;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
            .apply(springSecurity())
            .build();

        String suffix = UUID.randomUUID().toString().substring(0, 8);
        superAdmin = adminRepository.save(new PlatformAdmin(
            "vert_sa_" + suffix,
            "vert_sa_" + suffix + "@platform.local",
            "Verticals SA",
            passwordEncoder.encode("ClaveSAPlatform2026!"),
            false,
            PlatformRole.SUPERADMIN
        ));
        operator = adminRepository.save(new PlatformAdmin(
            "vert_op_" + suffix,
            "vert_op_" + suffix + "@platform.local",
            "Verticals Operator",
            passwordEncoder.encode("ClaveOpPlatform2026!"),
            false,
            PlatformRole.PLATFORM_OPERATOR
        ));
        superAdminToken = "Bearer " + platformJwtService.generateToken(superAdmin);
        operatorToken = "Bearer " + platformJwtService.generateToken(operator);

        gymTenant = new Tenant("Gym Dinamico " + suffix, null, "gym-dyn-" + suffix, null);
        gymTenant.setBusinessVertical("GYM");
        gymTenant = tenantRepository.save(gymTenant);
    }

    @AfterEach
    void cleanUp() {
        companyPublicApi.resetVerticalMenu("GYM");
        companyPublicApi.resetVerticalMenu("RESTAURANT");
        companyPublicApi.resetVerticalMenu("RETAIL");
        if (gymTenant != null) {
            tenantRepository.deleteById(gymTenant.getId());
        }
        auditLogRepository.deleteAll();
        if (superAdmin != null) {
            adminRepository.deleteById(superAdmin.getId());
        }
        if (operator != null) {
            adminRepository.deleteById(operator.getId());
        }
    }

    @Test
    @DisplayName("GET /api/v1/backoffice/verticals devuelve los rubros con su estructura de menú de 2 niveles")
    void shouldListVerticalsWithMenuSections() throws Exception {
        mockMvc.perform(get("/api/v1/backoffice/verticals")
                .header("Authorization", operatorToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(3))
            .andExpect(jsonPath("$[0].code").value("RESTAURANT"))
            .andExpect(jsonPath("$[0].menuSections").isArray())
            .andExpect(jsonPath("$[0].menuSections.length()").value(4))
            .andExpect(jsonPath("$[2].code").value("GYM"))
            .andExpect(jsonPath("$[2].menuSections[0].items").isArray())
            .andExpect(jsonPath("$[2].menuSections[*].items[*].children[?(@.id=='roles')].route").value(org.hamcrest.Matchers.contains("/company")))
            .andExpect(jsonPath("$[2].menuSections[*].items[*].children[?(@.id=='roles')].queryParams.tab").value(org.hamcrest.Matchers.contains("roles")))
            .andExpect(jsonPath("$[2].menuSections[*].items[?(@.id=='staff')].route").value(org.hamcrest.Matchers.contains("/staff")))
            .andExpect(jsonPath("$[2].menuSections[*].items[?(@.id=='scheduling')].route").value(org.hamcrest.Matchers.contains("/scheduling")));
    }

    @Test
    @DisplayName("SUPERADMIN reestructura menú en 2 niveles (título de grupo, orden y sub-ítems) y se refleja en el ERP del tenant")
    void superAdminUpdatesMenuStructureAndReflectedInTenantVerticalProfile() throws Exception {
        VerticalProfileDto currentGym = companyPublicApi.getVerticalProfileForTenant(gymTenant.getId());
        assertThat(currentGym.menuSections()).isNotEmpty();

        List<VerticalMenuSectionDto> customSections = List.of(
            new VerticalMenuSectionDto(
                "sec-fitness-core",
                "Club y Socios",
                true,
                List.of(
                    new VerticalMenuItemDto(
                        "grp-memberships",
                        "Membresías y Acceso",
                        "Socios",
                        "fitness",
                        null,
                        Map.of(),
                        "nav-grp-memberships",
                        false,
                        true,
                        true,
                        "hasSubscriptions",
                        List.of(),
                        List.of(),
                        List.of(),
                        List.of(
                            new VerticalMenuChildDto(
                                "gym-kiosk",
                                "Puerta QR",
                                "/gym/kiosk",
                                Map.of(),
                                "nav-gym-kiosk",
                                false,
                                true,
                                "hasAccessControl",
                                List.of("access:checkin_kiosk"),
                                List.of(),
                                List.of()
                            ),
                            new VerticalMenuChildDto(
                                "gym-members",
                                "Directorio de Socios",
                                "/gym/members",
                                Map.of(),
                                "nav-gym-members",
                                false,
                                true,
                                "hasSubscriptions",
                                List.of("customers:read"),
                                List.of(),
                                List.of()
                            )
                        )
                    )
                )
            ),
            new VerticalMenuSectionDto(
                "sec-ops",
                "Caja y Ventas",
                true,
                List.of(
                    new VerticalMenuItemDto(
                        "pos",
                        "Mostrador Rápido",
                        "POS",
                        "pos-terminal",
                        "/pos",
                        Map.of(),
                        "nav-pos",
                        false,
                        false,
                        true,
                        null,
                        List.of("pos:access"),
                        List.of(),
                        List.of(),
                        List.of()
                    )
                )
            )
        );

        UpdateVerticalProfileRequest request = new UpdateVerticalProfileRequest(
            "Gimnasio / Club Fitness",
            currentGym.description(),
            true,
            false,
            currentGym.defaultCancellationPolicy(),
            currentGym.capabilities(),
            currentGym.labels(),
            customSections,
            List.of("gym-kiosk", "pos")
        );

        // OPERATOR recibe 403
        mockMvc.perform(put("/api/v1/backoffice/verticals/GYM")
                .header("Authorization", operatorToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isForbidden());

        // SUPERADMIN guarda los cambios
        mockMvc.perform(put("/api/v1/backoffice/verticals/GYM")
                .header("Authorization", superAdminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value("GYM"))
            .andExpect(jsonPath("$.menuSections[0].caption").value("Club y Socios"))
            .andExpect(jsonPath("$.menuSections[0].items[0].label").value("Membresías y Acceso"))
            .andExpect(jsonPath("$.menuSections[0].items[0].defaultExpanded").value(true))
            .andExpect(jsonPath("$.menuSections[0].items[0].children[0].id").value("gym-kiosk"))
            .andExpect(jsonPath("$.menuSections[0].items[0].children[0].label").value("Puerta QR"))
            .andExpect(jsonPath("$.defaultPinnedApps[0]").value("gym-kiosk"))
            .andExpect(jsonPath("$.defaultPinnedApps[1]").value("pos"));

        // El tenant ERP recibe inmediatamente el nuevo menú
        String erpToken = "Bearer " + tenantJwtService.generateToken(
            UUID.randomUUID(),
            "admin_gym",
            "ADMIN_TENANT",
            gymTenant.getId(),
            UUID.randomUUID(),
            gymTenant.getSlug(),
            List.of("pos:access", "customers:read", "access:checkin_kiosk")
        );

        mockMvc.perform(get("/api/v1/company/vertical-profile")
                .header("Authorization", erpToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.menuSections[0].caption").value("Club y Socios"))
            .andExpect(jsonPath("$.menuSections[0].items[0].label").value("Membresías y Acceso"))
            .andExpect(jsonPath("$.menuSections[1].items[0].label").value("Mostrador Rápido"));

        // Auditoría registrada
        assertThat(auditLogRepository.findAll())
            .anyMatch(log -> "VERTICAL_PROFILE_UPDATED".equals(log.getAction()) && "GYM".equals(log.getTargetId()));

        // Reset restaura el menú por defecto
        mockMvc.perform(post("/api/v1/backoffice/verticals/GYM/menu/reset")
                .header("Authorization", superAdminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.menuSections[0].id").value("ventas"))
            .andExpect(jsonPath("$.menuSections[0].caption").value("VENTAS"))
            .andExpect(jsonPath("$.defaultPinnedApps[0]").value("gym-reception"));

        assertThat(auditLogRepository.findAll())
            .anyMatch(log -> "VERTICAL_MENU_RESET".equals(log.getAction()) && "GYM".equals(log.getTargetId()));
    }

    @Test
    @DisplayName("Rechaza con 400 si hay IDs duplicados o títulos vacíos en el menú")
    void shouldRejectInvalidMenuStructure() throws Exception {
        VerticalProfileDto current = companyPublicApi.getVerticalProfileForTenant(gymTenant.getId());
        List<VerticalMenuSectionDto> badSections = List.of(
            new VerticalMenuSectionDto(
                "sec-1",
                "   ",
                true,
                List.of()
            )
        );
        UpdateVerticalProfileRequest request = new UpdateVerticalProfileRequest(
            current.displayName(),
            current.description(),
            true,
            false,
            current.defaultCancellationPolicy(),
            current.capabilities(),
            current.labels(),
            badSections
        );

        mockMvc.perform(put("/api/v1/backoffice/verticals/GYM")
                .header("Authorization", superAdminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("TASK-914: Catálogo de programas, herencia por rubro, overrides GRANT/REVOKE, menú Copy-on-Write y filtro de roles")
    void shouldManageProgramRegistryVerticalInheritanceTenantOverridesAndRoleCatalog() throws Exception {
        // 1. Listar catálogo global de programas
        mockMvc.perform(get("/api/v1/backoffice/programs")
                .header("Authorization", operatorToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(org.hamcrest.Matchers.greaterThanOrEqualTo(25)))
            .andExpect(jsonPath("$[?(@.code=='CRM_CUSTOMERS')].routePath").value("/customers"));

        // 2. Programas base del rubro GYM (incluye catálogo completo) y derivación de capabilities al añadir POS_KDS
        List<String> originalGymPrograms = companyPublicApi.getVerticalProgramCodes("GYM");
        assertThat(originalGymPrograms).contains(
            "CATALOG_ITEMS", "CATALOG_MENUS", "CATALOG_COMBOS",
            "CATALOG_MODIFIERS", "CATALOG_CATEGORIES", "CATALOG_RECIPES", "CATALOG_RULES"
        );
        try {
            List<String> expandedGym = new java.util.ArrayList<>(originalGymPrograms);
            expandedGym.add("POS_KDS");

            mockMvc.perform(put("/api/v1/backoffice/verticals/GYM/programs")
                    .header("Authorization", superAdminToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(Map.of("programCodes", expandedGym))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());

            VerticalProfileDto gymUpdated = companyPublicApi.getVerticalProfile("GYM");
            assertThat(gymUpdated.effectiveProgramCodes()).contains("POS_KDS", "CATALOG_RECIPES", "SUBSCRIPTIONS_PLANS");
            assertThat(gymUpdated.capabilities().hasKitchenComanda()).isTrue();
            assertThat(gymUpdated.capabilities().hasRecipes()).isTrue();
            assertThat(gymUpdated.capabilities().hasDailyMenus()).isTrue();
            assertThat(gymUpdated.capabilities().hasModifiers()).isTrue();
        } finally {
            companyPublicApi.updateVerticalPrograms("GYM", originalGymPrograms);
        }

        // 3. Consultar herencia + aplicar overrides GRANT (POS_KDS) y REVOKE (ACCESS_KIOSK) al tenant GYM
        mockMvc.perform(get("/api/v1/backoffice/tenants/{id}/programs-and-menu", gymTenant.getId())
                .header("Authorization", operatorToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.businessVertical").value("GYM"))
            .andExpect(jsonPath("$.hasCustomMenu").value(false));

        String overridesBody = """
            {
              "overrides": [
                {"programCode": "POS_KDS", "effect": "GRANT", "reason": "Barra proteica con cocina"},
                {"programCode": "ACCESS_KIOSK", "effect": "REVOKE", "reason": "Sin tótem físico"},
                {"programCode": "POS_TERMINAL", "effect": "GRANT", "reason": "Redundante con rubro"}
              ]
            }
            """;

        mockMvc.perform(put("/api/v1/backoffice/tenants/{id}/programs", gymTenant.getId())
                .header("Authorization", superAdminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(overridesBody))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.overrides.length()").value(2));

        VerticalProfileDto tenantEffectiveProfile = companyPublicApi.getVerticalProfileForTenant(gymTenant.getId());
        assertThat(tenantEffectiveProfile.effectiveProgramCodes()).contains("POS_KDS");
        assertThat(tenantEffectiveProfile.effectiveProgramCodes()).doesNotContain("ACCESS_KIOSK");
        assertThat(tenantEffectiveProfile.capabilities().hasKitchenComanda()).isTrue();

        // 4. Copy-on-Write en menú de tenant + revertir
        List<VerticalMenuSectionDto> tenantCustomMenu = List.of(
            new VerticalMenuSectionDto(
                "tenant-ops",
                "Operación Gym Personalizada",
                true,
                List.of(
                    new VerticalMenuItemDto(
                        "customers",
                        "Socios VIP",
                        "Socios",
                        "id-card",
                        "/customers",
                        Map.of(),
                        "nav-customers",
                        false,
                        false,
                        true,
                        null,
                        List.of("customers:read"),
                        List.of(),
                        List.of(),
                        List.of(),
                        "CRM_CUSTOMERS"
                    )
                )
            )
        );
        mockMvc.perform(put("/api/v1/backoffice/tenants/{id}/menu", gymTenant.getId())
                .header("Authorization", superAdminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("menuSections", tenantCustomMenu))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.hasCustomMenu").value(true))
            .andExpect(jsonPath("$.menuSections[0].caption").value("Operación Gym Personalizada"));

        // El rubro base GYM permanece intacto
        assertThat(companyPublicApi.getVerticalProfile("GYM").menuSections().getFirst().caption())
            .isEqualTo("VENTAS");

        // Revertir menú del tenant
        mockMvc.perform(delete("/api/v1/backoffice/tenants/{id}/menu", gymTenant.getId())
                .header("Authorization", superAdminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.hasCustomMenu").value(false));

        // 5. RoleController filtra catálogo por programas efectivos y bloquea permiso fuera de alcance
        String erpToken = "Bearer " + tenantJwtService.generateToken(
            UUID.randomUUID(),
            "admin_gym_priv",
            "ADMIN_TENANT",
            gymTenant.getId(),
            UUID.randomUUID(),
            gymTenant.getSlug(),
            List.of("roles:manage", "users:read")
        );

        mockMvc.perform(get("/api/v1/roles/permissions-catalog")
                .header("Authorization", erpToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.code=='pos:kds')]").isNotEmpty())
            .andExpect(jsonPath("$[?(@.code=='access:checkin_kiosk')]").isEmpty());

        String invalidRolePayload = """
            {
              "name": "PORTEO_KIOSCO",
              "description": "Rol inválido por programa revocado",
              "permissions": ["access:checkin_kiosk"]
            }
            """;
        mockMvc.perform(post("/api/v1/roles")
                .header("Authorization", erpToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(invalidRolePayload))
            .andExpect(status().isBadRequest());
    }
}
