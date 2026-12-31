package com.restaurant.app.modules.compensation.internal.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.restaurant.app.modules.compensation.internal.domain.AttributionSource.AUTO_SINGLE_PLAN;
import static com.restaurant.app.modules.compensation.internal.domain.AttributionSource.OPERATOR_OVERRIDE;
import static com.restaurant.app.modules.compensation.internal.domain.AttributionSource.PREFERRED_SCHEDULE;
import static com.restaurant.app.modules.compensation.internal.domain.AttributionSource.PRIORITY_CASCADE;
import static org.assertj.core.api.Assertions.assertThat;

class AttributionPipelineTest {

    private static final LocalDate DAY = LocalDate.of(2026, 6, 1);
    private static final UUID CROSSFIT = UUID.randomUUID();
    private static final UUID GYM = UUID.randomUUID();
    private static final UUID MEMBER = UUID.randomUUID();
    private static final UUID CONTRACT = UUID.randomUUID();

    private static final PlanDiscipline CROSSFIT_ONCE = new PlanDiscipline(CROSSFIT, true, 1, 1, new BigDecimal("70"));
    private static final PlanDiscipline GYM_FREE = new PlanDiscipline(GYM, false, null, 2, new BigDecimal("30"));
    private static final List<PlanDiscipline> COMBO = List.of(CROSSFIT_ONCE, GYM_FREE);

    private static final ClassShift CF_7 = shift("cf7", CROSSFIT, true, "07:00", "08:00");
    private static final ClassShift CF_19 = shift("cf19", CROSSFIT, true, "19:00", "20:00");
    private static final ClassShift GYM_DAY = shift("gym", GYM, false, "06:00", "22:00");
    private static final List<ClassShift> TIMETABLE = List.of(CF_7, CF_19, GYM_DAY);

    private static ClassShift shift(String key, UUID discipline, boolean directed, String from, String to) {
        return new ClassShift(key, discipline, directed, DAY, LocalTime.parse(from), LocalTime.parse(to), null);
    }

    private static CheckIn at(String time, List<PlanDiscipline> plan) {
        return at(time, plan, List.of(), List.of());
    }

    private static CheckIn at(String time, List<PlanDiscipline> plan, List<HabitualSchedule> schedules, List<UUID> operator) {
        LocalDateTime local = DAY.atTime(LocalTime.parse(time));
        return new CheckIn(UUID.randomUUID(), MEMBER, CONTRACT, local.toInstant(ZoneOffset.UTC), local, plan, schedules, operator);
    }

    private static Map<UUID, Attribution> resolve(AttributionRule rule, CheckIn... checkIns) {
        return AttributionPipeline.resolve(Arrays.asList(checkIns), TIMETABLE, rule, 60);
    }

    private static List<UUID> disciplinesOf(Attribution attribution) {
        return attribution.credits().stream().map(Attribution.Credit::disciplineId).toList();
    }

    @Test
    void singleDisciplinePlanNeedsNoRule() {
        CheckIn late = at("07:35", List.of(CROSSFIT_ONCE));

        Attribution result = resolve(AttributionRule.defaults(), late).get(late.id());

        assertThat(result.source()).isEqualTo(AUTO_SINGLE_PLAN);
        assertThat(result.credits().get(0).shiftKeys()).containsExactly("cf7");
    }

    @Test
    void planWithoutDisciplinesIsLeftToTheTimetable() {
        CheckIn legacy = at("07:05", List.of());

        assertThat(resolve(AttributionRule.defaults(), legacy)).isEmpty();
    }

    @Test
    void classWindowAcceptsFifteenMinutesBeforeAndAfterTheStart() {
        for (String time : List.of("06:45", "07:15")) {
            CheckIn checkIn = at(time, COMBO);
            assertThat(disciplinesOf(resolve(AttributionRule.defaults(), checkIn).get(checkIn.id())))
                .as(time).containsExactly(CROSSFIT);
        }
        CheckIn middleOfClass = at("07:35", COMBO);
        assertThat(disciplinesOf(resolve(AttributionRule.defaults(), middleOfClass).get(middleOfClass.id())))
            .containsExactly(GYM);
    }

    @Test
    void freeDisciplineAcceptsAnyTimeOfItsShift() {
        CheckIn noon = at("12:00", COMBO);

        Attribution result = resolve(AttributionRule.defaults(), noon).get(noon.id());

        assertThat(result.source()).isEqualTo(PRIORITY_CASCADE);
        assertThat(result.credits().get(0).shiftKeys()).containsExactly("gym");
    }

    @Test
    void secondVisitGoesToTheNextDisciplineOnceTheDailyLimitIsUsed() {
        CheckIn morning = at("06:55", COMBO);
        CheckIn evening = at("18:55", COMBO);

        Map<UUID, Attribution> result = resolve(AttributionRule.defaults(), evening, morning);

        assertThat(disciplinesOf(result.get(morning.id()))).containsExactly(CROSSFIT);
        assertThat(disciplinesOf(result.get(evening.id()))).containsExactly(GYM);
    }

    @Test
    void habitualScheduleIsReservedBeforeTheCascadeSpendsTheLimit() {
        List<HabitualSchedule> evenings = List.of(
            new HabitualSchedule(CROSSFIT, null, LocalTime.of(19, 0), LocalTime.of(20, 0), Set.of(DayOfWeek.MONDAY)));
        CheckIn morning = at("06:55", COMBO, evenings, List.of());
        CheckIn evening = at("18:55", COMBO, evenings, List.of());

        Map<UUID, Attribution> result = resolve(AttributionRule.defaults(), morning, evening);

        assertThat(result.get(evening.id()).source()).isEqualTo(PREFERRED_SCHEDULE);
        assertThat(disciplinesOf(result.get(evening.id()))).containsExactly(CROSSFIT);
        assertThat(disciplinesOf(result.get(morning.id()))).containsExactly(GYM);
    }

    @Test
    void operatorAssignmentWinsAndMayNameSeveralDisciplines() {
        CheckIn assigned = at("07:05", COMBO, List.of(), List.of(CROSSFIT, GYM));

        Attribution result = resolve(AttributionRule.defaults(), assigned).get(assigned.id());

        assertThat(result.source()).isEqualTo(OPERATOR_OVERRIDE);
        assertThat(disciplinesOf(result)).containsExactly(CROSSFIT, GYM);
    }

    @Test
    void arrivalOrderIgnoresPriorityAndLimitAndTakesActiveClassesFirst() {
        List<PlanDiscipline> gymFirst = List.of(
            new PlanDiscipline(GYM, false, null, 1, new BigDecimal("30")),
            new PlanDiscipline(CROSSFIT, true, 1, 2, new BigDecimal("70")));
        AttributionRule arrival = new AttributionRule(
            List.of(AttributionStep.PRIORITY_CASCADE), OrderingMode.CHRONOLOGICAL_ORDER, 15, 15, false);
        CheckIn morning = at("06:55", gymFirst);
        CheckIn evening = at("18:55", gymFirst);

        Map<UUID, Attribution> result = resolve(arrival, morning, evening);

        assertThat(disciplinesOf(result.get(morning.id()))).containsExactly(CROSSFIT);
        assertThat(disciplinesOf(result.get(evening.id()))).containsExactly(CROSSFIT);
    }

    @Test
    void outsideEveryShiftTheVisitStaysPendingReview() {
        CheckIn night = at("23:00", COMBO);

        Attribution result = resolve(AttributionRule.defaults(), night).get(night.id());

        assertThat(result.source()).isNull();
        assertThat(result.credits()).isEmpty();
    }

    @Test
    void repeatedScanInTheSameDisciplineCountsOnce() {
        CheckIn first = at("12:00", COMBO);
        CheckIn repeated = at("12:01", COMBO);

        Map<UUID, Attribution> result = resolve(AttributionRule.defaults(), first, repeated);

        assertThat(result.get(first.id()).credits().get(0).duplicate()).isFalse();
        assertThat(result.get(repeated.id()).credits().get(0).duplicate()).isTrue();
    }

    @Test
    void twoDisciplinesWithinTheWindowBothCount() {
        CheckIn crossfit = at("07:00", COMBO);
        CheckIn gym = at("07:40", COMBO);

        Map<UUID, Attribution> result = resolve(AttributionRule.defaults(), crossfit, gym);

        assertThat(disciplinesOf(result.get(gym.id()))).containsExactly(GYM);
        assertThat(result.get(gym.id()).credits().get(0).duplicate()).isFalse();
    }
}
