package com.restaurant.app.modules.compensation.internal;

import com.restaurant.app.modules.subscriptions.api.AccessDecision;
import com.restaurant.app.modules.subscriptions.api.GrantedAttendanceRecordDto;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class AttendanceDeduplicatorTest {

    @Test
    @DisplayName("Deduplica reingresos cercanos dentro de la ventana (60 min) y habilita nuevo cómputo pasado el umbral")
    void shouldDeduplicateWithinWindowAndCountAfterThreshold() {
        UUID customerA = UUID.randomUUID();
        UUID customerB = UUID.randomUUID();
        Instant base = Instant.parse("2026-12-17T11:00:00Z"); // 07:00 America/La_Paz

        List<GrantedAttendanceRecordDto> raw = List.of(
            new GrantedAttendanceRecordDto(UUID.randomUUID(), customerA, UUID.randomUUID(), base, AccessDecision.GRANTED),
            new GrantedAttendanceRecordDto(UUID.randomUUID(), customerA, UUID.randomUUID(), base.plusSeconds(5 * 60), AccessDecision.GRANTED),
            new GrantedAttendanceRecordDto(UUID.randomUUID(), customerB, UUID.randomUUID(), base.plusSeconds(10 * 60), AccessDecision.GRANTED_GRACE),
            new GrantedAttendanceRecordDto(UUID.randomUUID(), customerA, UUID.randomUUID(), base.plusSeconds(59 * 60), AccessDecision.GRANTED),
            new GrantedAttendanceRecordDto(UUID.randomUUID(), customerA, UUID.randomUUID(), base.plusSeconds(60 * 60), AccessDecision.GRANTED)
        );

        AttendanceDeduplicator.Result result = AttendanceDeduplicator.deduplicate(raw, 60);

        assertThat(result.rawCount()).isEqualTo(5);
        assertThat(result.validRecords()).hasSize(3);
        assertThat(result.validRecords().stream().filter(r -> customerA.equals(r.customerId())).count()).isEqualTo(2);
    }

    @Test
    @DisplayName("Con ventana 0 conserva todos los registros concedidos sin filtrar")
    void shouldKeepAllRecordsWhenWindowIsZero() {
        UUID customer = UUID.randomUUID();
        Instant base = Instant.parse("2026-12-17T11:00:00Z");

        List<GrantedAttendanceRecordDto> raw = List.of(
            new GrantedAttendanceRecordDto(UUID.randomUUID(), customer, UUID.randomUUID(), base, AccessDecision.GRANTED),
            new GrantedAttendanceRecordDto(UUID.randomUUID(), customer, UUID.randomUUID(), base.plusSeconds(60), AccessDecision.GRANTED)
        );

        AttendanceDeduplicator.Result result = AttendanceDeduplicator.deduplicate(raw, 0);

        assertThat(result.rawCount()).isEqualTo(2);
        assertThat(result.validRecords()).hasSize(2);
    }
}
