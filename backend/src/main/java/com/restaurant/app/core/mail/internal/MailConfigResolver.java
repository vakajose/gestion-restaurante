package com.restaurant.app.core.mail.internal;

import com.restaurant.app.core.mail.api.MailProviderType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Locale;

/**
 * Resuelve la configuración efectiva del motor de correo combinando la fila de BD
 * ({@code mail_provider_config}) con respaldos Twelve-Factor de entorno ({@code APP_MAIL_*}).
 */
@Component
class MailConfigResolver {

    private final MailProviderConfigRepository configRepository;
    private final MailCredentialCrypto crypto;

    private final boolean envEnabled;
    private final MailProviderType envProvider;
    private final String envFromAddress;
    private final String envFromName;
    private final String envSmtpHost;
    private final int envSmtpPort;
    private final String envSmtpUsername;
    private final String envSmtpPassword;
    private final String envSandboxRecipient;

    MailConfigResolver(
        MailProviderConfigRepository configRepository,
        MailCredentialCrypto crypto,
        @Value("${app.mail.enabled:true}") boolean envEnabled,
        @Value("${app.mail.provider:NOOP}") String envProvider,
        @Value("${app.mail.from-address:no-reply@tecton.work}") String envFromAddress,
        @Value("${app.mail.from-name:Tecton}") String envFromName,
        @Value("${app.mail.smtp.host:}") String envSmtpHost,
        @Value("${app.mail.smtp.port:587}") int envSmtpPort,
        @Value("${app.mail.smtp.username:}") String envSmtpUsername,
        @Value("${app.mail.smtp.password:}") String envSmtpPassword,
        @Value("${app.mail.sandbox-override-recipient:}") String envSandboxRecipient
    ) {
        this.configRepository = configRepository;
        this.crypto = crypto;
        this.envEnabled = envEnabled;
        this.envProvider = parseProvider(envProvider, MailProviderType.NOOP);
        this.envFromAddress = envFromAddress;
        this.envFromName = envFromName;
        this.envSmtpHost = envSmtpHost;
        this.envSmtpPort = envSmtpPort;
        this.envSmtpUsername = envSmtpUsername;
        this.envSmtpPassword = envSmtpPassword;
        this.envSandboxRecipient = envSandboxRecipient;
    }

    MailProviderConfig loadOrCreateEntity() {
        return configRepository.findById((short) 1)
            .orElseGet(() -> {
                MailProviderConfig cfg = MailProviderConfig.defaultSingleton();
                cfg.setEnabled(envEnabled);
                cfg.setProvider(envProvider);
                if (hasText(envFromAddress)) {
                    cfg.setFromAddress(envFromAddress.trim());
                }
                if (hasText(envFromName)) {
                    cfg.setFromName(envFromName.trim());
                }
                if (hasText(envSmtpHost)) {
                    cfg.setSmtpHost(envSmtpHost.trim());
                }
                if (envSmtpPort >= 1 && envSmtpPort <= 65535) {
                    cfg.setSmtpPort(envSmtpPort);
                }
                if (hasText(envSmtpUsername)) {
                    cfg.setSmtpUsername(envSmtpUsername.trim());
                }
                if (hasText(envSmtpPassword)) {
                    cfg.setSmtpPasswordEncrypted(crypto.encrypt(envSmtpPassword));
                }
                if (hasText(envSandboxRecipient)) {
                    cfg.setSandboxOverrideRecipient(envSandboxRecipient.trim());
                }
                return configRepository.save(cfg);
            });
    }

    MailProviderStrategy.EffectiveConfig resolveEffective() {
        MailProviderConfig entity = loadOrCreateEntity();
        String host = hasText(entity.getSmtpHost()) ? entity.getSmtpHost().trim() : trimOrNull(envSmtpHost);
        String username = hasText(entity.getSmtpUsername()) ? entity.getSmtpUsername().trim() : trimOrNull(envSmtpUsername);
        String plainPassword = hasText(entity.getSmtpPasswordEncrypted())
            ? crypto.decrypt(entity.getSmtpPasswordEncrypted())
            : trimOrNull(envSmtpPassword);
        String sandbox = hasText(entity.getSandboxOverrideRecipient())
            ? entity.getSandboxOverrideRecipient().trim()
            : trimOrNull(envSandboxRecipient);

        return new MailProviderStrategy.EffectiveConfig(
            entity.isEnabled(),
            entity.getProvider(),
            hasText(entity.getFromAddress()) ? entity.getFromAddress().trim() : envFromAddress,
            hasText(entity.getFromName()) ? entity.getFromName().trim() : envFromName,
            trimOrNull(entity.getReplyTo()),
            host,
            entity.getSmtpPort(),
            username,
            plainPassword,
            entity.isSmtpAuth(),
            entity.isSmtpStarttls(),
            sandbox,
            entity.getDailyQuotaLimit(),
            entity.getRetryMaxAttempts(),
            entity.getRetryInitialDelaySeconds(),
            entity.getRetryBackoffMultiplier(),
            entity.getRetryMaxDelaySeconds()
        );
    }

    private static MailProviderType parseProvider(String raw, MailProviderType fallback) {
        if (!hasText(raw)) {
            return fallback;
        }
        try {
            return MailProviderType.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return fallback;
        }
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private static String trimOrNull(String value) {
        return hasText(value) ? value.trim() : null;
    }
}
