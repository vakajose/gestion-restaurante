package com.restaurant.app.core.common;

import com.restaurant.app.core.config.api.PlatformSettingsService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Timestamp;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DatabaseHousekeepingServiceTest {

    @Test
    void purgeOldRecordsDeletesCompletedEventsExpiredTokensAndTerminalMails() {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        when(jdbcTemplate.update(
            eq("DELETE FROM event_publication WHERE completion_date IS NOT NULL AND completion_date < ?"),
            any(Timestamp.class)
        )).thenReturn(5);
        when(jdbcTemplate.update(
            eq("DELETE FROM refresh_tokens WHERE expires_at < ? OR (revoked_at IS NOT NULL AND revoked_at < ?)"),
            any(Timestamp.class),
            any(Timestamp.class)
        )).thenReturn(12);
        when(jdbcTemplate.update(
            eq("DELETE FROM platform_refresh_tokens WHERE expires_at < ? OR (revoked_at IS NOT NULL AND revoked_at < ?)"),
            any(Timestamp.class),
            any(Timestamp.class)
        )).thenReturn(3);
        when(jdbcTemplate.update(
            eq("DELETE FROM mail_messages WHERE status IN ('SENT', 'FAILED', 'CANCELLED') AND updated_at < ?"),
            any(Timestamp.class)
        )).thenReturn(7);
        when(jdbcTemplate.update(
            eq("DELETE FROM password_reset_tokens WHERE expires_at < ? OR (used_at IS NOT NULL AND used_at < ?)"),
            any(Timestamp.class),
            any(Timestamp.class)
        )).thenReturn(2);

        DatabaseHousekeepingService service = new DatabaseHousekeepingService(jdbcTemplate);
        int deleted = service.purgeOldRecords(Instant.parse("2026-12-22T03:30:00Z"));

        assertThat(deleted).isEqualTo(29);
    }

    @Test
    void purgeOldRecordsUsesConfiguredRetentionDaysAndContinuesOnTableError() {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        PlatformSettingsService settingsService = mock(PlatformSettingsService.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<PlatformSettingsService> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(settingsService);
        when(settingsService.getLong(PlatformSettingsService.KEY_HOUSEKEEPING_EVENT_PUBLICATION_DAYS, 30L)).thenReturn(14L);
        when(settingsService.getLong(PlatformSettingsService.KEY_HOUSEKEEPING_REFRESH_TOKENS_DAYS, 7L)).thenReturn(3L);
        when(settingsService.getLong(PlatformSettingsService.KEY_HOUSEKEEPING_MAIL_MESSAGES_DAYS, 90L)).thenReturn(45L);
        when(settingsService.getLong(PlatformSettingsService.KEY_HOUSEKEEPING_PASSWORD_RESET_TOKENS_DAYS, 7L)).thenReturn(5L);

        when(jdbcTemplate.update(
            eq("DELETE FROM event_publication WHERE completion_date IS NOT NULL AND completion_date < ?"),
            any(Timestamp.class)
        )).thenThrow(new RuntimeException("simulated db error"));
        when(jdbcTemplate.update(
            eq("DELETE FROM refresh_tokens WHERE expires_at < ? OR (revoked_at IS NOT NULL AND revoked_at < ?)"),
            any(Timestamp.class),
            any(Timestamp.class)
        )).thenReturn(4);
        when(jdbcTemplate.update(
            eq("DELETE FROM platform_refresh_tokens WHERE expires_at < ? OR (revoked_at IS NOT NULL AND revoked_at < ?)"),
            any(Timestamp.class),
            any(Timestamp.class)
        )).thenReturn(1);
        when(jdbcTemplate.update(
            eq("DELETE FROM mail_messages WHERE status IN ('SENT', 'FAILED', 'CANCELLED') AND updated_at < ?"),
            any(Timestamp.class)
        )).thenReturn(6);
        when(jdbcTemplate.update(
            eq("DELETE FROM password_reset_tokens WHERE expires_at < ? OR (used_at IS NOT NULL AND used_at < ?)"),
            any(Timestamp.class),
            any(Timestamp.class)
        )).thenThrow(new RuntimeException("table not created yet"));

        DatabaseHousekeepingService service = new DatabaseHousekeepingService(jdbcTemplate, provider);
        Instant now = Instant.parse("2026-12-22T03:30:00Z");
        int deleted = service.purgeOldRecords(now);

        assertThat(deleted).isEqualTo(11);
        verify(jdbcTemplate).update(
            "DELETE FROM mail_messages WHERE status IN ('SENT', 'FAILED', 'CANCELLED') AND updated_at < ?",
            Timestamp.from(Instant.parse("2026-11-07T03:30:00Z"))
        );
    }
}
