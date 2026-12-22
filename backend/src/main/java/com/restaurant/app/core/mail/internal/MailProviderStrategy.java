package com.restaurant.app.core.mail.internal;

import com.restaurant.app.core.mail.api.MailProviderType;

interface MailProviderStrategy {

    record EffectiveConfig(
        boolean enabled,
        MailProviderType provider,
        String fromAddress,
        String fromName,
        String replyTo,
        String smtpHost,
        int smtpPort,
        String smtpUsername,
        String smtpPasswordPlain,
        boolean smtpAuth,
        boolean smtpStarttls,
        String sandboxOverrideRecipient,
        int dailyQuotaLimit,
        int retryMaxAttempts,
        int retryInitialDelaySeconds,
        int retryBackoffMultiplier,
        int retryMaxDelaySeconds
    ) {
    }

    record MailSendPayload(
        String toEmail,
        String subject,
        String htmlBody,
        String textBody
    ) {
    }

    record DeliveryOutcome(
        boolean success,
        boolean permanentFailure,
        String providerMessageId,
        String errorCode,
        String errorMessage
    ) {
        static DeliveryOutcome ok(String providerMessageId) {
            return new DeliveryOutcome(true, false, providerMessageId, null, null);
        }

        static DeliveryOutcome transientError(String errorCode, String errorMessage) {
            return new DeliveryOutcome(false, false, null, errorCode, errorMessage);
        }

        static DeliveryOutcome permanentError(String errorCode, String errorMessage) {
            return new DeliveryOutcome(false, true, null, errorCode, errorMessage);
        }
    }

    MailProviderType supports();

    DeliveryOutcome send(EffectiveConfig config, MailSendPayload payload);
}
