package com.restaurant.app.core.mail.api;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Evento de dominio publicado por cualquier módulo del sistema para encolar
 * un correo transaccional asíncrono sin acoplamiento al proveedor de envío.
 */
public record TransactionalMailRequestedEvent(
    String templateCode,
    String recipientEmail,
    UUID tenantId,
    Map<String, String> variables,
    String idempotencyKey
) {
    public TransactionalMailRequestedEvent {
        if (templateCode == null || templateCode.isBlank()) {
            throw new IllegalArgumentException("templateCode es obligatorio");
        }
        if (recipientEmail == null || recipientEmail.isBlank()) {
            throw new IllegalArgumentException("recipientEmail es obligatorio");
        }
        templateCode = templateCode.trim().toUpperCase();
        recipientEmail = recipientEmail.trim();
        if (variables == null || variables.isEmpty()) {
            variables = Map.of();
        } else {
            Map<String, String> sanitized = new LinkedHashMap<>();
            for (Map.Entry<String, String> entry : variables.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null) {
                    sanitized.put(entry.getKey(), entry.getValue());
                }
            }
            variables = Collections.unmodifiableMap(sanitized);
        }
        idempotencyKey = (idempotencyKey != null && !idempotencyKey.isBlank()) ? idempotencyKey.trim() : null;
    }

    public TransactionalMailRequestedEvent(
        String templateCode,
        String recipientEmail,
        UUID tenantId,
        Map<String, String> variables
    ) {
        this(templateCode, recipientEmail, tenantId, variables, null);
    }

    public static TransactionalMailRequestedEvent of(
        String templateCode,
        String recipientEmail,
        Map<String, String> variables
    ) {
        Objects.requireNonNull(templateCode, "templateCode es obligatorio");
        Objects.requireNonNull(recipientEmail, "recipientEmail es obligatorio");
        return new TransactionalMailRequestedEvent(templateCode, recipientEmail, null, variables, null);
    }
}
