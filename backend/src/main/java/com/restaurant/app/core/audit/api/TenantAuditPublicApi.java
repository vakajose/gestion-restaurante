package com.restaurant.app.core.audit.api;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.util.UUID;

public interface TenantAuditPublicApi {

    Page<TenantAuditLogDto> searchLogs(
        UUID tenantId,
        String action,
        AuditCategory category,
        Instant from,
        Instant to,
        Pageable pageable
    );
}
