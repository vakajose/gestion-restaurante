package com.restaurant.app.core.mail.internal;

import com.restaurant.app.core.mail.api.MailProviderType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Estrategia segura para entornos locales/pruebas: simula el envío sin salir a internet.
 */
@Component
class NoopMailProvider implements MailProviderStrategy {

    private static final Logger log = LoggerFactory.getLogger(NoopMailProvider.class);

    @Override
    public MailProviderType supports() {
        return MailProviderType.NOOP;
    }

    @Override
    public DeliveryOutcome send(EffectiveConfig config, MailSendPayload payload) {
        String simulatedId = "noop-" + UUID.randomUUID();
        log.info("[MAIL-NOOP] Simulado envío hacia {} | asunto='{}' | id={}",
            payload.toEmail(), payload.subject(), simulatedId);
        return DeliveryOutcome.ok(simulatedId);
    }
}
