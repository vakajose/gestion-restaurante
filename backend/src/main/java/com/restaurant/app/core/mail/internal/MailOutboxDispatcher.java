package com.restaurant.app.core.mail.internal;

import com.restaurant.app.core.mail.api.MailAttemptStatus;
import com.restaurant.app.core.mail.api.MailMessageStatus;
import com.restaurant.app.core.mail.api.MailProviderType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Despachador asíncrono y worker de reintentos con backoff exponencial configurable.
 * Libera conexiones JDBC durante el envío SMTP/red ejecutando claim y persistencia en transacciones cortas.
 */
@Service
class MailOutboxDispatcher {

    static final String REDACTED_LOG_NOTICE = "[CONTENIDO_SENSIBLE_REDACTADO]";
    private static final Logger log = LoggerFactory.getLogger(MailOutboxDispatcher.class);
    private static final int WORKER_BATCH_SIZE = 20;

    private final MailMessageRepository messageRepository;
    private final MailDeliveryAttemptRepository attemptRepository;
    private final MailConfigResolver configResolver;
    private final Map<MailProviderType, MailProviderStrategy> strategies = new EnumMap<>(MailProviderType.class);
    private final TransactionTemplate txTemplate;

    MailOutboxDispatcher(
        MailMessageRepository messageRepository,
        MailDeliveryAttemptRepository attemptRepository,
        MailConfigResolver configResolver,
        List<MailProviderStrategy> availableStrategies,
        PlatformTransactionManager transactionManager
    ) {
        this.messageRepository = messageRepository;
        this.attemptRepository = attemptRepository;
        this.configResolver = configResolver;
        for (MailProviderStrategy strategy : availableStrategies) {
            this.strategies.put(strategy.supports(), strategy);
        }
        this.txTemplate = new TransactionTemplate(transactionManager);
    }

    @Async
    void dispatchAsync(UUID messageId) {
        deliverMessage(messageId);
    }

    @Scheduled(fixedDelayString = "${app.mail.worker-delay-ms:60000}")
    void processDueMessages() {
        List<UUID> dueIds = txTemplate.execute(status ->
            messageRepository.findDueMessages(
                List.of(MailMessageStatus.QUEUED, MailMessageStatus.RETRY_SCHEDULED),
                Instant.now(),
                PageRequest.of(0, WORKER_BATCH_SIZE)
            ).map(MailMessage::getId).getContent()
        );
        if (dueIds == null || dueIds.isEmpty()) {
            return;
        }
        for (UUID id : dueIds) {
            deliverMessage(id);
        }
    }

    void deliverMessage(UUID messageId) {
        if (messageId == null) {
            return;
        }

        ClaimedMessage claimed = txTemplate.execute(status -> claim(messageId));
        if (claimed == null) {
            return;
        }

        MailProviderStrategy.EffectiveConfig config = claimed.config();
        if (!config.enabled()) {
            txTemplate.executeWithoutResult(status -> markCancelled(messageId, "MAIL_DISABLED", "Motor de correo deshabilitado en Backoffice."));
            return;
        }

        MailProviderStrategy strategy = strategies.get(config.provider());
        if (strategy == null) {
            txTemplate.executeWithoutResult(status -> recordAttemptAndFinalize(
                messageId,
                config,
                MailProviderStrategy.DeliveryOutcome.permanentError("PROVIDER_NOT_FOUND", "No existe estrategia para " + config.provider()),
                0L
            ));
            return;
        }

        long startNanos = System.nanoTime();
        MailProviderStrategy.DeliveryOutcome outcome = strategy.send(
            config,
            new MailProviderStrategy.MailSendPayload(
                claimed.effectiveRecipient(),
                claimed.subject(),
                claimed.htmlBody(),
                claimed.textBody()
            )
        );
        long durationMs = Math.max(0L, (System.nanoTime() - startNanos) / 1_000_000L);

        txTemplate.executeWithoutResult(status -> recordAttemptAndFinalize(messageId, config, outcome, durationMs));
    }

    private ClaimedMessage claim(UUID messageId) {
        Instant now = Instant.now();
        int updated = messageRepository.claimForSending(messageId, now);
        if (updated == 0) {
            return null;
        }
        MailMessage message = messageRepository.findById(messageId).orElse(null);
        if (message == null) {
            return null;
        }
        MailProviderStrategy.EffectiveConfig config = configResolver.resolveEffective();
        String targetRecipient = message.getRecipientEmail();
        String effectiveSubject = message.getSubject();
        if (config.sandboxOverrideRecipient() != null && !config.sandboxOverrideRecipient().isBlank()) {
            String sandbox = config.sandboxOverrideRecipient().trim();
            if (!sandbox.equalsIgnoreCase(message.getRecipientEmail())) {
                targetRecipient = sandbox;
                String prefix = "[SANDBOX -> " + message.getRecipientEmail() + "] ";
                if (!effectiveSubject.startsWith(prefix)) {
                    effectiveSubject = truncate(prefix + effectiveSubject, 255);
                    message.setSubject(effectiveSubject);
                }
            }
        }
        message.setEffectiveRecipientEmail(targetRecipient);
        messageRepository.save(message);

        return new ClaimedMessage(
            targetRecipient,
            effectiveSubject,
            message.getHtmlBody(),
            message.getTextBody(),
            config
        );
    }

    private void markCancelled(UUID messageId, String code, String reason) {
        MailMessage message = messageRepository.findById(messageId).orElse(null);
        if (message == null) {
            return;
        }
        message.setStatus(MailMessageStatus.CANCELLED);
        message.setLastError(code + ": " + reason);
        message.setNextAttemptAt(null);
        message.setUpdatedAt(Instant.now());
        redactIfSecretTerminal(message);
        messageRepository.save(message);
    }

    private void recordAttemptAndFinalize(
        UUID messageId,
        MailProviderStrategy.EffectiveConfig config,
        MailProviderStrategy.DeliveryOutcome outcome,
        long durationMs
    ) {
        MailMessage message = messageRepository.findById(messageId).orElse(null);
        if (message == null) {
            return;
        }

        Instant now = Instant.now();
        int attemptNumber = message.getAttemptCount() + 1;
        message.setAttemptCount(attemptNumber);
        message.setProvider(config.provider());
        message.setUpdatedAt(now);

        MailAttemptStatus attemptStatus;
        if (outcome.success()) {
            attemptStatus = MailAttemptStatus.SUCCESS;
            message.setStatus(MailMessageStatus.SENT);
            message.setProviderMessageId(outcome.providerMessageId());
            message.setSentAt(now);
            message.setNextAttemptAt(null);
            message.setLastError(null);
            redactIfSecretTerminal(message);
        } else if (outcome.permanentFailure() || attemptNumber >= message.getMaxAttempts()) {
            attemptStatus = outcome.permanentFailure()
                ? MailAttemptStatus.PERMANENT_ERROR
                : MailAttemptStatus.TRANSIENT_ERROR;
            message.setStatus(MailMessageStatus.FAILED);
            message.setNextAttemptAt(null);
            message.setLastError(formatError(outcome));
            redactIfSecretTerminal(message);
            log.warn("Envío de correo {} marcado como FAILED tras {} intento(s): {}",
                messageId, attemptNumber, message.getLastError());
        } else {
            attemptStatus = MailAttemptStatus.TRANSIENT_ERROR;
            long delaySeconds = computeBackoffSeconds(
                attemptNumber,
                config.retryInitialDelaySeconds(),
                config.retryBackoffMultiplier(),
                config.retryMaxDelaySeconds()
            );
            message.setStatus(MailMessageStatus.RETRY_SCHEDULED);
            message.setNextAttemptAt(now.plus(Duration.ofSeconds(delaySeconds)));
            message.setLastError(formatError(outcome));
            log.info("Envío de correo {} reprogramado en {}s (intento {}/{}): {}",
                messageId, delaySeconds, attemptNumber, message.getMaxAttempts(), message.getLastError());
        }

        attemptRepository.save(new MailDeliveryAttempt(
            messageId,
            attemptNumber,
            config.provider(),
            attemptStatus,
            outcome.providerMessageId(),
            outcome.errorCode(),
            outcome.errorMessage(),
            durationMs
        ));
        messageRepository.save(message);
    }

    static long computeBackoffSeconds(
        int attemptNumber,
        int initialDelaySeconds,
        int multiplier,
        int maxDelaySeconds
    ) {
        long delay = Math.max(1L, initialDelaySeconds);
        int steps = Math.max(0, attemptNumber - 1);
        int mult = Math.max(1, multiplier);
        long cap = Math.max(delay, maxDelaySeconds);
        for (int i = 0; i < steps; i++) {
            if (delay >= cap) {
                return cap;
            }
            if (delay > cap / mult) {
                return cap;
            }
            delay *= mult;
        }
        return Math.min(delay, cap);
    }

    private static void redactIfSecretTerminal(MailMessage message) {
        if (message.isContainsSecret()) {
            message.setHtmlBody(REDACTED_LOG_NOTICE);
            message.setTextBody(REDACTED_LOG_NOTICE);
        }
    }

    private static String formatError(MailProviderStrategy.DeliveryOutcome outcome) {
        String code = outcome.errorCode() != null ? outcome.errorCode() : "ERROR";
        String msg = outcome.errorMessage() != null ? outcome.errorMessage() : "Error desconocido";
        return truncate(code + ": " + msg, 1000);
    }

    private static String truncate(String value, int maxLen) {
        if (value == null || value.length() <= maxLen) {
            return value;
        }
        return value.substring(0, maxLen);
    }

    private record ClaimedMessage(
        String effectiveRecipient,
        String subject,
        String htmlBody,
        String textBody,
        MailProviderStrategy.EffectiveConfig config
    ) {
    }
}
