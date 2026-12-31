package com.restaurant.app.modules.compensation.internal;

import com.restaurant.app.modules.compensation.api.CompensationMode;
import com.restaurant.app.modules.compensation.api.CompensationPolicyConfigDto;
import com.restaurant.app.modules.compensation.api.MultiAccessCapMode;
import com.restaurant.app.modules.compensation.internal.domain.DisciplineShare;
import com.restaurant.app.modules.compensation.internal.domain.ShareKey;
import com.restaurant.app.modules.compensation.api.PlanSessionBreakdownDto;
import com.restaurant.app.modules.compensation.api.SessionValuationBasis;
import com.restaurant.app.modules.scheduling.api.DisciplineMode;
import com.restaurant.app.modules.scheduling.api.ShiftCoverageStatus;
import com.restaurant.app.modules.subscriptions.api.AccessDecision;
import com.restaurant.app.modules.subscriptions.api.GrantedAttendanceRecordDto;
import com.restaurant.app.modules.subscriptions.api.PlanMode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class SubscriptionSessionShareStrategyTest {

    private final SubscriptionSessionShareStrategy strategy = new SubscriptionSessionShareStrategy();

    @Test
    @DisplayName("Modo EFFECTIVE_ATTENDANCES aplica prorrateo determinístico (Opción B) y divide entre el total de asistencias del socio en la sede")
    void effectiveAttendancesProratesAcrossPeriodAndDividesAcrossAllCoaches() {
        UUID subId = UUID.randomUUID();
        UUID planId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        LocalDate subStart = LocalDate.of(2026, 12, 15);
        LocalDate subEnd = LocalDate.of(2027, 1, 14); // 31 días totales; 17 días caen en dic 2026

        // 4 asistencias con Coach A (en total el socio tuvo 6 asistencias válidas en la sede en dic)
        List<GrantedAttendanceRecordDto> coachAAttendances = List.of(
            attendance(customerId, subId, planId, "Mensualidad Libre", PlanMode.DURATION, subStart, subEnd, new BigDecimal("200.00"), null, 31, false),
            attendance(customerId, subId, planId, "Mensualidad Libre", PlanMode.DURATION, subStart, subEnd, new BigDecimal("200.00"), null, 31, false),
            attendance(customerId, subId, planId, "Mensualidad Libre", PlanMode.DURATION, subStart, subEnd, new BigDecimal("200.00"), null, 31, false),
            attendance(customerId, subId, planId, "Mensualidad Libre", PlanMode.DURATION, subStart, subEnd, new BigDecimal("200.00"), null, 31, false)
        );

        CompensationPolicySnapshot policy = new CompensationPolicySnapshot(
            UUID.randomUUID(),
            "Coach 40% Sesiones Efectivas",
            CompensationMode.SUBSCRIPTION_SESSION_SHARE,
            null,
            new BigDecimal("40.00"),
            new CompensationPolicyConfigDto(SessionValuationBasis.EFFECTIVE_ATTENDANCES, null)
        );

        CompensationStrategy.ShiftCalculationResult res = strategy.evaluateShift(
            shiftContext(
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 31),
                policy,
                coachAAttendances,
                Map.of(subId, 6L)
            )
        );

        // 200 * 17/31 = 109.677419; / 6 = 18.279570; * 4 = 73.12; * 40% = 29.25
        assertThat(res.totalSessionValue()).isEqualByComparingTo("73.12");
        assertThat(res.compensationAmount()).isEqualByComparingTo("29.25");
        assertThat(res.planBreakdown()).hasSize(1);
        PlanSessionBreakdownDto planRow = res.planBreakdown().getFirst();
        assertThat(planRow.planName()).isEqualTo("Mensualidad Libre");
        assertThat(planRow.validAttendances()).isEqualTo(4);
        assertThat(planRow.courtesy()).isFalse();
    }

    @Test
    @DisplayName("Modo ASSIGNED_CAPACITY usa días calendario por defecto y divisor opcional de días hábiles cuando 0 < d < días del plan")
    void assignedCapacityRespectsCalendarDaysAndOptionalWorkingDaysDivisor() {
        UUID subId = UUID.randomUUID();
        UUID planId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        LocalDate subStart = LocalDate.of(2026, 12, 1);
        LocalDate subEnd = LocalDate.of(2026, 12, 31); // 31 días calendario

        List<GrantedAttendanceRecordDto> attendances = List.of(
            attendance(customerId, subId, planId, "Mensualidad Libre", PlanMode.DURATION, subStart, subEnd, new BigDecimal("200.00"), null, 31, false),
            attendance(customerId, subId, planId, "Mensualidad Libre", PlanMode.DURATION, subStart, subEnd, new BigDecimal("200.00"), null, 31, false),
            attendance(customerId, subId, planId, "Mensualidad Libre", PlanMode.DURATION, subStart, subEnd, new BigDecimal("200.00"), null, 31, false),
            attendance(customerId, subId, planId, "Mensualidad Libre", PlanMode.DURATION, subStart, subEnd, new BigDecimal("200.00"), null, 31, false)
        );

        // Sin divisor -> 200 / 31 = 6.451613 * 4 = 25.81 -> * 50% = 12.90
        CompensationPolicySnapshot calendarPolicy = new CompensationPolicySnapshot(
            UUID.randomUUID(), "Coach 50% Calendario", CompensationMode.SUBSCRIPTION_SESSION_SHARE,
            null, new BigDecimal("50.00"),
            new CompensationPolicyConfigDto(SessionValuationBasis.ASSIGNED_CAPACITY, null)
        );
        CompensationStrategy.ShiftCalculationResult calendarRes = strategy.evaluateShift(
            shiftContext(subStart, subEnd, calendarPolicy, attendances, Map.of(subId, 4L))
        );
        assertThat(calendarRes.totalSessionValue()).isEqualByComparingTo("25.81");
        assertThat(calendarRes.compensationAmount()).isEqualByComparingTo("12.90");

        // Con divisor 26 días hábiles -> 200 / 26 = 7.692308 * 4 = 30.77 -> * 50% = 15.38
        CompensationPolicySnapshot workingDaysPolicy = new CompensationPolicySnapshot(
            UUID.randomUUID(), "Coach 50% Hábiles", CompensationMode.SUBSCRIPTION_SESSION_SHARE,
            null, new BigDecimal("50.00"),
            new CompensationPolicyConfigDto(SessionValuationBasis.ASSIGNED_CAPACITY, 26)
        );
        CompensationStrategy.ShiftCalculationResult workingRes = strategy.evaluateShift(
            shiftContext(subStart, subEnd, workingDaysPolicy, attendances, Map.of(subId, 4L))
        );
        assertThat(workingRes.totalSessionValue()).isEqualByComparingTo("30.77");
        assertThat(workingRes.compensationAmount()).isEqualByComparingTo("15.38");
    }

    @Test
    @DisplayName("Soporta SESSION_PACK, Pase Diario (1 sesión), cortesías Bs. 0.00 y bandera catalogFallbackUsed")
    void supportsSessionPackDailyPassCourtesyAndCatalogFallback() {
        UUID packSub = UUID.randomUUID();
        UUID daySub = UUID.randomUUID();
        UUID freeSub = UUID.randomUUID();
        UUID packPlan = UUID.randomUUID();
        UUID dayPlan = UUID.randomUUID();
        UUID freePlan = UUID.randomUUID();

        List<GrantedAttendanceRecordDto> attendances = List.of(
            // Paquete 12 sesiones a Bs. 180 -> VRS = 15.00
            attendance(UUID.randomUUID(), packSub, packPlan, "Paquete 12 Sesiones", PlanMode.SESSION_PACK,
                LocalDate.of(2026, 12, 1), LocalDate.of(2027, 1, 15), new BigDecimal("180.00"), 12, 45, true),
            // Pase Diario 1 sesión a Bs. 20 -> VRS = 20.00
            attendance(UUID.randomUUID(), daySub, dayPlan, "Pase Diario", PlanMode.SESSION_PACK,
                LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 10), new BigDecimal("20.00"), 1, 1, false),
            // Prueba Gratuita Bs. 0.00 -> visible como cortesía con valor 0
            attendance(UUID.randomUUID(), freeSub, freePlan, "Prueba Gratuita", PlanMode.SESSION_PACK,
                LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 17), BigDecimal.ZERO, 1, 7, false)
        );

        CompensationPolicySnapshot policy = new CompensationPolicySnapshot(
            UUID.randomUUID(), "Coach 30%", CompensationMode.SUBSCRIPTION_SESSION_SHARE,
            null, new BigDecimal("30.00"),
            new CompensationPolicyConfigDto(SessionValuationBasis.EFFECTIVE_ATTENDANCES, null)
        );

        CompensationStrategy.ShiftCalculationResult res = strategy.evaluateShift(
            shiftContext(
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 31),
                policy,
                attendances,
                Map.of(packSub, 1L, daySub, 1L, freeSub, 1L)
            )
        );

        // Total session value = 15.00 + 20.00 + 0.00 = 35.00 -> * 30% = 10.50
        assertThat(res.totalSessionValue()).isEqualByComparingTo("35.00");
        assertThat(res.compensationAmount()).isEqualByComparingTo("10.50");
        assertThat(res.planBreakdown()).hasSize(3);

        PlanSessionBreakdownDto freeRow = res.planBreakdown().stream()
            .filter(p -> p.planId().equals(freePlan))
            .findFirst().orElseThrow();
        assertThat(freeRow.courtesy()).isTrue();
        assertThat(freeRow.totalSessionValue()).isEqualByComparingTo("0.00");
        assertThat(freeRow.calculatedCompensation()).isEqualByComparingTo("0.00");

        PlanSessionBreakdownDto packRow = res.planBreakdown().stream()
            .filter(p -> p.planId().equals(packPlan))
            .findFirst().orElseThrow();
        assertThat(packRow.catalogFallbackUsed()).isTrue();
        assertThat(packRow.totalSessionValue()).isEqualByComparingTo("15.00");
    }

    private static final LocalDate DEC_1 = LocalDate.of(2026, 12, 1);
    private static final LocalDate DEC_31 = LocalDate.of(2026, 12, 31);

    private BigDecimal valueOfOneVisit(
        PlanMode mode, String paid, Integer sessions, SessionValuationBasis basis, Integer divisor,
        MultiAccessCapMode cap, String weightPct, long visitsInPeriod, long visitsThatDay
    ) {
        UUID subId = UUID.randomUUID();
        UUID disciplineId = UUID.randomUUID();
        GrantedAttendanceRecordDto visit = attendance(
            UUID.randomUUID(), subId, UUID.randomUUID(), "Combo", mode, DEC_1, DEC_31, new BigDecimal(paid), sessions, 31, false);
        CompensationPolicySnapshot policy = new CompensationPolicySnapshot(
            UUID.randomUUID(), "Coach 100%", CompensationMode.SUBSCRIPTION_SESSION_SHARE, null, new BigDecimal("100"),
            new CompensationPolicyConfigDto(basis, divisor, cap));
        LocalDate shiftDate = LocalDate.of(2026, 12, 16);
        return strategy.evaluateShift(new CompensationStrategy.ShiftCalculationContext(
            DEC_1, DEC_31, policy, "shift-1", shiftDate, LocalTime.of(8, 0), LocalTime.of(10, 0), new BigDecimal("2.00"),
            disciplineId, "CrossFit", DisciplineMode.DIRECTED_CLASS, ShiftCoverageStatus.COVERED, List.of(visit), Map.of(subId, 99L),
            Map.of(new ShareKey(subId, disciplineId),
                new DisciplineShare(new BigDecimal(weightPct), visitsInPeriod, Map.of(shiftDate, visitsThatDay)))
        )).totalSessionValue();
    }

    @Test
    void comboPaysEachDisciplineFromItsOwnShare() {
        assertThat(valueOfOneVisit(PlanMode.DURATION, "300", null, SessionValuationBasis.EFFECTIVE_ATTENDANCES, null,
            null, "70", 10, 1)).isEqualByComparingTo("21.00");
    }

    @Test
    void sessionPackAppliesTheShareToTheSessionValue() {
        assertThat(valueOfOneVisit(PlanMode.SESSION_PACK, "240", 12, SessionValuationBasis.EFFECTIVE_ATTENDANCES, null,
            null, "70", 3, 1)).isEqualByComparingTo("14.00");
    }

    @Test
    void assignedCapacitySplitsOneDailyQuotaAmongTheVisitsOfTheDay() {
        assertThat(valueOfOneVisit(PlanMode.DURATION, "260", null, SessionValuationBasis.ASSIGNED_CAPACITY, 26,
            null, "100", 2, 2)).isEqualByComparingTo("5.00");
        assertThat(valueOfOneVisit(PlanMode.DURATION, "260", null, SessionValuationBasis.ASSIGNED_CAPACITY, 26,
            MultiAccessCapMode.UNCAPPED, "100", 2, 2)).isEqualByComparingTo("10.00");
    }

    @Test
    void dailyCapLeavesEffectiveAttendancesAsTheyWere() {
        assertThat(valueOfOneVisit(PlanMode.DURATION, "300", null, SessionValuationBasis.EFFECTIVE_ATTENDANCES, null,
            MultiAccessCapMode.DAILY_BUDGET_SPLIT, "100", 10, 2)).isEqualByComparingTo("30.00");
    }

    private GrantedAttendanceRecordDto attendance(
        UUID customerId,
        UUID subId,
        UUID planId,
        String planName,
        PlanMode mode,
        LocalDate start,
        LocalDate end,
        BigDecimal paidAmount,
        Integer initialSessions,
        Integer durationDays,
        boolean fallback
    ) {
        return new GrantedAttendanceRecordDto(
            UUID.randomUUID(),
            customerId,
            subId,
            Instant.now(),
            AccessDecision.GRANTED,
            planId,
            planName,
            mode,
            start,
            end,
            paidAmount,
            initialSessions,
            durationDays,
            fallback
        );
    }

    private CompensationStrategy.ShiftCalculationContext shiftContext(
        LocalDate from,
        LocalDate to,
        CompensationPolicySnapshot policy,
        List<GrantedAttendanceRecordDto> validAttendances,
        Map<UUID, Long> globalSubCounts
    ) {
        return new CompensationStrategy.ShiftCalculationContext(
            from,
            to,
            policy,
            "shift-1",
            LocalDate.of(2026, 12, 16),
            LocalTime.of(8, 0),
            LocalTime.of(10, 0),
            new BigDecimal("2.00"),
            UUID.randomUUID(),
            "Musculación Abierta",
            DisciplineMode.OPEN_AREA,
            ShiftCoverageStatus.COVERED,
            validAttendances,
            globalSubCounts
        );
    }
}
