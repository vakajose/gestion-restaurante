package com.restaurant.app.core.mail.internal;

import com.restaurant.app.core.mail.api.MailAttemptStatus;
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
@Table(name = "mail_delivery_attempts")
class MailDeliveryAttempt {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "mail_message_id", nullable = false)
    private UUID mailMessageId;

    @Column(name = "attempt_number", nullable = false)
    private int attemptNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "provider", nullable = false, length = 20)
    private MailProviderType provider;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 24)
    private MailAttemptStatus status;

    @Column(name = "provider_message_id", length = 255)
    private String providerMessageId;

    @Column(name = "error_code", length = 80)
    private String errorCode;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "duration_ms", nullable = false)
    private long durationMs;

    @Column(name = "attempted_at", nullable = false)
    private Instant attemptedAt;

    protected MailDeliveryAttempt() {
    }

    MailDeliveryAttempt(
        UUID mailMessageId,
        int attemptNumber,
        MailProviderType provider,
        MailAttemptStatus status,
        String providerMessageId,
        String errorCode,
        String errorMessage,
        long durationMs
    ) {
        this.mailMessageId = mailMessageId;
        this.attemptNumber = attemptNumber;
        this.provider = provider;
        this.status = status;
        this.providerMessageId = providerMessageId;
        this.errorCode = errorCode;
        this.errorMessage = errorMessage;
        this.durationMs = durationMs;
        this.attemptedAt = Instant.now();
    }

    UUID getId() { return id; }
    UUID getMailMessageId() { return mailMessageId; }
    int getAttemptNumber() { return attemptNumber; }
    MailProviderType getProvider() { return provider; }
    MailAttemptStatus getStatus() { return status; }
    String getProviderMessageId() { return providerMessageId; }
    String getErrorCode() { return errorCode; }
    String getErrorMessage() { return errorMessage; }
    long getDurationMs() { return durationMs; }
    Instant getAttemptedAt() { return attemptedAt; }
}
