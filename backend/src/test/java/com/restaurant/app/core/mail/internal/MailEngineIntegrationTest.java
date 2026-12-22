package com.restaurant.app.core.mail.internal;

import com.restaurant.app.core.mail.api.MailAdminService;
import com.restaurant.app.core.mail.api.MailAttemptStatus;
import com.restaurant.app.core.mail.api.MailMessageStatus;
import com.restaurant.app.core.mail.api.MailProviderType;
import com.restaurant.app.core.mail.api.MailTemplateCatalog;
import com.restaurant.app.core.mail.api.TransactionalMailRequestedEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.test.context.ActiveProfiles;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
class MailEngineIntegrationTest {

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    @Autowired
    private MailAdminService mailAdminService;

    @Autowired
    private MailMessageRepository messageRepository;

    @Autowired
    private MailDeliveryAttemptRepository attemptRepository;

    @Autowired
    private MailOutboxDispatcher dispatcher;

    @BeforeEach
    void setUp() {
        attemptRepository.deleteAll();
        messageRepository.deleteAll();
        mailAdminService.updateConfig(
            new MailAdminService.UpdateMailConfigRequest(
                true,
                MailProviderType.NOOP,
                "no-reply@tecton.work",
                "Tecton",
                null,
                null,
                587,
                null,
                null,
                true,
                true,
                true,
                null,
                300,
                4,
                60,
                3,
                3600
            ),
            null
        );
    }

    @Test
    void publishesEventEnqueuesIdempotentlyDispatchesAsyncAndAuditsAttempt() throws Exception {
        String idempotencyKey = "welcome-" + UUID.randomUUID();
        TransactionalMailRequestedEvent event = new TransactionalMailRequestedEvent(
            MailTemplateCatalog.CODE_ONBOARDING_WELCOME,
            "owner@demo.work",
            UUID.randomUUID(),
            Map.of(
                "ownerName", "Lucía",
                "tenantName", "Gimnasio Atlas",
                "verticalLabel", "Gimnasio",
                "loginUrl", "https://app.tecton.work/t/atlas"
            ),
            idempotencyKey
        );

        eventPublisher.publishEvent(event);
        eventPublisher.publishEvent(event);

        MailMessage message = awaitTerminalStatus(idempotencyKey);
        assertThat(messageRepository.count()).isEqualTo(1);
        assertThat(message.getStatus()).isEqualTo(MailMessageStatus.SENT);
        assertThat(message.getProvider()).isEqualTo(MailProviderType.NOOP);
        assertThat(message.getProviderMessageId()).startsWith("noop-");
        assertThat(message.getAttemptCount()).isEqualTo(1);

        MailAdminService.MailMessageDetailDto detail = mailAdminService.getMessageDetail(message.getId());
        assertThat(detail.attempts()).hasSize(1);
        assertThat(detail.attempts().getFirst().status()).isEqualTo(MailAttemptStatus.SUCCESS);
        assertThat(detail.retryAllowed()).isFalse();
        assertThat(detail.htmlBody()).contains("Gimnasio Atlas");

        MailAdminService.MailQueueStatsDto stats = mailAdminService.getQueueStats();
        assertThat(stats.sentToday()).isGreaterThanOrEqualTo(1);
    }

    @Test
    void redactsSecretBodyForPasswordResetAndBlocksManualRetry() throws Exception {
        String idempotencyKey = "reset-" + UUID.randomUUID();
        eventPublisher.publishEvent(new TransactionalMailRequestedEvent(
            MailTemplateCatalog.CODE_AUTH_PASSWORD_RESET,
            "user@demo.work",
            null,
            Map.of(
                "userName", "Pedro",
                "tenantName", "Tecton",
                "resetUrl", "https://app.tecton.work/auth/reset-password?token=super-secret-xyz",
                "expiresMinutes", "30"
            ),
            idempotencyKey
        ));

        MailMessage message = awaitTerminalStatus(idempotencyKey);
        assertThat(message.isContainsSecret()).isTrue();
        assertThat(message.getHtmlBody()).isEqualTo(MailOutboxDispatcher.REDACTED_LOG_NOTICE);

        MailAdminService.MailMessageDetailDto detail = mailAdminService.getMessageDetail(message.getId());
        assertThat(detail.htmlBody()).isEqualTo(MailOutboxDispatcher.REDACTED_LOG_NOTICE);
        assertThat(detail.htmlBody()).doesNotContain("super-secret-xyz");
        assertThat(detail.retryAllowed()).isFalse();

        assertThatThrownBy(() -> mailAdminService.retryMessage(message.getId()))
            .isInstanceOf(RuntimeException.class);
    }

    @Test
    void computesExponentialBackoffWithinConfiguredBoundsAndAppliesSandbox() throws Exception {
        assertThat(MailOutboxDispatcher.computeBackoffSeconds(1, 30, 3, 500)).isEqualTo(30);
        assertThat(MailOutboxDispatcher.computeBackoffSeconds(2, 30, 3, 500)).isEqualTo(90);
        assertThat(MailOutboxDispatcher.computeBackoffSeconds(3, 30, 3, 500)).isEqualTo(270);
        assertThat(MailOutboxDispatcher.computeBackoffSeconds(4, 30, 3, 500)).isEqualTo(500);

        mailAdminService.updateConfig(
            new MailAdminService.UpdateMailConfigRequest(
                true,
                MailProviderType.NOOP,
                "no-reply@tecton.work",
                "Tecton",
                null,
                null,
                587,
                null,
                null,
                false,
                true,
                true,
                "qa-inbox@tecton.work",
                300,
                5,
                45,
                2,
                1800
            ),
            null
        );

        String idempotencyKey = "sandbox-" + UUID.randomUUID();
        eventPublisher.publishEvent(new TransactionalMailRequestedEvent(
            MailTemplateCatalog.CODE_TEST_EMAIL,
            "real-client@example.com",
            null,
            Map.of("provider", "NOOP", "timestampUtc", "2026-12-22T01:00:00Z"),
            idempotencyKey
        ));

        MailMessage message = awaitTerminalStatus(idempotencyKey);
        assertThat(message.getRecipientEmail()).isEqualTo("real-client@example.com");
        assertThat(message.getEffectiveRecipientEmail()).isEqualTo("qa-inbox@tecton.work");
        assertThat(message.getSubject()).startsWith("[SANDBOX -> real-client@example.com]");

        Page<MailAdminService.MailMessageSummaryDto> search = mailAdminService.searchMessages(
            MailMessageStatus.SENT,
            MailTemplateCatalog.CODE_TEST_EMAIL,
            "qa-inbox",
            0,
            10
        );
        assertThat(search.getTotalElements()).isEqualTo(1);
    }

    @Test
    void updatesPreviewsAndResetsTemplatesWithCatalogValidation() {
        MailAdminService.MailTemplateDto updated = mailAdminService.updateTemplate(
            MailTemplateCatalog.CODE_ONBOARDING_WELCOME,
            new MailAdminService.UpdateMailTemplateRequest(
                "Bienvenida Custom",
                "Desc",
                "Hola {{tenantName}}",
                "<p>Bienvenido {{ownerName}} a {{tenantName}}</p>",
                "Bienvenido {{ownerName}}",
                true
            ),
            null
        );
        assertThat(updated.name()).isEqualTo("Bienvenida Custom");

        MailAdminService.MailTemplatePreviewResponse preview = mailAdminService.previewTemplate(
            MailTemplateCatalog.CODE_ONBOARDING_WELCOME,
            new MailAdminService.PreviewMailTemplateRequest(
                null,
                null,
                null,
                Map.of("ownerName", "Sofía")
            )
        );
        assertThat(preview.wrappedHtml()).contains("Sofía");

        MailAdminService.MailTemplateDto reset = mailAdminService.resetTemplate(MailTemplateCatalog.CODE_ONBOARDING_WELCOME, null);
        assertThat(reset.name()).isEqualTo("Bienvenida de Nuevo Negocio");
    }

    @Test
    void recordsDeliveryErrorAuditAndSchedulesRetryUntilMaxAttempts() {
        mailAdminService.updateConfig(
            new MailAdminService.UpdateMailConfigRequest(
                true,
                MailProviderType.SMTP,
                "no-reply@tecton.work",
                "Tecton",
                null,
                "127.0.0.1",
                1,
                "user",
                "secret-pass",
                false,
                true,
                true,
                null,
                300,
                2,
                30,
                2,
                600
            ),
            null
        );

        MailMessage msg = messageRepository.save(new MailMessage(
            null,
            MailTemplateCatalog.CODE_ONBOARDING_WELCOME,
            "fail@example.com",
            "fail@example.com",
            "Prueba fallo",
            "<p>Hola</p>",
            "Hola",
            false,
            2,
            "retry-audit-" + UUID.randomUUID()
        ));

        dispatcher.deliverMessage(msg.getId());
        MailAdminService.MailMessageDetailDto afterFirst = mailAdminService.getMessageDetail(msg.getId());
        assertThat(afterFirst.status()).isEqualTo(MailMessageStatus.RETRY_SCHEDULED);
        assertThat(afterFirst.attemptCount()).isEqualTo(1);
        assertThat(afterFirst.nextAttemptAt()).isNotNull();
        assertThat(afterFirst.attempts()).hasSize(1);
        assertThat(afterFirst.attempts().getFirst().status()).isEqualTo(MailAttemptStatus.TRANSIENT_ERROR);
        assertThat(afterFirst.attempts().getFirst().errorCode()).isNotBlank();
        assertThat(afterFirst.attempts().getFirst().errorMessage()).isNotBlank();

        dispatcher.deliverMessage(msg.getId());
        MailAdminService.MailMessageDetailDto afterSecond = mailAdminService.getMessageDetail(msg.getId());
        assertThat(afterSecond.status()).isEqualTo(MailMessageStatus.FAILED);
        assertThat(afterSecond.attemptCount()).isEqualTo(2);
        assertThat(afterSecond.attempts()).hasSize(2);
        assertThat(afterSecond.retryAllowed()).isTrue();
    }

    private MailMessage awaitTerminalStatus(String idempotencyKey) throws InterruptedException {
        long deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
        while (System.nanoTime() < deadline) {
            MailMessage found = messageRepository.findByIdempotencyKey(idempotencyKey).orElse(null);
            if (found != null && (found.getStatus() == MailMessageStatus.SENT
                || found.getStatus() == MailMessageStatus.FAILED
                || found.getStatus() == MailMessageStatus.CANCELLED)) {
                return found;
            }
            Thread.sleep(50);
        }
        MailMessage current = messageRepository.findByIdempotencyKey(idempotencyKey).orElseThrow();
        dispatcher.deliverMessage(current.getId());
        return messageRepository.findByIdempotencyKey(idempotencyKey).orElseThrow();
    }
}
