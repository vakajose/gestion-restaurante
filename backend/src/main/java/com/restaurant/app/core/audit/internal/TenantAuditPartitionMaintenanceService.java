package com.restaurant.app.core.audit.internal;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.Date;
import java.time.LocalDate;
import java.time.ZoneOffset;

/**
 * Mantenimiento preventivo de particiones mensuales para {@code tenant_audit_logs} en PostgreSQL 16.
 * Se omite de forma segura cuando el motor subyacente es H2 (pruebas locales).
 */
@Service
class TenantAuditPartitionMaintenanceService {

    private static final Logger log = LoggerFactory.getLogger(TenantAuditPartitionMaintenanceService.class);

    private final DataSource dataSource;
    private final JdbcTemplate jdbcTemplate;

    TenantAuditPartitionMaintenanceService(DataSource dataSource, JdbcTemplate jdbcTemplate) {
        this.dataSource = dataSource;
        this.jdbcTemplate = jdbcTemplate;
    }

    @EventListener(ApplicationReadyEvent.class)
    void ensurePartitionsOnStartup() {
        ensureUpcomingPartitions();
    }

    @Scheduled(cron = "0 15 2 1 * *")
    void scheduledMonthlyPartitionCheck() {
        ensureUpcomingPartitions();
    }

    void ensureUpcomingPartitions() {
        if (!isPostgreSql()) {
            return;
        }
        LocalDate baseMonth = LocalDate.now(ZoneOffset.UTC).withDayOfMonth(1);
        for (int offset = 0; offset <= 2; offset++) {
            LocalDate targetMonth = baseMonth.plusMonths(offset);
            try {
                jdbcTemplate.queryForObject(
                    "SELECT ensure_tenant_audit_log_partition(?)",
                    Object.class,
                    Date.valueOf(targetMonth)
                );
            } catch (Exception ex) {
                log.warn("No se pudo asegurar partición de tenant_audit_logs para {}: {}", targetMonth, ex.getMessage());
            }
        }
    }

    private boolean isPostgreSql() {
        try (Connection conn = dataSource.getConnection()) {
            String product = conn.getMetaData().getDatabaseProductName();
            return product != null && product.toLowerCase().contains("postgresql");
        } catch (Exception ex) {
            return false;
        }
    }
}
