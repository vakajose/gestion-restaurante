package com.restaurant.app.modules.backoffice.internal;

import com.restaurant.app.core.config.PlatformSetting;
import com.restaurant.app.core.config.PlatformSettingRepository;
import com.restaurant.app.core.config.api.PlatformSettingsService;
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

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class PlatformBrandingIntegrationTest {

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private PlatformSettingRepository settingRepository;
    @Autowired
    private PlatformSettingsService platformSettingsService;
    @Autowired
    private PlatformBrandingService brandingService;
    @Autowired
    private PlatformAdminRepository adminRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private PlatformJwtService platformJwtService;

    private MockMvc mockMvc;
    private String superAdminToken;
    private String operatorToken;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
            .apply(springSecurity())
            .build();

        String suffix = UUID.randomUUID().toString().substring(0, 8);
        PlatformAdmin superAdmin = adminRepository.save(new PlatformAdmin(
            "brand_sa_" + suffix,
            "brand_sa_" + suffix + "@platform.local",
            "Branding SA",
            passwordEncoder.encode("ClaveSAPlatform2026!"),
            false,
            PlatformRole.SUPERADMIN
        ));
        PlatformAdmin operator = adminRepository.save(new PlatformAdmin(
            "brand_op_" + suffix,
            "brand_op_" + suffix + "@platform.local",
            "Branding Operator",
            passwordEncoder.encode("ClaveOpPlatform2026!"),
            false,
            PlatformRole.PLATFORM_OPERATOR
        ));
        superAdminToken = "Bearer " + platformJwtService.generateToken(superAdmin);
        operatorToken = "Bearer " + platformJwtService.generateToken(operator);

        settingRepository.save(new PlatformSetting(
            PlatformBrandingService.KEY_PLATFORM_BRAND_NAME,
            "Tecton",
            "STRING",
            "Nombre comercial de la plataforma",
            null
        ));
        platformSettingsService.invalidateCache();
    }

    @AfterEach
    void cleanUp() {
        settingRepository.deleteById(PlatformBrandingService.KEY_PLATFORM_BRAND_NAME);
        platformSettingsService.invalidateCache();
    }

    @Test
    @DisplayName("SUPERADMIN lista y actualiza platform.brand_name reflejándose inmediatamente en GET /api/v1/public/platform/branding y RBAC bloquea a OPERATOR")
    void shouldUpdatePlatformBrandNameAndReflectInBrandingService() throws Exception {
        assertThat(brandingService.getBranding().brandName()).isEqualTo("Tecton");

        mockMvc.perform(get("/api/v1/public/platform/branding"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.brandName").value("Tecton"));

        mockMvc.perform(get("/api/v1/backoffice/settings")
                .header("Authorization", superAdminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.key == 'platform.brand_name')].value").value("Tecton"));

        // PLATFORM_OPERATOR no puede modificar platform.brand_name
        mockMvc.perform(put("/api/v1/backoffice/settings/platform.brand_name")
                .header("Authorization", operatorToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"value": "Unauthorized Brand"}
                    """))
            .andExpect(status().isForbidden());

        // SUPERADMIN actualiza branding y se invalida caché
        mockMvc.perform(put("/api/v1/backoffice/settings/platform.brand_name")
                .header("Authorization", superAdminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"value": "Tecton Gastro OS"}
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.key").value("platform.brand_name"))
            .andExpect(jsonPath("$.value").value("Tecton Gastro OS"));

        assertThat(brandingService.getBranding().brandName()).isEqualTo("Tecton Gastro OS");

        mockMvc.perform(get("/api/v1/public/platform/branding"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.brandName").value("Tecton Gastro OS"));
    }
}
