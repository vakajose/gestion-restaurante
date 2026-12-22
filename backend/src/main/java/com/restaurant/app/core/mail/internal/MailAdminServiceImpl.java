package com.restaurant.app.core.mail.internal;

import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.config.api.PlatformSettingsService;
import com.restaurant.app.core.mail.api.MailAdminService;
import com.restaurant.app.core.mail.api.MailMessageStatus;
import com.restaurant.app.core.mail.api.MailProviderType;
import com.restaurant.app.core.mail.api.MailTemplateCatalog;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
class MailAdminServiceImpl implements MailAdminService {

    private static final Pattern EMAIL_PATTERN =
        Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final String KEY_BRAND_NAME = "platform.brand_name";

    private final MailProviderConfigRepository configRepository;
    private final MailTemplateRepository templateRepository;
    private final MailMessageRepository messageRepository;
    private final MailDeliveryAttemptRepository attemptRepository;
    private final MailConfigResolver configResolver;
    private final MailCredentialCrypto crypto;
    private final SafeMailTemplateRenderer renderer;
    private final MailOutboxDispatcher dispatcher;
    private final PlatformSettingsService platformSettingsService;
    private final Map<MailProviderType, MailProviderStrategy> strategies = new EnumMap<>(MailProviderType.class);

    MailAdminServiceImpl(
        MailProviderConfigRepository configRepository,
        MailTemplateRepository templateRepository,
        MailMessageRepository messageRepository,
        MailDeliveryAttemptRepository attemptRepository,
        MailConfigResolver configResolver,
        MailCredentialCrypto crypto,
        SafeMailTemplateRenderer renderer,
        MailOutboxDispatcher dispatcher,
        PlatformSettingsService platformSettingsService,
        List<MailProviderStrategy> availableStrategies
    ) {
        this.configRepository = configRepository;
        this.templateRepository = templateRepository;
        this.messageRepository = messageRepository;
        this.attemptRepository = attemptRepository;
        this.configResolver = configResolver;
        this.crypto = crypto;
        this.renderer = renderer;
        this.dispatcher = dispatcher;
        this.platformSettingsService = platformSettingsService;
        for (MailProviderStrategy strategy : availableStrategies) {
            this.strategies.put(strategy.supports(), strategy);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public MailConfigDto getConfig() {
        MailProviderConfig entity = configResolver.loadOrCreateEntity();
        return toConfigDto(entity);
    }

    @Override
    @Transactional
    public MailConfigDto updateConfig(UpdateMailConfigRequest request, UUID platformAdminId) {
        if (request == null) {
            throw new BusinessRuleException("Solicitud de configuración de correo requerida.");
        }
        validateConfigRequest(request);

        MailProviderConfig entity = configResolver.loadOrCreateEntity();
        entity.setEnabled(request.enabled());
        entity.setProvider(request.provider());
        entity.setFromAddress(request.fromAddress().trim());
        entity.setFromName(request.fromName().trim());
        entity.setReplyTo(trimOrNull(request.replyTo()));
        entity.setSmtpHost(trimOrNull(request.smtpHost()));
        entity.setSmtpPort(request.smtpPort());
        entity.setSmtpUsername(trimOrNull(request.smtpUsername()));
        if (request.clearPassword()) {
            entity.setSmtpPasswordEncrypted(null);
        } else if (request.smtpPassword() != null && !request.smtpPassword().isBlank()) {
            entity.setSmtpPasswordEncrypted(crypto.encrypt(request.smtpPassword()));
        }
        entity.setSmtpAuth(request.smtpAuth());
        entity.setSmtpStarttls(request.smtpStarttls());
        entity.setSandboxOverrideRecipient(trimOrNull(request.sandboxOverrideRecipient()));
        entity.setDailyQuotaLimit(request.dailyQuotaLimit());
        entity.setRetryMaxAttempts(request.retryMaxAttempts());
        entity.setRetryInitialDelaySeconds(request.retryInitialDelaySeconds());
        entity.setRetryBackoffMultiplier(request.retryBackoffMultiplier());
        entity.setRetryMaxDelaySeconds(request.retryMaxDelaySeconds());
        entity.setUpdatedAt(Instant.now());
        entity.setUpdatedBy(platformAdminId);

        MailProviderConfig saved = configRepository.save(entity);
        return toConfigDto(saved);
    }

    @Override
    public MailTestResultDto sendTestEmail(String recipientEmail) {
        return sendTemplateTestEmail(MailTemplateCatalog.CODE_TEST_EMAIL, recipientEmail);
    }

    @Override
    @Transactional(readOnly = true)
    public List<MailTemplateCatalogEntryDto> listCatalog() {
        return MailTemplateCatalog.allEntries().stream()
            .map(entry -> new MailTemplateCatalogEntryDto(
                entry.code(),
                entry.defaultName(),
                entry.defaultDescription(),
                entry.redactBodyInLog(),
                entry.variables()
            ))
            .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<MailTemplateDto> listTemplates() {
        return MailTemplateCatalog.allEntries().stream()
            .map(catalog -> {
                MailTemplate entity = templateRepository.findById(catalog.code()).orElse(null);
                return toTemplateDto(catalog, entity);
            })
            .toList();
    }

    @Override
    @Transactional
    public MailTemplateDto updateTemplate(String code, UpdateMailTemplateRequest request, UUID platformAdminId) {
        MailTemplateCatalog.CatalogEntry catalog = requireCatalogEntry(code);
        if (request == null) {
            throw new BusinessRuleException("Los datos de la plantilla son obligatorios.");
        }
        if (isBlank(request.name())) {
            throw new BusinessRuleException("El nombre de la plantilla es obligatorio.");
        }
        if (isBlank(request.subjectTemplate())) {
            throw new BusinessRuleException("El asunto de la plantilla es obligatorio.");
        }
        if (isBlank(request.htmlBody())) {
            throw new BusinessRuleException("El cuerpo HTML de la plantilla es obligatorio.");
        }

        List<String> unknown = renderer.findUnknownVariables(
            catalog,
            request.subjectTemplate(),
            request.htmlBody(),
            request.textBody()
        );
        if (!unknown.isEmpty()) {
            throw new BusinessRuleException("Variables no permitidas en plantilla " + catalog.code() + ": " + String.join(", ", unknown));
        }

        MailTemplate entity = templateRepository.findById(catalog.code())
            .orElseGet(() -> new MailTemplate(
                catalog.code(),
                catalog.defaultName(),
                catalog.defaultDescription(),
                catalog.defaultSubjectTemplate(),
                catalog.defaultHtmlBody(),
                catalog.defaultTextBody(),
                true
            ));

        entity.setName(request.name().trim());
        entity.setDescription(trimOrNull(request.description()));
        entity.setSubjectTemplate(request.subjectTemplate().trim());
        entity.setHtmlBody(request.htmlBody());
        entity.setTextBody(trimOrNull(request.textBody()));
        entity.setActive(request.active());
        entity.setUpdatedAt(Instant.now());
        entity.setUpdatedBy(platformAdminId);

        MailTemplate saved = templateRepository.save(entity);
        return toTemplateDto(catalog, saved);
    }

    @Override
    @Transactional
    public MailTemplateDto resetTemplate(String code, UUID platformAdminId) {
        MailTemplateCatalog.CatalogEntry catalog = requireCatalogEntry(code);
        MailTemplate entity = templateRepository.findById(catalog.code())
            .orElseGet(() -> new MailTemplate(
                catalog.code(),
                catalog.defaultName(),
                catalog.defaultDescription(),
                catalog.defaultSubjectTemplate(),
                catalog.defaultHtmlBody(),
                catalog.defaultTextBody(),
                true
            ));

        entity.setName(catalog.defaultName());
        entity.setDescription(catalog.defaultDescription());
        entity.setSubjectTemplate(catalog.defaultSubjectTemplate());
        entity.setHtmlBody(catalog.defaultHtmlBody());
        entity.setTextBody(catalog.defaultTextBody());
        entity.setActive(true);
        entity.setUpdatedAt(Instant.now());
        entity.setUpdatedBy(platformAdminId);

        MailTemplate saved = templateRepository.save(entity);
        return toTemplateDto(catalog, saved);
    }

    @Override
    @Transactional(readOnly = true)
    public MailTemplatePreviewResponse previewTemplate(String code, PreviewMailTemplateRequest request) {
        MailTemplateCatalog.CatalogEntry catalog = requireCatalogEntry(code);
        MailTemplate stored = templateRepository.findById(catalog.code()).orElse(null);

        String subjectTpl = (request != null && !isBlank(request.subjectTemplate()))
            ? request.subjectTemplate()
            : (stored != null ? stored.getSubjectTemplate() : catalog.defaultSubjectTemplate());
        String htmlTpl = (request != null && !isBlank(request.htmlBody()))
            ? request.htmlBody()
            : (stored != null ? stored.getHtmlBody() : catalog.defaultHtmlBody());
        String textTpl = (request != null && request.textBody() != null)
            ? request.textBody()
            : (stored != null ? stored.getTextBody() : catalog.defaultTextBody());

        String brandName = platformSettingsService.getString(KEY_BRAND_NAME, "Tecton");
        Map<String, String> vars = new LinkedHashMap<>(catalog.sampleVariables());
        vars.put("brandName", brandName);
        if (request != null && request.sampleVariables() != null) {
            vars.putAll(request.sampleVariables());
        }

        SafeMailTemplateRenderer.RenderedMail rendered = renderer.render(
            catalog,
            subjectTpl,
            htmlTpl,
            textTpl,
            vars,
            brandName
        );
        return new MailTemplatePreviewResponse(
            rendered.subject(),
            rendered.wrappedHtml(),
            rendered.textBody(),
            rendered.unknownVariables()
        );
    }

    @Override
    public MailTestResultDto sendTemplateTestEmail(String code, String recipientEmail) {
        if (!isValidEmail(recipientEmail)) {
            throw new BusinessRuleException("Ingresa un correo electrónico de destino válido para la prueba.");
        }
        MailTemplateCatalog.CatalogEntry catalog = requireCatalogEntry(code);
        MailProviderStrategy.EffectiveConfig config = configResolver.resolveEffective();
        if (!config.enabled()) {
            throw new BusinessRuleException("El motor de correo está deshabilitado. Actívalo antes de probar.");
        }

        MailProviderStrategy strategy = strategies.get(config.provider());
        if (strategy == null) {
            throw new BusinessRuleException("No existe proveedor registrado para " + config.provider());
        }

        MailTemplate stored = templateRepository.findById(catalog.code()).orElse(null);
        String subjectTpl = stored != null ? stored.getSubjectTemplate() : catalog.defaultSubjectTemplate();
        String htmlTpl = stored != null ? stored.getHtmlBody() : catalog.defaultHtmlBody();
        String textTpl = stored != null ? stored.getTextBody() : catalog.defaultTextBody();

        String brandName = platformSettingsService.getString(KEY_BRAND_NAME, "Tecton");
        Map<String, String> vars = new LinkedHashMap<>(catalog.sampleVariables());
        vars.put("brandName", brandName);
        vars.put("provider", config.provider().name());
        vars.put("timestampUtc", Instant.now().truncatedTo(ChronoUnit.SECONDS).toString());

        SafeMailTemplateRenderer.RenderedMail rendered = renderer.render(
            catalog,
            subjectTpl,
            htmlTpl,
            textTpl,
            vars,
            brandName
        );

        String targetEmail = recipientEmail.trim();
        String effectiveTarget = (config.sandboxOverrideRecipient() != null && !config.sandboxOverrideRecipient().isBlank())
            ? config.sandboxOverrideRecipient().trim()
            : targetEmail;
        String subject = effectiveTarget.equalsIgnoreCase(targetEmail)
            ? rendered.subject()
            : "[SANDBOX -> " + targetEmail + "] " + rendered.subject();

        long startNanos = System.nanoTime();
        MailProviderStrategy.DeliveryOutcome outcome = strategy.send(
            config,
            new MailProviderStrategy.MailSendPayload(
                effectiveTarget,
                subject,
                rendered.wrappedHtml(),
                rendered.textBody()
            )
        );
        long durationMs = Math.max(0L, (System.nanoTime() - startNanos) / 1_000_000L);

        String detail = outcome.success()
            ? "Correo enviado correctamente mediante " + config.provider().name()
            : (outcome.errorMessage() != null ? outcome.errorMessage() : "Error al enviar correo de prueba.");

        return new MailTestResultDto(
            outcome.success(),
            config.provider(),
            targetEmail,
            effectiveTarget,
            outcome.providerMessageId(),
            outcome.errorCode(),
            detail,
            durationMs,
            Instant.now()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public Page<MailMessageSummaryDto> searchMessages(
        MailMessageStatus status,
        String templateCode,
        String recipient,
        int page,
        int size
    ) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        Specification<MailMessage> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (!isBlank(templateCode)) {
                predicates.add(cb.equal(root.get("templateCode"), templateCode.trim().toUpperCase(Locale.ROOT)));
            }
            if (!isBlank(recipient)) {
                String pattern = "%" + recipient.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                    cb.like(cb.lower(root.get("recipientEmail")), pattern),
                    cb.like(cb.lower(root.get("effectiveRecipientEmail")), pattern)
                ));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        return messageRepository.findAll(
            spec,
            PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"))
        ).map(this::toSummaryDto);
    }

    @Override
    @Transactional(readOnly = true)
    public MailMessageDetailDto getMessageDetail(UUID id) {
        MailMessage message = messageRepository.findById(id)
            .orElseThrow(() -> new EntityNotFoundException("Correo transaccional", id));
        List<MailDeliveryAttemptDto> attempts = attemptRepository.findByMailMessageIdOrderByAttemptNumberAsc(id).stream()
            .map(a -> new MailDeliveryAttemptDto(
                a.getId(),
                a.getAttemptNumber(),
                a.getProvider(),
                a.getStatus(),
                a.getProviderMessageId(),
                a.getErrorCode(),
                a.getErrorMessage(),
                a.getDurationMs(),
                a.getAttemptedAt()
            ))
            .toList();
        return toDetailDto(message, attempts);
    }

    @Override
    @Transactional(readOnly = true)
    public MailQueueStatsDto getQueueStats() {
        MailProviderConfig cfg = configResolver.loadOrCreateEntity();
        Instant startOfDayUtc = LocalDate.now(ZoneOffset.UTC).atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant last24h = Instant.now().minus(24, ChronoUnit.HOURS);

        long sentToday = messageRepository.countByStatusAndSentAtGreaterThanEqual(MailMessageStatus.SENT, startOfDayUtc);
        long queuedOrRetrying = messageRepository.countByStatusIn(
            List.of(MailMessageStatus.QUEUED, MailMessageStatus.SENDING, MailMessageStatus.RETRY_SCHEDULED)
        );
        long failedLast24h = messageRepository.countByStatusAndUpdatedAtGreaterThanEqual(MailMessageStatus.FAILED, last24h);
        int quotaLimit = Math.max(1, cfg.getDailyQuotaLimit());
        int quotaPercent = (int) Math.min(100L, Math.round((sentToday * 100.0) / quotaLimit));

        return new MailQueueStatsDto(sentToday, quotaLimit, quotaPercent, queuedOrRetrying, failedLast24h);
    }

    @Override
    @Transactional
    public MailMessageDetailDto retryMessage(UUID id) {
        MailMessage message = messageRepository.findById(id)
            .orElseThrow(() -> new EntityNotFoundException("Correo transaccional", id));
        if (message.isContainsSecret()) {
            throw new BusinessRuleException("Por seguridad, los correos con enlaces o secretos de autenticación no permiten reenvío manual.");
        }
        if (message.getStatus() != MailMessageStatus.FAILED) {
            throw new BusinessRuleException("Solo se pueden reintentar manualmente correos en estado FAILED.");
        }

        MailProviderConfig cfg = configResolver.loadOrCreateEntity();
        Instant now = Instant.now();
        message.setStatus(MailMessageStatus.RETRY_SCHEDULED);
        message.setMaxAttempts(message.getAttemptCount() + Math.max(1, cfg.getRetryMaxAttempts()));
        message.setNextAttemptAt(now);
        message.setUpdatedAt(now);
        messageRepository.save(message);

        dispatcher.dispatchAsync(id);
        return getMessageDetail(id);
    }

    @Override
    @Transactional
    public MailMessageDetailDto cancelMessage(UUID id) {
        MailMessage message = messageRepository.findById(id)
            .orElseThrow(() -> new EntityNotFoundException("Correo transaccional", id));
        if (message.getStatus() != MailMessageStatus.QUEUED && message.getStatus() != MailMessageStatus.RETRY_SCHEDULED) {
            throw new BusinessRuleException("Solo se pueden cancelar correos en cola o reprogramados.");
        }
        message.setStatus(MailMessageStatus.CANCELLED);
        message.setNextAttemptAt(null);
        message.setLastError("CANCELLED_BY_ADMIN: Cancelado manualmente desde Backoffice.");
        message.setUpdatedAt(Instant.now());
        if (message.isContainsSecret()) {
            message.setHtmlBody(MailOutboxDispatcher.REDACTED_LOG_NOTICE);
            message.setTextBody(MailOutboxDispatcher.REDACTED_LOG_NOTICE);
        }
        messageRepository.save(message);
        return getMessageDetail(id);
    }

    private void validateConfigRequest(UpdateMailConfigRequest req) {
        if (req.provider() == null) {
            throw new BusinessRuleException("El proveedor de correo es obligatorio.");
        }
        if (!isValidEmail(req.fromAddress())) {
            throw new BusinessRuleException("La dirección remitente (fromAddress) no es válida.");
        }
        if (isBlank(req.fromName()) || req.fromName().trim().length() > 120) {
            throw new BusinessRuleException("El nombre remitente (fromName) es obligatorio (máx. 120 caracteres).");
        }
        if (!isBlank(req.replyTo()) && !isValidEmail(req.replyTo())) {
            throw new BusinessRuleException("La dirección replyTo no es válida.");
        }
        if (!isBlank(req.sandboxOverrideRecipient()) && !isValidEmail(req.sandboxOverrideRecipient())) {
            throw new BusinessRuleException("El destinatario Sandbox QA no es un correo válido.");
        }
        if (req.provider() == MailProviderType.SMTP && isBlank(req.smtpHost())) {
            throw new BusinessRuleException("El host SMTP es obligatorio cuando el proveedor activo es SMTP.");
        }
        if (req.smtpPort() < 1 || req.smtpPort() > 65535) {
            throw new BusinessRuleException("El puerto SMTP debe estar entre 1 y 65535.");
        }
        if (req.dailyQuotaLimit() < 1 || req.dailyQuotaLimit() > 1_000_000) {
            throw new BusinessRuleException("La cuota diaria debe estar entre 1 y 1,000,000.");
        }
        if (req.retryMaxAttempts() < 1 || req.retryMaxAttempts() > 10) {
            throw new BusinessRuleException("retryMaxAttempts debe estar entre 1 y 10.");
        }
        if (req.retryInitialDelaySeconds() < 15 || req.retryInitialDelaySeconds() > 3600) {
            throw new BusinessRuleException("retryInitialDelaySeconds debe estar entre 15 y 3600 segundos.");
        }
        if (req.retryBackoffMultiplier() < 1 || req.retryBackoffMultiplier() > 5) {
            throw new BusinessRuleException("retryBackoffMultiplier debe estar entre 1 y 5.");
        }
        if (req.retryMaxDelaySeconds() < req.retryInitialDelaySeconds() || req.retryMaxDelaySeconds() > 86400) {
            throw new BusinessRuleException("retryMaxDelaySeconds debe ser >= delay inicial y <= 86400 segundos.");
        }
    }

    private MailTemplateCatalog.CatalogEntry requireCatalogEntry(String code) {
        return MailTemplateCatalog.findByCode(code)
            .orElseThrow(() -> new EntityNotFoundException("Plantilla de correo no encontrada: " + code));
    }

    private MailConfigDto toConfigDto(MailProviderConfig e) {
        return new MailConfigDto(
            e.isEnabled(),
            e.getProvider(),
            e.getFromAddress(),
            e.getFromName(),
            e.getReplyTo(),
            e.getSmtpHost(),
            e.getSmtpPort(),
            e.getSmtpUsername(),
            e.getSmtpPasswordEncrypted() != null && !e.getSmtpPasswordEncrypted().isBlank(),
            e.isSmtpAuth(),
            e.isSmtpStarttls(),
            e.getSandboxOverrideRecipient(),
            e.getDailyQuotaLimit(),
            e.getRetryMaxAttempts(),
            e.getRetryInitialDelaySeconds(),
            e.getRetryBackoffMultiplier(),
            e.getRetryMaxDelaySeconds(),
            e.getUpdatedAt(),
            e.getUpdatedBy()
        );
    }

    private MailTemplateDto toTemplateDto(MailTemplateCatalog.CatalogEntry catalog, MailTemplate entity) {
        return new MailTemplateDto(
            catalog.code(),
            entity != null ? entity.getName() : catalog.defaultName(),
            entity != null ? entity.getDescription() : catalog.defaultDescription(),
            entity != null ? entity.getSubjectTemplate() : catalog.defaultSubjectTemplate(),
            entity != null ? entity.getHtmlBody() : catalog.defaultHtmlBody(),
            entity != null ? entity.getTextBody() : catalog.defaultTextBody(),
            entity == null || entity.isActive(),
            catalog.redactBodyInLog(),
            catalog.variables(),
            entity != null ? entity.getUpdatedAt() : null,
            entity != null ? entity.getUpdatedBy() : null
        );
    }

    private MailMessageSummaryDto toSummaryDto(MailMessage m) {
        return new MailMessageSummaryDto(
            m.getId(),
            m.getTenantId(),
            m.getTemplateCode(),
            m.getRecipientEmail(),
            m.getEffectiveRecipientEmail(),
            m.getSubject(),
            m.isContainsSecret(),
            m.getStatus(),
            m.getProvider(),
            m.getProviderMessageId(),
            m.getAttemptCount(),
            m.getMaxAttempts(),
            m.getNextAttemptAt(),
            m.getSentAt(),
            m.getLastError(),
            m.getCreatedAt(),
            m.getUpdatedAt()
        );
    }

    private MailMessageDetailDto toDetailDto(MailMessage m, List<MailDeliveryAttemptDto> attempts) {
        String safeHtml = m.isContainsSecret() ? MailOutboxDispatcher.REDACTED_LOG_NOTICE : m.getHtmlBody();
        String safeText = m.isContainsSecret() ? MailOutboxDispatcher.REDACTED_LOG_NOTICE : m.getTextBody();
        boolean retryAllowed = !m.isContainsSecret() && m.getStatus() == MailMessageStatus.FAILED;
        return new MailMessageDetailDto(
            m.getId(),
            m.getTenantId(),
            m.getTemplateCode(),
            m.getRecipientEmail(),
            m.getEffectiveRecipientEmail(),
            m.getSubject(),
            safeHtml,
            safeText,
            m.isContainsSecret(),
            retryAllowed,
            m.getStatus(),
            m.getProvider(),
            m.getProviderMessageId(),
            m.getAttemptCount(),
            m.getMaxAttempts(),
            m.getNextAttemptAt(),
            m.getSentAt(),
            m.getLastError(),
            m.getCreatedAt(),
            m.getUpdatedAt(),
            attempts
        );
    }

    private static boolean isValidEmail(String raw) {
        return raw != null && EMAIL_PATTERN.matcher(raw.trim()).matches();
    }

    private static boolean isBlank(String raw) {
        return raw == null || raw.isBlank();
    }

    private static String trimOrNull(String raw) {
        return isBlank(raw) ? null : raw.trim();
    }
}
