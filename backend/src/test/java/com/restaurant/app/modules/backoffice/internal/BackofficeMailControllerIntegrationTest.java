package com.restaurant.app.modules.backoffice.internal;

import com.restaurant.app.core.security.JwtService;
import com.restaurant.app.core.security.SystemPermissions;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class BackofficeMailControllerIntegrationTest {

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
    private PlatformAdmin operator;
    private String superAdminToken;
    private String operatorToken;
    private String tenantToken;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
            .apply(springSecurity())
            .build();

        String suffix = UUID.randomUUID().toString().substring(0, 8);
        superAdmin = adminRepository.save(new PlatformAdmin(
            "mail_sa_" + suffix,
            "mail_sa_" + suffix + "@platform.local",
            "Mail SA",
            passwordEncoder.encode("MailPass2026!"),
            false,
            PlatformRole.SUPERADMIN
        ));
        operator = adminRepository.save(new PlatformAdmin(
            "mail_op_" + suffix,
            "mail_op_" + suffix + "@platform.local",
            "Mail Op",
            passwordEncoder.encode("MailPass2026!"),
            false,
            PlatformRole.PLATFORM_OPERATOR
        ));

        superAdminToken = "Bearer " + platformJwtService.generateToken(superAdmin);
        operatorToken = "Bearer " + platformJwtService.generateToken(operator);
        tenantToken = "Bearer " + tenantJwtService.generateToken(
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
    void tearDown() {
        if (operator != null) {
            adminRepository.deleteById(operator.getId());
        }
        if (superAdmin != null) {
            adminRepository.deleteById(superAdmin.getId());
        }
    }

    @Test
    void enforcesRbacHidesSmtpPasswordAndSupportsMailBackofficeEndpoints() throws Exception {
        mockMvc.perform(get("/api/v1/backoffice/mail/config")
                .header(HttpHeaders.AUTHORIZATION, tenantToken))
            .andExpect(status().isUnauthorized());

        String configBody = """
            {
              "enabled": true,
              "provider": "NOOP",
              "fromAddress": "no-reply@tecton.work",
              "fromName": "Tecton",
              "replyTo": null,
              "smtpHost": "smtp-relay.brevo.com",
              "smtpPort": 587,
              "smtpUsername": "brevo-login",
              "smtpPassword": "ultra-secret-smtp-key",
              "clearPassword": false,
              "smtpAuth": true,
              "smtpStarttls": true,
              "sandboxOverrideRecipient": null,
              "dailyQuotaLimit": 300,
              "retryMaxAttempts": 5,
              "retryInitialDelaySeconds": 60,
              "retryBackoffMultiplier": 3,
              "retryMaxDelaySeconds": 3600
            }
            """;

        mockMvc.perform(put("/api/v1/backoffice/mail/config")
                .header(HttpHeaders.AUTHORIZATION, operatorToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(configBody))
            .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/v1/backoffice/mail/config")
                .header(HttpHeaders.AUTHORIZATION, superAdminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(configBody))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.hasPassword").value(true))
            .andExpect(jsonPath("$.retryMaxAttempts").value(5))
            .andExpect(content().string(not(containsString("ultra-secret-smtp-key"))));

        mockMvc.perform(post("/api/v1/backoffice/mail/test")
                .header(HttpHeaders.AUTHORIZATION, operatorToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"recipientEmail\":\"qa@tecton.work\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.success").value(true))
            .andExpect(jsonPath("$.provider").value("NOOP"));

        mockMvc.perform(get("/api/v1/backoffice/mail/templates")
                .header(HttpHeaders.AUTHORIZATION, operatorToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].code").exists());

        mockMvc.perform(get("/api/v1/backoffice/mail/messages/stats")
                .header(HttpHeaders.AUTHORIZATION, operatorToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.dailyQuotaLimit").value(300));
    }
}
