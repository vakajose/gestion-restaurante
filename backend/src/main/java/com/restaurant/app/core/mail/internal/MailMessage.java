package com.restaurant.app.core.mail.internal;

import com.restaurant.app.core.mail.api.MailMessageStatus;
import com.restaurant.app.core.mail.api.MailProviderType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "mail_messages")
class MailMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id")
    private UUID tenantId;

    @Column(name = "template_code", nullable = false, length = 64)
    private String templateCode;

    @Column(name = "recipient_email", nullable = false, length = 255)
    private String recipientEmail;

    @Column(name = "effective_recipient_email", nullable = false, length = 255)
    private String effectiveRecipientEmail;

    @Column(name = "subject", nullable = false, length = 255)
    private String subject;

    @Column(name = "html_body", columnDefinition = "TEXT")
    private String htmlBody;

    @Column(name = "text_body", columnDefinition = "TEXT")
    private String textBody;

    @Column(name = "contains_secret", nullable = false)
    private boolean containsSecret;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 24)
    private MailMessageStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "provider", length = 20)
    private MailProviderType provider;

    @Column(name = "provider_message_id", length = 255)
    private String providerMessageId;

    @Column(name = "attempt_count", nullable = false)
    private int attemptCount;

    @Column(name = "max_attempts", nullable = false)
    private int maxAttempts;

    @Column(name = "next_attempt_at")
    private Instant nextAttemptAt;

    @Column(name = "sent_at")
    private Instant sentAt;

    @Column(name = "last_error", columnDefinition = "TEXT")
    private String lastError;

    @Column(name = "idempotency_key", length = 128)
    private String idempotencyKey;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected MailMessage() {
    }

    MailMessage(
        UUID tenantId,
        String templateCode,
        String recipientEmail,
        String effectiveRecipientEmail,
        String subject,
        String htmlBody,
        String textBody,
        boolean containsSecret,
        int maxAttempts,
        String idempotencyKey
    ) {
        Instant now = Instant.now();
        this.tenantId = tenantId;
        this.templateCode = templateCode;
        this.recipientEmail = recipientEmail;
        this.effectiveRecipientEmail = effectiveRecipientEmail;
        this.subject = subject;
        this.htmlBody = htmlBody;
        this.textBody = textBody;
        this.containsSecret = containsSecret;
        this.status = MailMessageStatus.QUEUED;
        this.attemptCount = 0;
        this.maxAttempts = maxAttempts;
        this.nextAttemptAt = now;
        this.idempotencyKey = idempotencyKey;
        this.createdAt = now;
        this.updatedAt = now;
    }

    UUID getId() { return id; }
    UUID getTenantId() { return tenantId; }
    String getTemplateCode() { return templateCode; }
    String getRecipientEmail() { return recipientEmail; }
    String getEffectiveRecipientEmail() { return effectiveRecipientEmail; }
    void setEffectiveRecipientEmail(String effectiveRecipientEmail) { this.effectiveRecipientEmail = effectiveRecipientEmail; }
    String getSubject() { return subject; }
    void setSubject(String subject) { this.subject = subject; }
    String getHtmlBody() { return htmlBody; }
    void setHtmlBody(String htmlBody) { this.htmlBody = htmlBody; }
    String getTextBody() { return textBody; }
    void setTextBody(String textBody) { this.textBody = textBody; }
    boolean isContainsSecret() { return containsSecret; }
    MailMessageStatus getStatus() { return status; }
    void setStatus(MailMessageStatus status) { this.status = status; }
    MailProviderType getProvider() { return provider; }
    void setProvider(MailProviderType provider) { this.provider = provider; }
    String getProviderMessageId() { return providerMessageId; }
    void setProviderMessageId(String providerMessageId) { this.providerMessageId = providerMessageId; }
    int getAttemptCount() { return attemptCount; }
    void setAttemptCount(int attemptCount) { this.attemptCount = attemptCount; }
    int getMaxAttempts() { return maxAttempts; }
    void setMaxAttempts(int maxAttempts) { this.maxAttempts = maxAttempts; }
    Instant getNextAttemptAt() { return nextAttemptAt; }
    void setNextAttemptAt(Instant nextAttemptAt) { this.nextAttemptAt = nextAttemptAt; }
    Instant getSentAt() { return sentAt; }
    void setSentAt(Instant sentAt) { this.sentAt = sentAt; }
    String getLastError() { return lastError; }
    void setLastError(String lastError) { this.lastError = lastError; }
    String getIdempotencyKey() { return idempotencyKey; }
    Instant getCreatedAt() { return createdAt; }
    Instant getUpdatedAt() { return updatedAt; }
    void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
