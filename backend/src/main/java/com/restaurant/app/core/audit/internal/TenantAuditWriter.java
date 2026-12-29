package com.restaurant.app.core.audit.internal;

import com.restaurant.app.core.audit.api.TenantAuditEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

/**
 * Escritor transaccional independiente ({@code REQUIRES_NEW}) para registros de auditoría multi-tenant.
 * Nunca propaga fallos de serialización o escritura al flujo operativo de negocio.
 */
@Service
class TenantAuditWriter {

    private static final Logger log = LoggerFactory.getLogger(TenantAuditWriter.class);

    private final TenantAuditLogRepository repository;
    private final ObjectMapper objectMapper;

    TenantAuditWriter(TenantAuditLogRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void persist(TenantAuditEvent event) {
        if (event == null || event.action() == null || event.action().isBlank()) {
            return;
        }
        try {
            String detailsJson = null;
            if (event.details() != null && !event.details().isEmpty()) {
                try {
                    detailsJson = objectMapper.writeValueAsString(event.details());
                } catch (Exception ex) {
                    log.warn("No se pudo serializar detailsJson de auditoría [{}]: {}", event.action(), ex.getMessage());
                    detailsJson = event.details().toString();
                }
            }
            TenantAuditLog entity = new TenantAuditLog(
                event.tenantId(),
                event.branchId(),
                event.actorUserId(),
                truncate(event.actorUsername(), 120),
                truncate(event.action(), 80),
                event.category(),
                event.severity(),
                truncate(event.targetType(), 60),
                truncate(event.targetId(), 120),
                detailsJson,
                truncate(event.ipAddress(), 45),
                truncate(event.userAgent(), 255),
                event.occurredAt()
            );
            repository.save(entity);
        } catch (Exception ex) {
            log.error("Error persistiendo evento de auditoría [{}]: {}", event.action(), ex.getMessage(), ex);
        }
    }

    private static String truncate(String val, int maxLen) {
        if (val == null) {
            return null;
        }
        return val.length() <= maxLen ? val : val.substring(0, maxLen);
    }
}
