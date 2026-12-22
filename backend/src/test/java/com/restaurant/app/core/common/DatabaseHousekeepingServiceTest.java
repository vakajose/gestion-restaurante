package com.restaurant.app.core.common;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Timestamp;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DatabaseHousekeepingServiceTest {

    @Test
    void purgeOldRecordsDeletesCompletedEventsAndExpiredTokens() {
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

        DatabaseHousekeepingService service = new DatabaseHousekeepingService(jdbcTemplate);
        int deleted = service.purgeOldRecords(Instant.parse("2026-12-22T03:30:00Z"));

        assertThat(deleted).isEqualTo(20);
    }

    @Test
    void purgeOldRecordsContinuesWhenOneTableFails() {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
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

        DatabaseHousekeepingService service = new DatabaseHousekeepingService(jdbcTemplate);
        int deleted = service.purgeOldRecords(Instant.parse("2026-12-22T03:30:00Z"));

        assertThat(deleted).isEqualTo(5);
    }
}
