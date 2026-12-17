package com.restaurant.app.modules.scheduling.internal;

import com.restaurant.app.modules.scheduling.api.CalendarShiftDto;
import com.restaurant.app.modules.scheduling.api.DisciplineMode;
import com.restaurant.app.modules.scheduling.api.ShiftCoverageStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ScheduleCalendarProjectorTest {

    @Test
    @DisplayName("Proyecta plantillas por máscara semanal, aplica suplencias/cancelaciones/ad-hoc y marca solapamientos")
    void shouldProjectTemplatesApplyOverridesAndDetectOverlaps() {
        UUID tenantId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID coachAnaId = UUID.randomUUID();
        UUID coachLuisId = UUID.randomUUID();
        UUID spaceMainId = UUID.randomUUID();
        UUID spaceSpinId = UUID.randomUUID();

        Discipline openGym = new Discipline(
            UUID.randomUUID(), tenantId, branchId, "Musculación Abierta", "MUSC", "#0EA5E9",
            "fitness", DisciplineMode.OPEN_AREA, true, null
        );
        Discipline spinning = new Discipline(
            UUID.randomUUID(), tenantId, branchId, "Spinning", "SPIN", "#F97316",
            "bolt", DisciplineMode.DIRECTED_CLASS, false, null
        );

        // Lunes=bit0(1), Miércoles=bit2(4), Viernes=bit4(16) => mask 21
        ShiftTemplate openMorning = new ShiftTemplate(
            UUID.randomUUID(), tenantId, branchId, openGym.getId(), spaceMainId, coachAnaId,
            "Turno Mañana Sala", 21, LocalTime.of(6, 0), LocalTime.of(10, 0),
            LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), null
        );
        // Lunes=1 08:00-09:00 solapado con 06:00-10:00
        ShiftTemplate spinMonday = new ShiftTemplate(
            UUID.randomUUID(), tenantId, branchId, spinning.getId(), spaceSpinId, coachLuisId,
            "Spinning Mañana", 1, LocalTime.of(8, 0), LocalTime.of(9, 0),
            LocalDate.of(2026, 12, 1), null, null
        );

        // 2026-12-07 es Lunes, 2026-12-09 es Miércoles, 2026-12-11 es Viernes
        ShiftOccurrence substitutionWed = new ShiftOccurrence(
            UUID.randomUUID(), tenantId, branchId, openMorning.getId(),
            LocalDate.of(2026, 12, 9), LocalTime.of(6, 0), LocalTime.of(10, 0),
            openGym.getId(), spaceMainId, coachLuisId, coachAnaId,
            ShiftCoverageStatus.SUBSTITUTED, "Suplencia aprobada"
        );
        ShiftOccurrence cancelFri = new ShiftOccurrence(
            UUID.randomUUID(), tenantId, branchId, openMorning.getId(),
            LocalDate.of(2026, 12, 11), LocalTime.of(6, 0), LocalTime.of(10, 0),
            openGym.getId(), spaceMainId, coachAnaId, coachAnaId,
            ShiftCoverageStatus.CANCELLED, "Feriado"
        );
        ShiftOccurrence adHocSat = new ShiftOccurrence(
            UUID.randomUUID(), tenantId, branchId, null,
            LocalDate.of(2026, 12, 12), LocalTime.of(9, 0), LocalTime.of(11, 0),
            spinning.getId(), spaceSpinId, coachLuisId, null,
            ShiftCoverageStatus.COVERED, "Masterclass sábado"
        );

        List<CalendarShiftDto> projected = ScheduleCalendarProjector.project(
            LocalDate.of(2026, 12, 7),
            LocalDate.of(2026, 12, 13),
            List.of(openMorning, spinMonday),
            List.of(substitutionWed, cancelFri, adHocSat),
            Map.of(openGym.getId(), openGym, spinning.getId(), spinning),
            Map.of(spaceMainId, "Planta Principal", spaceSpinId, "Salón B"),
            Map.of(coachAnaId, "Ana Pérez", coachLuisId, "Luis Gómez")
        );

        assertThat(projected).hasSize(5);

        // Lunes: ambos solapados entre 08:00 y 09:00
        List<CalendarShiftDto> monday = projected.stream()
            .filter(s -> s.shiftDate().equals(LocalDate.of(2026, 12, 7)))
            .toList();
        assertThat(monday).hasSize(2);
        assertThat(monday).allSatisfy(s -> {
            assertThat(s.hasOverlap()).isTrue();
            assertThat(s.overlappingCount()).isEqualTo(2);
        });

        // Miércoles: suplencia de Luis por Ana
        CalendarShiftDto wed = projected.stream()
            .filter(s -> s.shiftDate().equals(LocalDate.of(2026, 12, 9)))
            .findFirst().orElseThrow();
        assertThat(wed.coverageStatus()).isEqualTo(ShiftCoverageStatus.SUBSTITUTED);
        assertThat(wed.assignedStaffId()).isEqualTo(coachLuisId);
        assertThat(wed.originalStaffId()).isEqualTo(coachAnaId);
        assertThat(wed.hasOverlap()).isFalse();

        // Viernes: cancelado
        CalendarShiftDto fri = projected.stream()
            .filter(s -> s.shiftDate().equals(LocalDate.of(2026, 12, 11)))
            .findFirst().orElseThrow();
        assertThat(fri.coverageStatus()).isEqualTo(ShiftCoverageStatus.CANCELLED);

        // Sábado: ad-hoc
        CalendarShiftDto sat = projected.stream()
            .filter(s -> s.shiftDate().equals(LocalDate.of(2026, 12, 12)))
            .findFirst().orElseThrow();
        assertThat(sat.adHoc()).isTrue();
        assertThat(sat.templateId()).isNull();
        assertThat(sat.coverageStatus()).isEqualTo(ShiftCoverageStatus.COVERED);
    }
}
