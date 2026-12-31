package com.restaurant.app.modules.compensation.internal;

import com.restaurant.app.modules.compensation.api.ShiftEvaluationLineDto;
import com.restaurant.app.modules.scheduling.api.CalendarShiftDto;
import com.restaurant.app.modules.scheduling.api.DisciplineMode;
import com.restaurant.app.modules.scheduling.api.ShiftCoverageStatus;
import com.restaurant.app.modules.subscriptions.api.AccessDecision;
import com.restaurant.app.modules.subscriptions.api.GrantedAttendanceRecordDto;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ShiftAttendanceEvaluatorTest {

    private static final ZoneId LA_PAZ = ZoneId.of("America/La_Paz");

    @Test
    @DisplayName("Cruza turnos activos contra asistencias deduplicadas, asigna solapamientos a disciplina abierta y omite cancelados")
    void shouldEvaluateShiftsAndFlagOverlapsCorrectly() {
        UUID branchId = UUID.randomUUID();
        UUID coachAnaId = UUID.randomUUID();
        UUID coachLuisId = UUID.randomUUID();
        UUID discOpenId = UUID.randomUUID();
        UUID discSpinId = UUID.randomUUID();
        LocalDate day = LocalDate.of(2026, 12, 17);

        CalendarShiftDto openMorning = new CalendarShiftDto(
            "t1:" + day, UUID.randomUUID(), null, branchId, "Musculación Mañana",
            day, LocalTime.of(6, 0), LocalTime.of(10, 0),
            discOpenId, "Musculación Abierta", "#0EA5E9", DisciplineMode.OPEN_AREA, true,
            null, null, coachAnaId, "Ana Pérez", coachAnaId, "Ana Pérez",
            ShiftCoverageStatus.SCHEDULED, "Programado", true, 2, List.of(), false, null
        );
        CalendarShiftDto spinOverlap = new CalendarShiftDto(
            "t2:" + day, UUID.randomUUID(), null, branchId, "Spinning 08h",
            day, LocalTime.of(8, 0), LocalTime.of(9, 0),
            discSpinId, "Spinning", "#F97316", DisciplineMode.DIRECTED_CLASS, false,
            null, null, coachLuisId, "Luis Gómez", coachLuisId, "Luis Gómez",
            ShiftCoverageStatus.COVERED, "Cubierto", true, 2, List.of(), false, null
        );
        CalendarShiftDto cancelledShift = new CalendarShiftDto(
            "t3:" + day, UUID.randomUUID(), UUID.randomUUID(), branchId, "Tarde Cancelado",
            day, LocalTime.of(15, 0), LocalTime.of(17, 0),
            discSpinId, "Spinning", "#F97316", DisciplineMode.DIRECTED_CLASS, false,
            null, null, coachAnaId, "Ana Pérez", coachAnaId, "Ana Pérez",
            ShiftCoverageStatus.CANCELLED, "Cancelado", false, 0, List.of(), false, null
        );

        UUID customer1 = UUID.randomUUID();
        UUID customer2 = UUID.randomUUID();
        // 07:00 y 07:05 (duplicado dentro de 60m), 08:15 (franja solapada, customer1 reingresa >60m), 08:30 (customer2)
        Instant t0700 = day.atTime(7, 0).atZone(LA_PAZ).toInstant();
        Instant t0705 = day.atTime(7, 5).atZone(LA_PAZ).toInstant();
        Instant t0815 = day.atTime(8, 15).atZone(LA_PAZ).toInstant();
        Instant t0830 = day.atTime(8, 30).atZone(LA_PAZ).toInstant();

        List<GrantedAttendanceRecordDto> raw = List.of(
            new GrantedAttendanceRecordDto(UUID.randomUUID(), customer1, UUID.randomUUID(), t0700, AccessDecision.GRANTED),
            new GrantedAttendanceRecordDto(UUID.randomUUID(), customer1, UUID.randomUUID(), t0705, AccessDecision.GRANTED),
            new GrantedAttendanceRecordDto(UUID.randomUUID(), customer1, UUID.randomUUID(), t0815, AccessDecision.GRANTED),
            new GrantedAttendanceRecordDto(UUID.randomUUID(), customer2, UUID.randomUUID(), t0830, AccessDecision.GRANTED)
        );

        ShiftAttendanceEvaluator.EvaluationResult res = ShiftAttendanceEvaluator.evaluate(
            LA_PAZ,
            List.of(openMorning, spinOverlap, cancelledShift),
            raw,
            60,
            coachAnaId,
            null
        );

        assertThat(res.rawCheckInsCount()).isEqualTo(4);
        assertThat(res.validAttendancesCount()).isEqualTo(3);
        assertThat(res.uniqueCustomersCount()).isEqualTo(2);
        assertThat(res.hadOverlaps()).isTrue();
        assertThat(res.lines()).hasSize(1); // Cancelado excluido, filtrado por Ana

        ShiftEvaluationLineDto anaLine = res.lines().getFirst();
        assertThat(anaLine.hoursWorked()).isEqualByComparingTo(new BigDecimal("4.00"));
        assertThat(anaLine.validAttendances()).isEqualTo(3);
        assertThat(anaLine.uniqueCustomers()).isEqualTo(2);
        assertThat(anaLine.overlapWarning()).isTrue();
        assertThat(anaLine.overlapNote()).contains("abierta por defecto");
    }
}
