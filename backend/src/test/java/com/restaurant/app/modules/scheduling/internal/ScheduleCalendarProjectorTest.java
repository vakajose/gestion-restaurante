package com.restaurant.app.modules.scheduling.internal;

import com.restaurant.app.modules.scheduling.api.CalendarShiftDto;
import com.restaurant.app.modules.scheduling.api.DisciplineMode;
import com.restaurant.app.modules.scheduling.api.ShiftCoverageStatus;
import com.restaurant.app.modules.scheduling.api.ShiftOverlapReason;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class ScheduleCalendarProjectorTest {

    @Test
    @DisplayName("Proyecta plantillas por máscara semanal, aplica suplencias/cancelaciones/ad-hoc y admite turnos simultáneos")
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
        // Lunes=1 08:00-09:00, dentro de 06:00-10:00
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

        // Lunes: horarios cruzados, pero con colaborador y salón distintos
        List<CalendarShiftDto> monday = projected.stream()
            .filter(s -> s.shiftDate().equals(LocalDate.of(2026, 12, 7)))
            .toList();
        assertThat(monday).hasSize(2);
        assertThat(monday).allSatisfy(s -> {
            assertThat(s.hasOverlap()).isFalse();
            assertThat(s.overlappingCount()).isZero();
            assertThat(s.overlapReasons()).isEmpty();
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

    @ParameterizedTest(name = "mismo colaborador={0}, mismo salón={1} → {2}")
    @MethodSource("crossedShifts")
    @DisplayName("Solo hay solapamiento si los turnos cruzados comparten colaborador o salón (BUG-1109)")
    void marksOverlapOnlyWhenSharingCoachOrSpace(UUID otherCoach, UUID otherSpace, List<ShiftOverlapReason> expected) {
        List<CalendarShiftDto> shifts = projectMonday(
            template(COACH, SPACE, 8, 10), template(otherCoach, otherSpace, 9, 11));

        assertThat(shifts).hasSize(2).allSatisfy(shift -> {
            assertThat(shift.overlapReasons()).isEqualTo(expected);
            assertThat(shift.hasOverlap()).isEqualTo(!expected.isEmpty());
            assertThat(shift.overlappingCount()).isEqualTo(expected.isEmpty() ? 0 : 2);
        });
    }

    static Stream<Arguments> crossedShifts() {
        return Stream.of(
            Arguments.of(OTHER_COACH, OTHER_SPACE, List.of()),
            Arguments.of(COACH, OTHER_SPACE, List.of(ShiftOverlapReason.COACH_CONFLICT)),
            Arguments.of(OTHER_COACH, SPACE, List.of(ShiftOverlapReason.SPACE_CONFLICT)),
            Arguments.of(COACH, SPACE, List.of(ShiftOverlapReason.COACH_CONFLICT, ShiftOverlapReason.SPACE_CONFLICT)));
    }

    @Test
    @DisplayName("Sin colaborador ni salón asignados, o en horarios seguidos, no hay solapamiento")
    void unassignedOrConsecutiveShiftsDoNotOverlap() {
        assertThat(projectMonday(template(null, null, 8, 10), template(null, null, 9, 11)))
            .hasSize(2).noneMatch(CalendarShiftDto::hasOverlap);
        assertThat(projectMonday(template(COACH, SPACE, 8, 10), template(COACH, SPACE, 10, 11)))
            .hasSize(2).noneMatch(CalendarShiftDto::hasOverlap);
    }

    private static final UUID TENANT = UUID.randomUUID();
    private static final UUID BRANCH = UUID.randomUUID();
    private static final UUID COACH = UUID.randomUUID();
    private static final UUID OTHER_COACH = UUID.randomUUID();
    private static final UUID SPACE = UUID.randomUUID();
    private static final UUID OTHER_SPACE = UUID.randomUUID();
    private static final LocalDate MONDAY = LocalDate.of(2026, 12, 7);

    private static ShiftTemplate template(UUID coach, UUID space, int fromHour, int toHour) {
        return new ShiftTemplate(UUID.randomUUID(), TENANT, BRANCH, UUID.randomUUID(), space, coach, "Turno", 1,
            LocalTime.of(fromHour, 0), LocalTime.of(toHour, 0), MONDAY, null, null);
    }

    private static List<CalendarShiftDto> projectMonday(ShiftTemplate... templates) {
        return ScheduleCalendarProjector.project(
            MONDAY, MONDAY, List.of(templates), List.of(), Map.of(), Map.of(), Map.of());
    }
}
