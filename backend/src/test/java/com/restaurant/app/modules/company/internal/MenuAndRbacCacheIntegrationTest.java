package com.restaurant.app.modules.company.internal;

import com.restaurant.app.core.common.domain.Branch;
import com.restaurant.app.core.common.domain.Tenant;
import com.restaurant.app.core.common.repository.BranchRepository;
import com.restaurant.app.core.common.repository.TenantRepository;
import com.restaurant.app.core.security.AppUser;
import com.restaurant.app.core.security.AppUserRepository;
import com.restaurant.app.core.security.AuthService;
import com.restaurant.app.core.security.JwtService;
import com.restaurant.app.core.security.LoginRequest;
import com.restaurant.app.core.security.LoginResponse;
import com.restaurant.app.core.security.SystemPermissions;
import com.restaurant.app.core.security.api.SessionPublicApi;
import com.restaurant.app.core.security.api.TenantEffectivePermissionsPort;
import com.restaurant.app.modules.company.api.CompanyPublicApi;
import com.restaurant.app.modules.company.api.UpdateTenantMenuRequest;
import com.restaurant.app.modules.company.api.UpdateTenantProgramsRequest;
import com.restaurant.app.modules.company.api.VerticalMenuSectionDto;
import com.restaurant.app.modules.company.api.VerticalProfileDto;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
class MenuAndRbacCacheIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private BranchRepository branchRepository;

    @Autowired
    private AppUserRepository appUserRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private CompanyPublicApi companyPublicApi;

    @Autowired
    private TenantEffectivePermissionsPort effectivePermissionsPort;

    @Autowired
    private AuthService authService;

    @Autowired
    private SessionPublicApi sessionPublicApi;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
            .webAppContextSetup(context)
            .apply(springSecurity())
            .build();
    }

    private Statistics hibernateStats() {
        Statistics stats = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        stats.setStatisticsEnabled(true);
        return stats;
    }

    private Tenant createTenant(String prefix, String verticalCode) {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        Tenant t = new Tenant("Cache " + prefix + " " + suffix, null, prefix + "-" + suffix);
        t.setBusinessVertical(verticalCode);
        return tenantRepository.save(t);
    }

    @Test
    void shouldServeWarmVerticalProfileAndEffectivePermissionsWithZeroSqlQueries() {
        Tenant tenant = createTenant("warm", "RESTAURANT");

        VerticalProfileDto profileFirst = companyPublicApi.getVerticalProfileForTenant(tenant.getId());
        Optional<Set<String>> permsFirst = effectivePermissionsPort.resolveAllowedPermissionsForTenant(tenant.getId());
        assertThat(profileFirst.effectiveProgramCodes()).isNotEmpty();
        assertThat(permsFirst).isPresent();
        assertThat(permsFirst.get()).isNotEmpty();

        Statistics stats = hibernateStats();
        stats.clear();

        VerticalProfileDto profileSecond = companyPublicApi.getVerticalProfileForTenant(tenant.getId());
        Optional<Set<String>> permsSecond = effectivePermissionsPort.resolveAllowedPermissionsForTenant(tenant.getId());

        assertThat(profileSecond).isEqualTo(profileFirst);
        assertThat(permsSecond).isEqualTo(permsFirst);
        assertThat(stats.getPrepareStatementCount()).isZero();
    }

    @Test
    void shouldEvictOnlyTargetTenantAfterCommitOnProgramOrMenuOverride() {
        Tenant tenantA = createTenant("evict-a", "RESTAURANT");
        Tenant tenantB = createTenant("evict-b", "RESTAURANT");
        UUID actorId = UUID.randomUUID();

        // Warm both tenants
        companyPublicApi.getVerticalProfileForTenant(tenantA.getId());
        effectivePermissionsPort.resolveAllowedPermissionsForTenant(tenantA.getId());
        VerticalProfileDto baselineB = companyPublicApi.getVerticalProfileForTenant(tenantB.getId());
        Optional<Set<String>> permsB = effectivePermissionsPort.resolveAllowedPermissionsForTenant(tenantB.getId());

        // Mutate tenantA menu override + program override
        VerticalMenuSectionDto customSection = new VerticalMenuSectionDto("custom-sec", "Custom Section", true, List.of());
        companyPublicApi.updateTenantMenuOverride(tenantA.getId(), new UpdateTenantMenuRequest(List.of(customSection)), actorId);
        companyPublicApi.updateTenantPrograms(
            tenantA.getId(),
            new UpdateTenantProgramsRequest(List.of(
                new UpdateTenantProgramsRequest.OverrideEntry("CASH_CONTROL", "REVOKE", "Disable cash control for A")
            )),
            actorId
        );

        // tenantA sees fresh data
        VerticalProfileDto updatedA = companyPublicApi.getVerticalProfileForTenant(tenantA.getId());
        assertThat(updatedA.menuSections()).hasSize(1);
        assertThat(updatedA.menuSections().getFirst().caption()).isEqualTo("Custom Section");
        assertThat(updatedA.effectiveProgramCodes()).doesNotContain("CASH_CONTROL");

        // tenantB stays warm in cache (0 SQL queries)
        Statistics stats = hibernateStats();
        stats.clear();
        VerticalProfileDto secondB = companyPublicApi.getVerticalProfileForTenant(tenantB.getId());
        Optional<Set<String>> secondPermsB = effectivePermissionsPort.resolveAllowedPermissionsForTenant(tenantB.getId());
        assertThat(secondB).isEqualTo(baselineB);
        assertThat(secondPermsB).isEqualTo(permsB);
        assertThat(stats.getPrepareStatementCount()).isZero();
    }

    @Test
    void shouldEvictAffectedVerticalAndItsTenantsOnVerticalUpdate() {
        Tenant restaurantTenant = createTenant("vert-rest", "RESTAURANT");
        Tenant gymTenant = createTenant("vert-gym", "GYM");

        List<String> originalRestaurantPrograms = companyPublicApi.getVerticalProgramCodes("RESTAURANT");
        try {
            // Warm both tenants
            VerticalProfileDto restWarm = companyPublicApi.getVerticalProfileForTenant(restaurantTenant.getId());
            VerticalProfileDto gymWarm = companyPublicApi.getVerticalProfileForTenant(gymTenant.getId());
            assertThat(restWarm.effectiveProgramCodes()).contains("CASH_CONTROL");

            // Update RESTAURANT programs (remove CASH_CONTROL)
            List<String> reduced = originalRestaurantPrograms.stream()
                .filter(p -> !"CASH_CONTROL".equals(p))
                .toList();
            companyPublicApi.updateVerticalPrograms("RESTAURANT", reduced);

            // RESTAURANT tenant cache was evicted and reflects change
            VerticalProfileDto restUpdated = companyPublicApi.getVerticalProfileForTenant(restaurantTenant.getId());
            assertThat(restUpdated.effectiveProgramCodes()).doesNotContain("CASH_CONTROL");

            // GYM tenant remains warm in cache (0 SQL queries)
            Statistics stats = hibernateStats();
            stats.clear();
            VerticalProfileDto gymSecond = companyPublicApi.getVerticalProfileForTenant(gymTenant.getId());
            assertThat(gymSecond).isEqualTo(gymWarm);
            assertThat(stats.getPrepareStatementCount()).isZero();
        } finally {
            companyPublicApi.updateVerticalPrograms("RESTAURANT", originalRestaurantPrograms);
        }
    }

    @Test
    void shouldIntersectRolePermissionsOnLoginAndRefreshWhenProgramIsRevoked() {
        Tenant tenant = createTenant("revoke-rbac", "RESTAURANT");
        Branch branch = branchRepository.save(new Branch(tenant.getId(), "Sede Principal", "America/La_Paz"));
        String username = "cashier_" + UUID.randomUUID().toString().substring(0, 6);
        String rawPassword = "Secret123!";

        AppUser cashier = new AppUser(
            tenant.getId(),
            branch.getId(),
            username,
            username + "@test.com",
            passwordEncoder.encode(rawPassword),
            "CASHIER"
        );
        appUserRepository.save(cashier);

        // Baseline login includes finance:shifts from CASHIER role and CASH_CONTROL program
        LoginResponse baselineLogin = authService.login(new LoginRequest(tenant.getSlug(), username, rawPassword));
        assertThat(baselineLogin.user().permissions()).contains("pos:access", "finance:shifts");

        // Revoke CASH_CONTROL program for this tenant in Backoffice
        companyPublicApi.updateTenantPrograms(
            tenant.getId(),
            new UpdateTenantProgramsRequest(List.of(
                new UpdateTenantProgramsRequest.OverrideEntry("CASH_CONTROL", "REVOKE", "POS only cashier")
            )),
            UUID.randomUUID()
        );

        // New login must exclude CASH_CONTROL permissions (finance:shifts) while keeping pos:access
        LoginResponse postRevokeLogin = authService.login(new LoginRequest(tenant.getSlug(), username, rawPassword));
        assertThat(postRevokeLogin.user().permissions())
            .contains("pos:access")
            .doesNotContain("finance:shifts", "finance:expenses_create");

        // Refreshing the older baseline token must ALSO exclude revoked program permissions
        SessionPublicApi.RefreshResponse refreshed = sessionPublicApi.refreshSession(
            new SessionPublicApi.RefreshRequest(baselineLogin.refreshToken()),
            "127.0.0.1",
            "JUnit"
        );
        assertThat(refreshed.user().permissions())
            .contains("pos:access")
            .doesNotContain("finance:shifts", "finance:expenses_create");
    }

    @Test
    void shouldReturnETagAnd304NotModifiedOnVerticalProfileEndpoint() throws Exception {
        Tenant tenant = createTenant("etag", "RESTAURANT");
        Branch branch = branchRepository.save(new Branch(tenant.getId(), "Sede ETag", "America/La_Paz"));

        String token = "Bearer " + jwtService.generateToken(
            UUID.randomUUID(),
            "admin_etag",
            "ADMIN_TENANT",
            tenant.getId(),
            branch.getId(),
            tenant.getSlug(),
            List.copyOf(SystemPermissions.ALL_PERMISSIONS)
        );

        MvcResult first = mockMvc.perform(get("/api/v1/company/vertical-profile")
                .header(HttpHeaders.AUTHORIZATION, token))
            .andExpect(status().isOk())
            .andExpect(header().exists(HttpHeaders.ETAG))
            .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-cache")))
            .andReturn();

        String etag1 = first.getResponse().getHeader(HttpHeaders.ETAG);
        assertThat(etag1).isNotBlank();

        // Warm reload with If-None-Match returns 304 Not Modified
        mockMvc.perform(get("/api/v1/company/vertical-profile")
                .header(HttpHeaders.AUTHORIZATION, token)
                .header(HttpHeaders.IF_NONE_MATCH, etag1))
            .andExpect(status().isNotModified())
            .andExpect(header().string(HttpHeaders.ETAG, etag1));

        // Mutate tenant menu override -> evicts cache -> old ETag returns 200 with a new ETag
        VerticalMenuSectionDto customSection = new VerticalMenuSectionDto("etag-sec", "Menu ETag v2", true, List.of());
        companyPublicApi.updateTenantMenuOverride(
            tenant.getId(),
            new UpdateTenantMenuRequest(List.of(customSection)),
            UUID.randomUUID()
        );

        MvcResult updated = mockMvc.perform(get("/api/v1/company/vertical-profile")
                .header(HttpHeaders.AUTHORIZATION, token)
                .header(HttpHeaders.IF_NONE_MATCH, etag1))
            .andExpect(status().isOk())
            .andExpect(header().exists(HttpHeaders.ETAG))
            .andReturn();

        String etag2 = updated.getResponse().getHeader(HttpHeaders.ETAG);
        assertThat(etag2).isNotBlank().isNotEqualTo(etag1);
    }
}
