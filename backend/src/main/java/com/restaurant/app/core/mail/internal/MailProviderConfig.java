package com.restaurant.app.core.mail.internal;

import com.restaurant.app.core.mail.api.MailProviderType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "mail_provider_config")
class MailProviderConfig {

    @Id
    private Short id = 1;

    @Column(name = "enabled", nullable = false)
    private boolean enabled = true;

    @Enumerated(EnumType.STRING)
    @Column(name = "provider", nullable = false, length = 20)
    private MailProviderType provider = MailProviderType.NOOP;

    @Column(name = "from_address", nullable = false, length = 255)
    private String fromAddress = "no-reply@tecton.work";

    @Column(name = "from_name", nullable = false, length = 120)
    private String fromName = "Tecton";

    @Column(name = "reply_to", length = 255)
    private String replyTo;

    @Column(name = "smtp_host", length = 255)
    private String smtpHost;

    @Column(name = "smtp_port", nullable = false)
    private int smtpPort = 587;

    @Column(name = "smtp_username", length = 255)
    private String smtpUsername;

    @Column(name = "smtp_password_encrypted", columnDefinition = "TEXT")
    private String smtpPasswordEncrypted;

    @Column(name = "smtp_auth", nullable = false)
    private boolean smtpAuth = true;

    @Column(name = "smtp_starttls", nullable = false)
    private boolean smtpStarttls = true;

    @Column(name = "sandbox_override_recipient", length = 255)
    private String sandboxOverrideRecipient;

    @Column(name = "daily_quota_limit", nullable = false)
    private int dailyQuotaLimit = 300;

    @Column(name = "retry_max_attempts", nullable = false)
    private int retryMaxAttempts = 4;

    @Column(name = "retry_initial_delay_seconds", nullable = false)
    private int retryInitialDelaySeconds = 60;

    @Column(name = "retry_backoff_multiplier", nullable = false)
    private int retryBackoffMultiplier = 3;

    @Column(name = "retry_max_delay_seconds", nullable = false)
    private int retryMaxDelaySeconds = 3600;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @Column(name = "updated_by")
    private UUID updatedBy;

    @Version
    private long version;

    protected MailProviderConfig() {
    }

    static MailProviderConfig defaultSingleton() {
        MailProviderConfig cfg = new MailProviderConfig();
        cfg.id = 1;
        return cfg;
    }

    Short getId() { return id; }
    boolean isEnabled() { return enabled; }
    void setEnabled(boolean enabled) { this.enabled = enabled; }
    MailProviderType getProvider() { return provider; }
    void setProvider(MailProviderType provider) { this.provider = provider; }
    String getFromAddress() { return fromAddress; }
    void setFromAddress(String fromAddress) { this.fromAddress = fromAddress; }
    String getFromName() { return fromName; }
    void setFromName(String fromName) { this.fromName = fromName; }
    String getReplyTo() { return replyTo; }
    void setReplyTo(String replyTo) { this.replyTo = replyTo; }
    String getSmtpHost() { return smtpHost; }
    void setSmtpHost(String smtpHost) { this.smtpHost = smtpHost; }
    int getSmtpPort() { return smtpPort; }
    void setSmtpPort(int smtpPort) { this.smtpPort = smtpPort; }
    String getSmtpUsername() { return smtpUsername; }
    void setSmtpUsername(String smtpUsername) { this.smtpUsername = smtpUsername; }
    String getSmtpPasswordEncrypted() { return smtpPasswordEncrypted; }
    void setSmtpPasswordEncrypted(String smtpPasswordEncrypted) { this.smtpPasswordEncrypted = smtpPasswordEncrypted; }
    boolean isSmtpAuth() { return smtpAuth; }
    void setSmtpAuth(boolean smtpAuth) { this.smtpAuth = smtpAuth; }
    boolean isSmtpStarttls() { return smtpStarttls; }
    void setSmtpStarttls(boolean smtpStarttls) { this.smtpStarttls = smtpStarttls; }
    String getSandboxOverrideRecipient() { return sandboxOverrideRecipient; }
    void setSandboxOverrideRecipient(String sandboxOverrideRecipient) { this.sandboxOverrideRecipient = sandboxOverrideRecipient; }
    int getDailyQuotaLimit() { return dailyQuotaLimit; }
    void setDailyQuotaLimit(int dailyQuotaLimit) { this.dailyQuotaLimit = dailyQuotaLimit; }
    int getRetryMaxAttempts() { return retryMaxAttempts; }
    void setRetryMaxAttempts(int retryMaxAttempts) { this.retryMaxAttempts = retryMaxAttempts; }
    int getRetryInitialDelaySeconds() { return retryInitialDelaySeconds; }
    void setRetryInitialDelaySeconds(int retryInitialDelaySeconds) { this.retryInitialDelaySeconds = retryInitialDelaySeconds; }
    int getRetryBackoffMultiplier() { return retryBackoffMultiplier; }
    void setRetryBackoffMultiplier(int retryBackoffMultiplier) { this.retryBackoffMultiplier = retryBackoffMultiplier; }
    int getRetryMaxDelaySeconds() { return retryMaxDelaySeconds; }
    void setRetryMaxDelaySeconds(int retryMaxDelaySeconds) { this.retryMaxDelaySeconds = retryMaxDelaySeconds; }
    Instant getUpdatedAt() { return updatedAt; }
    void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
    UUID getUpdatedBy() { return updatedBy; }
    void setUpdatedBy(UUID updatedBy) { this.updatedBy = updatedBy; }
}
