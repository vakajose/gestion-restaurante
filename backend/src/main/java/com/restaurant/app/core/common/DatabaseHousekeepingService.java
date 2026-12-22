package com.restaurant.app.core.common;

import com.restaurant.app.core.config.api.PlatformSettingsService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;

/**
 * Mantenimiento diario programado con ventanas de retención configurables desde {@code platform_settings}:
 * - {@code event_publication} (Spring Modulith outbox completados)
 * - {@code refresh_tokens} y {@code platform_refresh_tokens} (expirados o revocados)
 * - {@code mail_messages} (estados terminales SENT/FAILED/CANCELLED; limpia en cascada {@code mail_delivery_attempts})
 * - {@code password_reset_tokens} (expirados o usados; tolera ausencia previa a TASK-1034)
 */
@Service
public class DatabaseHousekeepingService {

    private static final Logger log = LoggerFactory.getLogger(DatabaseHousekeepingService.class);
    private static final long DEFAULT_EVENT_RETENTION_DAYS = 30L;
    private static final long DEFAULT_TOKEN_RETENTION_DAYS = 7L;
    private static final long DEFAULT_MAIL_RETENTION_DAYS = 90L;
    private static final long DEFAULT_RESET_TOKEN_RETENTION_DAYS = 7L;

    private final JdbcTemplate jdbcTemplate;
    private final PlatformSettingsService platformSettingsService;

    public DatabaseHousekeepingService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
        this.platformSettingsService = null;
    }

    @Autowired
    public DatabaseHousekeepingService(
        JdbcTemplate jdbcTemplate,
        ObjectProvider<PlatformSettingsService> platformSettingsProvider
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.platformSettingsService = platformSettingsProvider != null ? platformSettingsProvider.getIfAvailable() : null;
    }

    @Scheduled(cron = "0 30 3 * * *", zone = "UTC")
    public void runDailyHousekeeping() {
        purgeOldRecords(Instant.now());
    }

    public int purgeOldRecords(Instant now) {
        long eventDays = resolveDays(PlatformSettingsService.KEY_HOUSEKEEPING_EVENT_PUBLICATION_DAYS, DEFAULT_EVENT_RETENTION_DAYS, 7L, 365L);
        long tokenDays = resolveDays(PlatformSettingsService.KEY_HOUSEKEEPING_REFRESH_TOKENS_DAYS, DEFAULT_TOKEN_RETENTION_DAYS, 1L, 90L);
        long mailDays = resolveDays(PlatformSettingsService.KEY_HOUSEKEEPING_MAIL_MESSAGES_DAYS, DEFAULT_MAIL_RETENTION_DAYS, 7L, 365L);
        long resetTokenDays = resolveDays(PlatformSettingsService.KEY_HOUSEKEEPING_PASSWORD_RESET_TOKENS_DAYS, DEFAULT_RESET_TOKEN_RETENTION_DAYS, 1L, 90L);

        Timestamp eventCutoff = Timestamp.from(now.minus(Duration.ofDays(eventDays)));
        Timestamp tokenCutoff = Timestamp.from(now.minus(Duration.ofDays(tokenDays)));
        Timestamp mailCutoff = Timestamp.from(now.minus(Duration.ofDays(mailDays)));
        Timestamp resetTokenCutoff = Timestamp.from(now.minus(Duration.ofDays(resetTokenDays)));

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
        totalDeleted += safeUpdate(
            "mail_messages",
            "DELETE FROM mail_messages WHERE status IN ('SENT', 'FAILED', 'CANCELLED') AND updated_at < ?",
            mailCutoff
        );
        totalDeleted += safeUpdate(
            "password_reset_tokens",
            "DELETE FROM password_reset_tokens WHERE expires_at < ? OR (used_at IS NOT NULL AND used_at < ?)",
            resetTokenCutoff,
            resetTokenCutoff
        );

        if (totalDeleted > 0) {
            log.info("Housekeeping diario completado: {} registros históricos purgados.", totalDeleted);
        }
        return totalDeleted;
    }

    private long resolveDays(String key, long defaultValue, long min, long max) {
        if (platformSettingsService == null) {
            return defaultValue;
        }
        long configured = platformSettingsService.getLong(key, defaultValue);
        if (configured < min || configured > max) {
            return defaultValue;
        }
        return configured;
    }

    private int safeUpdate(String tableName, String sql, Object... args) {
        try {
            int deleted = jdbcTemplate.update(sql, args);
            if (deleted > 0) {
                log.debug("Housekeeping purgo {} filas en {}", deleted, tableName);
            }
            return deleted;
        } catch (Exception ex) {
            log.debug("Housekeeping omitido o con error en {}: {}", tableName, ex.getMessage());
            return 0;
        }
    }
}
