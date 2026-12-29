package com.restaurant.app.modules.backoffice.internal;

import com.restaurant.app.core.security.JwtService;
import com.restaurant.app.core.security.SystemPermissions;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class ActuatorMetricsSecurityIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private PlatformAdminRepository adminRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private PlatformJwtService platformJwtService;

    @Autowired
    private JwtService tenantJwtService;

    private MockMvc mockMvc;
    private PlatformAdmin superAdmin;
    private String superAdminToken;
    private String tenantAdminToken;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
            .apply(springSecurity())
            .build();

        String suffix = UUID.randomUUID().toString().substring(0, 8);
        superAdmin = adminRepository.save(new PlatformAdmin(
            "metrics_sa_" + suffix,
            "metrics_sa_" + suffix + "@platform.local",
            "Metrics SA",
            passwordEncoder.encode("MetricsPass2026!"),
            false,
            PlatformRole.SUPERADMIN
        ));
        superAdminToken = "Bearer " + platformJwtService.generateToken(superAdmin);

        tenantAdminToken = "Bearer " + tenantJwtService.generateToken(
            UUID.randomUUID(),
            "tenant_admin_" + suffix,
            "ADMIN_TENANT",
            UUID.randomUUID(),
            UUID.randomUUID(),
            "tenant-" + suffix,
            List.copyOf(SystemPermissions.ALL_PERMISSIONS)
        );
    }

    @AfterEach
    void cleanUp() {
        if (superAdmin != null) {
            adminRepository.deleteById(superAdmin.getId());
        }
    }

    @Test
    @DisplayName("PB-101: /actuator/health es público, /actuator/metrics rechaza sin auth y con JWT de tenant, y responde 200 solo con JWT de plataforma")
    void actuatorMetricsEnforcesPlatformJwtWhileKeepingHealthPublic() throws Exception {
        mockMvc.perform(get("/actuator/health"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("UP"));

        mockMvc.perform(get("/actuator/metrics"))
            .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/actuator/metrics")
                .header(HttpHeaders.AUTHORIZATION, tenantAdminToken))
            .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/actuator/metrics")
                .header(HttpHeaders.AUTHORIZATION, superAdminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.names", hasItem("jvm.memory.used")));

        mockMvc.perform(get("/actuator/metrics/jvm.memory.used")
                .header(HttpHeaders.AUTHORIZATION, superAdminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("jvm.memory.used"));
    }
}
