package com.restaurant.app.core.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;

/**
 * Mantenimiento diario programado para evitar crecimiento ilimitado de tablas operativas:
 * - {@code event_publication} (Spring Modulith outbox completados > 30 días)
 * - {@code refresh_tokens} (expirados o revocados > 7 días)
 * - {@code platform_refresh_tokens} (expirados o revocados > 7 días)
 */
@Service
public class DatabaseHousekeepingService {

    private static final Logger log = LoggerFactory.getLogger(DatabaseHousekeepingService.class);
    private static final Duration EVENT_RETENTION = Duration.ofDays(30);
    private static final Duration TOKEN_RETENTION = Duration.ofDays(7);

    private final JdbcTemplate jdbcTemplate;

    public DatabaseHousekeepingService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Scheduled(cron = "0 30 3 * * *", zone = "UTC")
    public void runDailyHousekeeping() {
        purgeOldRecords(Instant.now());
    }

    public int purgeOldRecords(Instant now) {
        Timestamp eventCutoff = Timestamp.from(now.minus(EVENT_RETENTION));
        Timestamp tokenCutoff = Timestamp.from(now.minus(TOKEN_RETENTION));

        int totalDeleted = 0;
        totalDeleted += safeUpdate(
            "event_publication",
            "DELETE FROM event_publication WHERE completion_date IS NOT NULL AND completion_date < ?",
            eventCutoff
        );
        totalDeleted += safeUpdate(
            "refresh_tokens",
            "DELETE FROM refresh_tokens WHERE expires_at < ? OR (revoked_at IS NOT NULL AND revoked_at < ?)",
            tokenCutoff,
            tokenCutoff
        );
        totalDeleted += safeUpdate(
            "platform_refresh_tokens",
            "DELETE FROM platform_refresh_tokens WHERE expires_at < ? OR (revoked_at IS NOT NULL AND revoked_at < ?)",
            tokenCutoff,
            tokenCutoff
        );

        if (totalDeleted > 0) {
            log.info("Housekeeping diario completado: {} registros históricos purgados.", totalDeleted);
        }
        return totalDeleted;
    }

    private int safeUpdate(String tableName, String sql, Object... args) {
        try {
            int deleted = jdbcTemplate.update(sql, args);
            if (deleted > 0) {
                log.debug("Housekeeping purgo {} filas en {}", deleted, tableName);
            }
            return deleted;
        } catch (Exception ex) {
            log.warn("No se pudo ejecutar housekeeping en {}: {}", tableName, ex.getMessage());
            return 0;
        }
    }
}
