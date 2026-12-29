package com.restaurant.app.core.mail.api;

import org.springframework.data.domain.Page;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Contrato público administrativo para operar el motor de correo desde Backoffice.
 */
public interface MailAdminService {

    record MailConfigDto(
        boolean enabled,
        MailProviderType provider,
        String fromAddress,
        String fromName,
        String replyTo,
        String smtpHost,
        int smtpPort,
        String smtpUsername,
        boolean hasPassword,
        boolean smtpAuth,
        boolean smtpStarttls,
        String sandboxOverrideRecipient,
        int dailyQuotaLimit,
        int retryMaxAttempts,
        int retryInitialDelaySeconds,
        int retryBackoffMultiplier,
        int retryMaxDelaySeconds,
        Instant updatedAt,
        UUID updatedBy
    ) {
    }

    record UpdateMailConfigRequest(
        boolean enabled,
        MailProviderType provider,
        String fromAddress,
        String fromName,
        String replyTo,
        String smtpHost,
        int smtpPort,
        String smtpUsername,
        String smtpPassword,
        boolean clearPassword,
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

    record MailTemplateCatalogEntryDto(
        String code,
        String defaultName,
        String defaultDescription,
        boolean redactBodyInLog,
        List<MailTemplateCatalog.VariableDefinition> variables
    ) {
        public MailTemplateCatalogEntryDto {
            variables = variables == null ? List.of() : List.copyOf(variables);
        }
    }

    record MailTemplateDto(
        String code,
        String name,
        String description,
        String subjectTemplate,
        String htmlBody,
        String textBody,
        boolean active,
        boolean redactBodyInLog,
        List<MailTemplateCatalog.VariableDefinition> variables,
        Instant updatedAt,
        UUID updatedBy
    ) {
        public MailTemplateDto {
            variables = variables == null ? List.of() : List.copyOf(variables);
        }
    }

    record UpdateMailTemplateRequest(
        String name,
        String description,
        String subjectTemplate,
        String htmlBody,
        String textBody,
        boolean active
    ) {
    }

    record PreviewMailTemplateRequest(
        String subjectTemplate,
        String htmlBody,
        String textBody,
        Map<String, String> sampleVariables
    ) {
        public PreviewMailTemplateRequest {
            sampleVariables = sampleVariables == null ? Map.of() : Map.copyOf(sampleVariables);
        }
    }

    record MailTemplatePreviewResponse(
        String subject,
        String wrappedHtml,
        String textBody,
        List<String> unknownVariables
    ) {
        public MailTemplatePreviewResponse {
            unknownVariables = unknownVariables == null ? List.of() : List.copyOf(unknownVariables);
        }
    }

    record MailMessageSummaryDto(
        UUID id,
        UUID tenantId,
        String templateCode,
        String recipientEmail,
        String effectiveRecipientEmail,
        String subject,
        boolean containsSecret,
        MailMessageStatus status,
        MailProviderType provider,
        String providerMessageId,
        int attemptCount,
        int maxAttempts,
        Instant nextAttemptAt,
        Instant sentAt,
        String lastError,
        Instant createdAt,
        Instant updatedAt
    ) {
    }

    record MailDeliveryAttemptDto(
        UUID id,
        int attemptNumber,
        MailProviderType provider,
        MailAttemptStatus status,
        String providerMessageId,
        String errorCode,
        String errorMessage,
        long durationMs,
        Instant attemptedAt
    ) {
    }

    record MailMessageDetailDto(
        UUID id,
        UUID tenantId,
        String templateCode,
        String recipientEmail,
        String effectiveRecipientEmail,
        String subject,
        String htmlBody,
        String textBody,
        boolean containsSecret,
        boolean retryAllowed,
        MailMessageStatus status,
        MailProviderType provider,
        String providerMessageId,
        int attemptCount,
        int maxAttempts,
        Instant nextAttemptAt,
        Instant sentAt,
        String lastError,
        Instant createdAt,
        Instant updatedAt,
        List<MailDeliveryAttemptDto> attempts
    ) {
        public MailMessageDetailDto {
            attempts = attempts == null ? List.of() : List.copyOf(attempts);
        }
    }

    record MailQueueStatsDto(
        long sentToday,
        int dailyQuotaLimit,
        int quotaPercent,
        long queuedOrRetrying,
        long failedLast24h
    ) {
    }

    record MailTestResultDto(
        boolean success,
        MailProviderType provider,
        String recipientEmail,
        String effectiveRecipientEmail,
        String providerMessageId,
        String errorCode,
        String detail,
        long durationMs,
        Instant testedAt
    ) {
    }

    MailConfigDto getConfig();

    MailConfigDto updateConfig(UpdateMailConfigRequest request, UUID platformAdminId);

    MailTestResultDto sendTestEmail(String recipientEmail);

    List<MailTemplateCatalogEntryDto> listCatalog();

    List<MailTemplateDto> listTemplates();

    MailTemplateDto updateTemplate(String code, UpdateMailTemplateRequest request, UUID platformAdminId);

    MailTemplateDto resetTemplate(String code, UUID platformAdminId);

    MailTemplatePreviewResponse previewTemplate(String code, PreviewMailTemplateRequest request);

    MailTestResultDto sendTemplateTestEmail(String code, String recipientEmail);

    Page<MailMessageSummaryDto> searchMessages(
        MailMessageStatus status,
        String templateCode,
        String recipient,
        int page,
        int size
    );

    MailMessageDetailDto getMessageDetail(UUID id);

    MailQueueStatsDto getQueueStats();

    MailMessageDetailDto retryMessage(UUID id);

    MailMessageDetailDto cancelMessage(UUID id);
}
