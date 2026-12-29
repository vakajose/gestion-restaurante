package com.restaurant.app.core.security;

import com.restaurant.app.core.common.domain.Branch;
import com.restaurant.app.core.common.domain.Tenant;
import com.restaurant.app.core.common.repository.BranchRepository;
import com.restaurant.app.core.common.repository.TenantRepository;
import com.restaurant.app.core.mail.api.MailTemplateCatalog;
import com.restaurant.app.core.mail.api.TransactionalMailRequestedEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.net.URI;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@RecordApplicationEvents
class PasswordResetIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private BranchRepository branchRepository;

    @Autowired
    private AppUserRepository appUserRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ApplicationEvents applicationEvents;

    private MockMvc mockMvc;
    private Tenant tenant;
    private AppUser user;
    private String rawEmail;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders
            .webAppContextSetup(context)
            .apply(springSecurity())
            .build();

        String suffix = UUID.randomUUID().toString().substring(0, 8);
        tenant = tenantRepository.save(new Tenant("Empresa Reset " + suffix, null, "reset-" + suffix));
        Branch branch = branchRepository.save(new Branch(tenant.getId(), "Central", "America/La_Paz"));
        rawEmail = "recover." + suffix + "@tecton.work";

        AppUser draft = new AppUser(
            tenant.getId(),
            branch.getId(),
            "usr_" + suffix,
            rawEmail,
            passwordEncoder.encode("OldSecret123!"),
            "ADMIN_TENANT"
        );
        draft.setFullName("Ana Recuperación");
        draft.setMustChangePassword(true);
        user = appUserRepository.save(draft);
    }

    @Test
    @DisplayName("POST /api/v1/auth/forgot-password mantiene anti-enumeración para correos o empresas inexistentes")
    void forgotPasswordAntiEnumerationForUnknownEmailOrTenant() throws Exception {
        mockMvc.perform(post("/api/v1/auth/forgot-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "email": "noexiste.9999@tecton.work",
                        "tenantIdentifier": "empresa-fantasma"
                    }
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.message").value(PasswordResetService.GENERIC_FORGOT_MESSAGE));

        Integer tokenCount = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM password_reset_tokens WHERE user_id = ?",
            Integer.class,
            user.getId()
        );
        assertThat(tokenCount).isZero();
        assertThat(applicationEvents.stream(TransactionalMailRequestedEvent.class).toList()).isEmpty();
    }

    @Test
    @DisplayName("Flujo completo forgot -> token SHA-256 -> reset invalida sesiones previas y bloquea replay")
    void completePasswordResetFlowAndReplayProtection() throws Exception {
        // 1. Login inicial crea al menos un refresh token activo
        mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "tenantIdentifier": "%s",
                        "login": "%s",
                        "password": "OldSecret123!"
                    }
                    """.formatted(tenant.getSlug(), user.getUsername())))
            .andExpect(status().isOk());

        assertThat(refreshTokenRepository.findByUserIdAndRevokedAtIsNullOrderByCreatedAtDesc(user.getId()))
            .isNotEmpty();

        // 2. Primera solicitud de recuperación emite token y encola correo AUTH_PASSWORD_RESET
        mockMvc.perform(post("/api/v1/auth/forgot-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "email": "%s",
                        "tenantIdentifier": "%s"
                    }
                    """.formatted(rawEmail.toUpperCase(), tenant.getSlug())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.message").value(PasswordResetService.GENERIC_FORGOT_MESSAGE));

        // 3. Segunda solicitud invalida el token previo y genera uno nuevo
        mockMvc.perform(post("/api/v1/auth/forgot-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "email": "%s"
                    }
                    """.formatted(rawEmail)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.message").value(PasswordResetService.GENERIC_FORGOT_MESSAGE));

        List<TransactionalMailRequestedEvent> mailEvents = applicationEvents
            .stream(TransactionalMailRequestedEvent.class)
            .filter(e -> MailTemplateCatalog.CODE_AUTH_PASSWORD_RESET.equals(e.templateCode()))
            .toList();
        assertThat(mailEvents).hasSize(2);

        String firstToken = extractTokenFromResetUrl(mailEvents.get(0).variables().get("resetUrl"));
        String latestToken = extractTokenFromResetUrl(mailEvents.get(1).variables().get("resetUrl"));
        assertThat(latestToken).isNotBlank().isNotEqualTo(firstToken);

        // El hash se guarda en SHA-256 (nunca el token en claro)
        Integer rawLeakCount = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM password_reset_tokens WHERE token_hash = ?",
            Integer.class,
            latestToken
        );
        assertThat(rawLeakCount).isZero();

        Integer mailRowCount = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM mail_messages WHERE tenant_id = ? AND template_code = ? AND contains_secret = TRUE",
            Integer.class,
            tenant.getId(),
            MailTemplateCatalog.CODE_AUTH_PASSWORD_RESET
        );
        assertThat(mailRowCount).isEqualTo(2);

        // El primer token ya fue invalidado y debe fallar
        mockMvc.perform(post("/api/v1/auth/reset-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "token": "%s",
                        "newPassword": "NewPassword2026!"
                    }
                    """.formatted(firstToken)))
            .andExpect(status().isBadRequest());

        // 4. Confirmar cambio con el token vigente
        mockMvc.perform(post("/api/v1/auth/reset-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "token": "%s",
                        "newPassword": "NewPassword2026!"
                    }
                    """.formatted(latestToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.tenantSlug").value(tenant.getSlug()))
            .andExpect(jsonPath("$.message").isString());

        // Sesiones previas revocadas y mustChangePassword limpiado
        assertThat(refreshTokenRepository.findByUserIdAndRevokedAtIsNullOrderByCreatedAtDesc(user.getId()))
            .isEmpty();
        AppUser updatedUser = appUserRepository.findById(user.getId()).orElseThrow();
        assertThat(updatedUser.isMustChangePassword()).isFalse();

        // Login con clave vieja falla, con clave nueva funciona
        mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "tenantIdentifier": "%s",
                        "login": "%s",
                        "password": "OldSecret123!"
                    }
                    """.formatted(tenant.getSlug(), user.getUsername())))
            .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "tenantIdentifier": "%s",
                        "login": "%s",
                        "password": "NewPassword2026!"
                    }
                    """.formatted(tenant.getSlug(), user.getUsername())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.user.mustChangePassword").value(false));

        // 5. Reutilización del mismo token (replay) rechazada
        mockMvc.perform(post("/api/v1/auth/reset-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "token": "%s",
                        "newPassword": "AnotherPassword9!"
                    }
                    """.formatted(latestToken)))
            .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /api/v1/auth/reset-password rechaza token expirado y contraseña corta")
    void resetPasswordRejectsExpiredTokenAndShortPassword() throws Exception {
        mockMvc.perform(post("/api/v1/auth/forgot-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "email": "%s",
                        "tenantIdentifier": "%s"
                    }
                    """.formatted(rawEmail, tenant.getSlug())))
            .andExpect(status().isOk());

        TransactionalMailRequestedEvent mailEvent = applicationEvents
            .stream(TransactionalMailRequestedEvent.class)
            .findFirst()
            .orElseThrow();
        String rawToken = extractTokenFromResetUrl(mailEvent.variables().get("resetUrl"));

        // Expirar token manualmente en BD
        jdbcTemplate.update(
            "UPDATE password_reset_tokens SET expires_at = ? WHERE user_id = ?",
            Timestamp.from(Instant.now().minus(5, ChronoUnit.MINUTES)),
            user.getId()
        );

        mockMvc.perform(post("/api/v1/auth/reset-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "token": "%s",
                        "newPassword": "ValidNewPassword1"
                    }
                    """.formatted(rawToken)))
            .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/auth/reset-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "token": "%s",
                        "newPassword": "short"
                    }
                    """.formatted(rawToken)))
            .andExpect(status().isBadRequest());
    }

    private static String extractTokenFromResetUrl(String resetUrl) {
        assertThat(resetUrl).isNotBlank();
        URI uri = URI.create(resetUrl);
        String query = uri.getQuery();
        assertThat(query).contains("token=");
        for (String param : query.split("&")) {
            if (param.startsWith("token=")) {
                return param.substring("token=".length());
            }
        }
        throw new AssertionError("No token query parameter in resetUrl: " + resetUrl);
    }
}
