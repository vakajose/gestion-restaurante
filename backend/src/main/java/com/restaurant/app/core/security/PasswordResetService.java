package com.restaurant.app.core.security;

import com.restaurant.app.core.audit.api.AuditCategory;
import com.restaurant.app.core.audit.api.AuditSeverity;
import com.restaurant.app.core.audit.api.ImmediateSecurityAuditEvent;
import com.restaurant.app.core.audit.api.TenantAuditEvent;
import com.restaurant.app.core.common.domain.Tenant;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.core.common.repository.TenantRepository;
import com.restaurant.app.core.mail.api.MailTemplateCatalog;
import com.restaurant.app.core.mail.api.TransactionalMailRequestedEvent;
import com.restaurant.app.core.security.api.SessionPublicApi;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@Service
public class PasswordResetService {

    public static final String GENERIC_FORGOT_MESSAGE =
        "Si el correo ingresado está asociado a una cuenta activa, recibirás instrucciones para restablecer tu contraseña en los próximos minutos.";
    public static final String INVALID_TOKEN_MESSAGE =
        "El enlace de recuperación es inválido o ha expirado. Solicita uno nuevo.";
    private static final int MAX_ACCOUNTS_PER_RESET_REQUEST = 5;

    public record ForgotPasswordRequest(
        @NotBlank(message = "El correo electrónico es obligatorio")
        @Email(message = "Ingresa un correo electrónico válido")
        @Size(max = 120)
        String email,
        @Size(max = 60)
        String tenantIdentifier
    ) {
    }

    public record ForgotPasswordResponse(String message) {
    }

    public record ConfirmPasswordResetRequest(
        @NotBlank(message = "El token de recuperación es obligatorio")
        @Size(max = 256)
        String token,
        @NotBlank(message = "La nueva contraseña es obligatoria")
        @Size(min = 8, max = 128, message = "La contraseña debe tener entre 8 y 128 caracteres")
        String newPassword
    ) {
    }

    public record ConfirmPasswordResetResponse(String message, String tenantSlug) {
    }

    private final AppUserRepository appUserRepository;
    private final TenantRepository tenantRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final SessionPublicApi sessionPublicApi;
    private final ApplicationEventPublisher eventPublisher;
    private final String publicBaseUrl;
    private final long expirationMinutes;

    public PasswordResetService(
        AppUserRepository appUserRepository,
        TenantRepository tenantRepository,
        PasswordResetTokenRepository passwordResetTokenRepository,
        PasswordEncoder passwordEncoder,
        SessionPublicApi sessionPublicApi,
        ApplicationEventPublisher eventPublisher,
        @Value("${app.public-base-url:http://localhost:4200}") String publicBaseUrl,
        @Value("${app.security.password-reset.expiration-minutes:30}") long expirationMinutes
    ) {
        this.appUserRepository = appUserRepository;
        this.tenantRepository = tenantRepository;
        this.passwordResetTokenRepository = passwordResetTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.sessionPublicApi = sessionPublicApi;
        this.eventPublisher = eventPublisher;
        this.publicBaseUrl = stripTrailingSlash(publicBaseUrl);
        this.expirationMinutes = Math.max(5L, expirationMinutes);
    }

    @Transactional
    public ForgotPasswordResponse requestPasswordReset(
        ForgotPasswordRequest request,
        String clientIp,
        String userAgent
    ) {
        if (request == null || request.email() == null || request.email().isBlank()) {
            return new ForgotPasswordResponse(GENERIC_FORGOT_MESSAGE);
        }

        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        String tenantIdentifier = request.tenantIdentifier() != null ? request.tenantIdentifier().trim() : "";
        Instant now = Instant.now();

        List<UserTenantTarget> targets = resolveTargets(normalizedEmail, tenantIdentifier);
        for (UserTenantTarget target : targets) {
            issueResetTokenAndPublishMail(target.user(), target.tenant(), now, clientIp, userAgent);
        }

        return new ForgotPasswordResponse(GENERIC_FORGOT_MESSAGE);
    }

    @Transactional
    public ConfirmPasswordResetResponse confirmPasswordReset(
        ConfirmPasswordResetRequest request,
        String clientIp,
        String userAgent
    ) {
        if (request == null || request.token() == null || request.token().isBlank()) {
            throw new ValidationException(INVALID_TOKEN_MESSAGE);
        }
        String newPassword = request.newPassword();
        if (newPassword == null || newPassword.length() < 8 || newPassword.length() > 128) {
            throw new ValidationException("La contraseña debe tener entre 8 y 128 caracteres");
        }

        Instant now = Instant.now();
        String tokenHash = TokenHashSupport.computeSha256Hex(request.token().trim());
        PasswordResetToken resetToken = passwordResetTokenRepository.findByTokenHash(tokenHash)
            .orElseThrow(() -> new ValidationException(INVALID_TOKEN_MESSAGE));

        if (resetToken.getUsedAt() != null || !resetToken.getExpiresAt().isAfter(now)) {
            throw new ValidationException(INVALID_TOKEN_MESSAGE);
        }

        AppUser user = appUserRepository.findById(resetToken.getUserId())
            .orElseThrow(() -> new ValidationException(INVALID_TOKEN_MESSAGE));
        if (user.isDeleted() || !user.isActive()) {
            throw new ValidationException(INVALID_TOKEN_MESSAGE);
        }

        Tenant tenant = tenantRepository.findById(user.getTenantId())
            .orElseThrow(() -> new ValidationException(INVALID_TOKEN_MESSAGE));
        if (!tenant.isActive()) {
            throw new ValidationException(INVALID_TOKEN_MESSAGE);
        }

        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setMustChangePassword(false);
        appUserRepository.save(user);

        resetToken.setUsedAt(now);
        passwordResetTokenRepository.save(resetToken);
        passwordResetTokenRepository.invalidateActiveTokensForUser(user.getId(), now);

        sessionPublicApi.revokeAllUserSessions(user.getId());

        eventPublisher.publishEvent(new ImmediateSecurityAuditEvent(TenantAuditEvent.critical(
            tenant.getId(),
            user.getBranchId(),
            user.getId(),
            user.getUsername(),
            "PASSWORD_RESET_COMPLETED",
            AuditCategory.SECURITY,
            AuditSeverity.WARN,
            "USER",
            user.getId().toString(),
            Map.of("method", "EMAIL_TOKEN"),
            clientIp,
            userAgent
        )));

        return new ConfirmPasswordResetResponse(
            "Tu contraseña ha sido actualizada exitosamente. Ya puedes iniciar sesión.",
            tenant.getSlug()
        );
    }

    private List<UserTenantTarget> resolveTargets(String normalizedEmail, String tenantIdentifier) {
        if (!tenantIdentifier.isBlank()) {
            Optional<Tenant> tenantOpt = tenantRepository.findByIdentifier(tenantIdentifier)
                .filter(Tenant::isActive);
            if (tenantOpt.isEmpty()) {
                return List.of();
            }
            Tenant tenant = tenantOpt.get();
            return appUserRepository.findActiveByTenantIdAndEmail(tenant.getId(), normalizedEmail)
                .map(user -> List.of(new UserTenantTarget(user, tenant)))
                .orElseGet(List::of);
        }

        return appUserRepository.findActiveByEmail(normalizedEmail).stream()
            .map(user -> tenantRepository.findById(user.getTenantId())
                .filter(Tenant::isActive)
                .map(tenant -> new UserTenantTarget(user, tenant))
                .orElse(null))
            .filter(target -> target != null)
            .limit(MAX_ACCOUNTS_PER_RESET_REQUEST)
            .toList();
    }

    private void issueResetTokenAndPublishMail(
        AppUser user,
        Tenant tenant,
        Instant now,
        String clientIp,
        String userAgent
    ) {
        if (user.getEmail() == null || user.getEmail().isBlank()) {
            return;
        }

        passwordResetTokenRepository.invalidateActiveTokensForUser(user.getId(), now);

        String rawToken = TokenHashSupport.generateOpaqueToken();
        String tokenHash = TokenHashSupport.computeSha256Hex(rawToken);
        PasswordResetToken savedToken = passwordResetTokenRepository.save(new PasswordResetToken(
            tenant.getId(),
            user.getId(),
            tokenHash,
            TokenHashSupport.truncate(clientIp, null, 45),
            now.plus(Duration.ofMinutes(expirationMinutes))
        ));

        String resetUrl = publicBaseUrl + "/auth/reset-password?token=" + rawToken;
        String userName = (user.getFullName() != null && !user.getFullName().isBlank())
            ? user.getFullName().trim()
            : user.getUsername();

        eventPublisher.publishEvent(new TransactionalMailRequestedEvent(
            MailTemplateCatalog.CODE_AUTH_PASSWORD_RESET,
            user.getEmail().trim(),
            tenant.getId(),
            Map.of(
                "userName", userName,
                "tenantName", tenant.getLegalName(),
                "resetUrl", resetUrl,
                "expiresMinutes", String.valueOf(expirationMinutes)
            ),
            "pwd-reset:" + savedToken.getId()
        ));

        eventPublisher.publishEvent(new ImmediateSecurityAuditEvent(TenantAuditEvent.critical(
            tenant.getId(),
            user.getBranchId(),
            user.getId(),
            user.getUsername(),
            "PASSWORD_RESET_REQUESTED",
            AuditCategory.SECURITY,
            AuditSeverity.INFO,
            "USER",
            user.getId().toString(),
            Map.of("expiresMinutes", expirationMinutes),
            clientIp,
            userAgent
        )));
    }

    private static String stripTrailingSlash(String baseUrl) {
        if (baseUrl == null || baseUrl.isBlank()) {
            return "http://localhost:4200";
        }
        String trimmed = baseUrl.trim();
        while (trimmed.endsWith("/") && trimmed.length() > 1) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed;
    }

    private record UserTenantTarget(AppUser user, Tenant tenant) {
    }
}
