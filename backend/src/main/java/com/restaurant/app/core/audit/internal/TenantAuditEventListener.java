package com.restaurant.app.core.audit.internal;

import com.restaurant.app.core.audit.api.ImmediateSecurityAuditEvent;
import com.restaurant.app.core.audit.api.TenantAuditEvent;
import org.springframework.context.event.EventListener;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * Listener desacoplado del módulo {@code core.audit}.
 * - Eventos normales de dominio: vía {@code @ApplicationModuleListener} (Spring Modulith outbox + async {@code AFTER_COMMIT}).
 * - Eventos críticos pre-excepción o en filtros HTTP: vía {@code @EventListener + @Async} en {@code REQUIRES_NEW}.
 */
@Component
class TenantAuditEventListener {

    private final TenantAuditWriter writer;

    TenantAuditEventListener(TenantAuditWriter writer) {
        this.writer = writer;
    }

    @ApplicationModuleListener
    void onTenantAuditEvent(TenantAuditEvent event) {
        if (event != null) {
            writer.persist(event);
        }
    }

    @Async
    @EventListener
    void onImmediateSecurityAuditEvent(ImmediateSecurityAuditEvent wrapper) {
        if (wrapper != null && wrapper.payload() != null) {
            writer.persist(wrapper.payload());
        }
    }
}
