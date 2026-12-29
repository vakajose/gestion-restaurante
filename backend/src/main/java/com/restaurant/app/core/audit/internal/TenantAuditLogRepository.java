package com.restaurant.app.core.audit.internal;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface TenantAuditLogRepository
    extends JpaRepository<TenantAuditLog, TenantAuditLogId>, JpaSpecificationExecutor<TenantAuditLog> {
}
