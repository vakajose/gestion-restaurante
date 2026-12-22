package com.restaurant.app.core.mail.internal;

import com.restaurant.app.core.config.api.PlatformSettingsService;
import com.restaurant.app.core.mail.api.MailTemplateCatalog;
import com.restaurant.app.core.mail.api.TransactionalMailRequestedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Escucha eventos desacoplados {@link TransactionalMailRequestedEvent}, encola ACID en
 * {@code mail_messages} y programa el despacho asíncrono post-commit.
 */
@Component
class MailEventListener {

    private static final Logger log = LoggerFactory.getLogger(MailEventListener.class);
    private static final String KEY_BRAND_NAME = "platform.brand_name";

    private final MailTemplateRepository templateRepository;
    private final MailMessageRepository messageRepository;
    private final MailConfigResolver configResolver;
    private final SafeMailTemplateRenderer renderer;
    private final MailOutboxDispatcher dispatcher;
    private final PlatformSettingsService platformSettingsService;

    MailEventListener(
        MailTemplateRepository templateRepository,
        MailMessageRepository messageRepository,
        MailConfigResolver configResolver,
        SafeMailTemplateRenderer renderer,
        MailOutboxDispatcher dispatcher,
        PlatformSettingsService platformSettingsService
    ) {
        this.templateRepository = templateRepository;
        this.messageRepository = messageRepository;
        this.configResolver = configResolver;
        this.renderer = renderer;
        this.dispatcher = dispatcher;
        this.platformSettingsService = platformSettingsService;
    }

    @EventListener
    @Transactional
    public void onMailRequested(TransactionalMailRequestedEvent event) {
        if (event == null) {
            return;
        }
        if (event.idempotencyKey() != null) {
            Optional<MailMessage> existing = messageRepository.findByIdempotencyKey(event.idempotencyKey());
            if (existing.isPresent()) {
                log.debug("Correo omitido por idempotencyKey duplicado: {}", event.idempotencyKey());
                return;
            }
        }

        Optional<MailTemplateCatalog.CatalogEntry> catalogOpt = MailTemplateCatalog.findByCode(event.templateCode());
        if (catalogOpt.isEmpty()) {
            log.warn("Evento de correo descartado: plantilla desconocida '{}'", event.templateCode());
            return;
        }
        MailTemplateCatalog.CatalogEntry catalogEntry = catalogOpt.get();

        MailTemplate templateEntity = templateRepository.findById(catalogEntry.code()).orElse(null);
        if (templateEntity != null && !templateEntity.isActive()) {
            log.info("Plantilla '{}' desactivada en Backoffice; correo no encolado.", catalogEntry.code());
            return;
        }

        String subjectTemplate = templateEntity != null ? templateEntity.getSubjectTemplate() : catalogEntry.defaultSubjectTemplate();
        String htmlTemplate = templateEntity != null ? templateEntity.getHtmlBody() : catalogEntry.defaultHtmlBody();
        String textTemplate = templateEntity != null ? templateEntity.getTextBody() : catalogEntry.defaultTextBody();

        String brandName = platformSettingsService.getString(KEY_BRAND_NAME, "Tecton");
        Map<String, String> mergedVariables = new LinkedHashMap<>(event.variables());
        mergedVariables.putIfAbsent("brandName", brandName);

        SafeMailTemplateRenderer.RenderedMail rendered = renderer.render(
            catalogEntry,
            subjectTemplate,
            htmlTemplate,
            textTemplate,
            mergedVariables,
            brandName
        );

        MailProviderStrategy.EffectiveConfig config = configResolver.resolveEffective();
        if (!config.enabled()) {
            log.info("Motor de correo deshabilitado en Backoffice; correo '{}' no encolado.", catalogEntry.code());
            return;
        }

        MailMessage saved = messageRepository.save(new MailMessage(
            event.tenantId(),
            catalogEntry.code(),
            event.recipientEmail(),
            event.recipientEmail(),
            rendered.subject(),
            rendered.wrappedHtml(),
            rendered.textBody(),
            catalogEntry.redactBodyInLog(),
            config.retryMaxAttempts(),
            event.idempotencyKey()
        ));

        UUID messageId = saved.getId();
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    dispatcher.dispatchAsync(messageId);
                }
            });
        } else {
            dispatcher.dispatchAsync(messageId);
        }
    }
}
