package com.restaurant.app.modules.subscriptions.internal;

import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.UnauthorizedOperationException;
import com.restaurant.app.modules.customers.api.CustomerStatus;
import com.restaurant.app.modules.subscriptions.api.AccessDecision;
import com.restaurant.app.modules.subscriptions.api.ActivePlanExpiryDto;
import com.restaurant.app.modules.subscriptions.api.BranchScope;
import com.restaurant.app.modules.subscriptions.api.PlanMode;
import com.restaurant.app.modules.subscriptions.api.SubscriptionStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SubscriptionDomainEngineTest {

    private final UUID tenantId = UUID.randomUUID();
    private final UUID branchA = UUID.randomUUID();
    private final UUID branchB = UUID.randomUUID();
    private final UUID customerId = UUID.randomUUID();
    private final UUID actorId = UUID.randomUUID();

    private SubscriptionPlan durationPlan(boolean allowFreeze, int maxFreezeDays, int priority) {
        SubscriptionPlan plan = new SubscriptionPlan(tenantId, "Mensualidad Full", PlanMode.DURATION);
        plan.setDurationDays(30);
        plan.setBranchScope(BranchScope.ALL_BRANCHES);
        plan.setAllowedDaysMask("MON,TUE,WED,THU,FRI,SAT,SUN");
        plan.setAllowFreeze(allowFreeze);
        plan.setMaxFreezeDays(maxFreezeDays);
        plan.setSelectionPriority(priority);
        return plan;
    }

    private SubscriptionPlan sessionPackPlan(int sessions, int priority) {
        SubscriptionPlan plan = new SubscriptionPlan(tenantId, "Pack 10 Sesiones", PlanMode.SESSION_PACK);
        plan.setDurationDays(90);
        plan.setTotalSessions(sessions);
        plan.setBranchScope(BranchScope.ALL_BRANCHES);
        plan.setAllowedDaysMask("MON,TUE,WED,THU,FRI,SAT,SUN");
        plan.setSelectionPriority(priority);
        return plan;
    }

    @Test
    @DisplayName("N1: Estado SCHEDULED/ACTIVE, reprogramación permitida solo si usedCount==0 y congelamiento extiende endDate")
    void stateTransitionsFreezeAndReschedule() {
        LocalDate today = LocalDate.of(2026, 11, 2); // Lunes
        SubscriptionPlan plan = durationPlan(true, 10, 100);
        LocalDate end = SubscriptionStateEngine.computeEndDate(PlanMode.DURATION, 30, today, 1);
        assertThat(end).isEqualTo(today.plusDays(29));

        CustomerSubscription sub = new CustomerSubscription(
            tenantId, branchA, customerId, UUID.randomUUID(), SubscriptionStatus.ACTIVE, today, end
        );

        // Reprogramar fecha sin consumo cambia inicio, fin y pasa a SCHEDULED si es futuro
        SubscriptionStateEngine.rescheduleStartDate(sub, today.plusDays(5), today);
        assertThat(sub.getStartDate()).isEqualTo(today.plusDays(5));
        assertThat(sub.getEndDate()).isEqualTo(today.plusDays(34));
        assertThat(sub.getStatus()).isEqualTo(SubscriptionStatus.SCHEDULED);

        // Regresar a hoy -> ACTIVE
        SubscriptionStateEngine.rescheduleStartDate(sub, today, today);
        assertThat(sub.getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);

        // Freeze 4 días extiende vigencia 4 días y pasa a FROZEN
        SubscriptionFreeze freeze = SubscriptionStateEngine.freeze(
            sub, plan, List.of(), today.plusDays(1), today.plusDays(4), "Viaje", actorId
        );
        assertThat(freeze.getDaysExtended()).isEqualTo(4);
        assertThat(sub.getEndDate()).isEqualTo(today.plusDays(33));
        assertThat(sub.getStatus()).isEqualTo(SubscriptionStatus.FROZEN);

        // Unfreeze regresa a ACTIVE
        SubscriptionStateEngine.unfreeze(sub, today);
        assertThat(sub.getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);

        // Si ya tiene consumo, reprogramar fecha de inicio falla
        sub.setUsedCount(1);
        assertThatThrownBy(() -> SubscriptionStateEngine.rescheduleStartDate(sub, today.plusDays(2), today))
            .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    @DisplayName("N1: Política de cancelación con uso exige permiso o bloquea según gym.subscription_cancel_used_policy")
    void cancelUsedPolicyEnforced() {
        LocalDate today = LocalDate.of(2026, 11, 2);
        CustomerSubscription sub = new CustomerSubscription(
            tenantId, branchA, customerId, UUID.randomUUID(), SubscriptionStatus.ACTIVE, today, today.plusDays(29)
        );
        sub.setUsedCount(2);

        assertThatThrownBy(() ->
            SubscriptionStateEngine.cancel(sub, "BLOCK_USED_CANCELLATION", true, "Error", actorId, actorId)
        ).isInstanceOf(BusinessRuleException.class);

        assertThatThrownBy(() ->
            SubscriptionStateEngine.cancel(sub, "REQUIRE_ADMIN_AUTH", false, "Error", actorId, actorId)
        ).isInstanceOf(UnauthorizedOperationException.class);

        SubscriptionStateEngine.cancel(sub, "REQUIRE_ADMIN_AUTH", true, "Autorizado admin", actorId, actorId);
        assertThat(sub.getStatus()).isEqualTo(SubscriptionStatus.CANCELLED);
        assertThat(sub.getCancelledReason()).isEqualTo("Autorizado admin");
    }

    @Test
    @DisplayName("N1: Estrategia Multi-Plan PRESERVE_LIMITED_FIRST vs CONSUME_LIMITED_FIRST")
    void multiPlanSelectionStrategies() {
        LocalDate monday = LocalDate.of(2026, 11, 2);
        SubscriptionPlan unlimited = durationPlan(false, 0, 100);
        SubscriptionPlan pack = sessionPackPlan(10, 50);

        CustomerSubscription unlimitedSub = new CustomerSubscription(
            tenantId, branchA, customerId, UUID.randomUUID(), SubscriptionStatus.ACTIVE, monday, monday.plusDays(25)
        );
        CustomerSubscription packSub = new CustomerSubscription(
            tenantId, branchA, customerId, UUID.randomUUID(), SubscriptionStatus.ACTIVE, monday, monday.plusDays(10)
        );
        packSub.setInitialSessions(10);
        packSub.setRemainingSessions(8);

        List<CheckInPolicyEngine.PlanCandidate> candidates = List.of(
            new CheckInPolicyEngine.PlanCandidate(packSub, pack, Set.of(), 0, null),
            new CheckInPolicyEngine.PlanCandidate(unlimitedSub, unlimited, Set.of(), 0, null)
        );

        Instant now = Instant.now();
        var preserveCfg = new CheckInPolicyEngine.PolicyConfig(0, 5, 5, "LIMITED_ONLY", "PRESERVE_LIMITED_FIRST");
        var preserveOutcome = CheckInPolicyEngine.evaluate(
            CustomerStatus.ACTIVE, candidates, preserveCfg, branchA, monday, LocalTime.of(9, 0), now, null
        );
        assertThat(preserveOutcome.decision()).isEqualTo(AccessDecision.GRANTED);
        assertThat(preserveOutcome.selectedPlan().getName()).isEqualTo("Mensualidad Full");

        var consumeCfg = new CheckInPolicyEngine.PolicyConfig(0, 5, 5, "LIMITED_ONLY", "CONSUME_LIMITED_FIRST");
        var consumeOutcome = CheckInPolicyEngine.evaluate(
            CustomerStatus.ACTIVE, candidates, consumeCfg, branchA, monday, LocalTime.of(9, 0), now, null
        );
        assertThat(consumeOutcome.decision()).isEqualTo(AccessDecision.GRANTED);
        assertThat(consumeOutcome.selectedPlan().getName()).isEqualTo("Pack 10 Sesiones");
        assertThat(consumeOutcome.remainingSessions()).isEqualTo(7);
    }

    @Test
    @DisplayName("N1: Specification Chain valida sucursal, horario, días de gracia y anti-rebote LIMITED_ONLY")
    void specificationChainGraceAndAntipassback() {
        LocalDate monday = LocalDate.of(2026, 11, 2);
        Instant now = Instant.now();

        SubscriptionPlan morningSingle = durationPlan(false, 0, 100);
        morningSingle.setBranchScope(BranchScope.SINGLE_BRANCH);
        morningSingle.setDefaultBranchId(branchA);
        morningSingle.setAllowedDaysMask("MON,WED,FRI");
        morningSingle.setAllowedTimeFrom(LocalTime.of(6, 0));
        morningSingle.setAllowedTimeTo(LocalTime.of(12, 0));

        CustomerSubscription expired2DaysAgo = new CustomerSubscription(
            tenantId, branchA, customerId, UUID.randomUUID(), SubscriptionStatus.ACTIVE,
            monday.minusDays(32), monday.minusDays(2)
        );

        var candidates = List.of(
            new CheckInPolicyEngine.PlanCandidate(expired2DaysAgo, morningSingle, Set.of(), 0, null)
        );

        // Otra sucursal -> WRONG_BRANCH
        var cfgGrace = new CheckInPolicyEngine.PolicyConfig(3, 5, 5, "LIMITED_ONLY", "PRESERVE_LIMITED_FIRST");
        var wrongBranch = CheckInPolicyEngine.evaluate(
            CustomerStatus.ACTIVE, candidates, cfgGrace, branchB, monday, LocalTime.of(9, 0), now, null
        );
        assertThat(wrongBranch.decision()).isEqualTo(AccessDecision.DENIED);
        assertThat(wrongBranch.denialReason()).isEqualTo("WRONG_BRANCH");

        // Fuera de horario -> OUTSIDE_HOURS
        var outsideHours = CheckInPolicyEngine.evaluate(
            CustomerStatus.ACTIVE, candidates, cfgGrace, branchA, monday, LocalTime.of(15, 0), now, null
        );
        assertThat(outsideHours.decision()).isEqualTo(AccessDecision.DENIED);
        assertThat(outsideHours.denialReason()).isEqualTo("OUTSIDE_HOURS");

        // Dentro de gracia (2 días vencido <= 3 días gracia) -> GRANTED_GRACE
        var graceGranted = CheckInPolicyEngine.evaluate(
            CustomerStatus.ACTIVE, candidates, cfgGrace, branchA, monday, LocalTime.of(9, 30), now, null
        );
        assertThat(graceGranted.decision()).isEqualTo(AccessDecision.GRANTED_GRACE);

        // Anti-rebote LIMITED_ONLY no bloquea plan ilimitado reciente, pero sí bloquea SESSION_PACK reciente
        SubscriptionPlan pack = sessionPackPlan(5, 100);
        CustomerSubscription packSub = new CustomerSubscription(
            tenantId, branchA, customerId, UUID.randomUUID(), SubscriptionStatus.ACTIVE, monday, monday.plusDays(15)
        );
        packSub.setRemainingSessions(5);
        var packCandidates = List.of(
            new CheckInPolicyEngine.PlanCandidate(packSub, pack, Set.of(), 0, now.minus(2, ChronoUnit.MINUTES))
        );
        var antipassbackDenied = CheckInPolicyEngine.evaluate(
            CustomerStatus.ACTIVE, packCandidates, cfgGrace, branchA, monday, LocalTime.of(9, 30), now, now.minus(2, ChronoUnit.MINUTES)
        );
        assertThat(antipassbackDenied.decision()).isEqualTo(AccessDecision.DENIED);
        assertThat(antipassbackDenied.denialReason()).isEqualTo("ANTIPASSBACK_ACTIVE");
    }

    @Test
    @DisplayName("N1: extractDisplayPlans retorna hasta 2 planes activos ordenados ascendentemente por fecha de vencimiento")
    void extractDisplayPlansReturnsTopTwoActiveAscending() {
        LocalDate today = LocalDate.of(2026, 12, 22);

        SubscriptionPlan planA = new SubscriptionPlan(tenantId, "Plan A Mensual", PlanMode.DURATION);
        SubscriptionPlan planB = new SubscriptionPlan(tenantId, "Plan B Trimestral", PlanMode.DURATION);
        SubscriptionPlan planC = new SubscriptionPlan(tenantId, "Plan C Anual", PlanMode.DURATION);
        SubscriptionPlan planCancelled = new SubscriptionPlan(tenantId, "Plan Cancelado", PlanMode.DURATION);

        CustomerSubscription subC = new CustomerSubscription(
            tenantId, branchA, customerId, UUID.randomUUID(), SubscriptionStatus.ACTIVE, today.minusDays(5), today.plusDays(60)
        );
        CustomerSubscription subA = new CustomerSubscription(
            tenantId, branchA, customerId, UUID.randomUUID(), SubscriptionStatus.ACTIVE, today.minusDays(20), today.plusDays(5)
        );
        CustomerSubscription subB = new CustomerSubscription(
            tenantId, branchA, customerId, UUID.randomUUID(), SubscriptionStatus.ACTIVE, today.minusDays(10), today.plusDays(15)
        );
        CustomerSubscription subCancelled = new CustomerSubscription(
            tenantId, branchA, customerId, UUID.randomUUID(), SubscriptionStatus.CANCELLED, today.minusDays(2), today.plusDays(1)
        );
        CustomerSubscription subExpiredOld = new CustomerSubscription(
            tenantId, branchA, customerId, UUID.randomUUID(), SubscriptionStatus.EXPIRED, today.minusDays(40), today.minusDays(10)
        );

        var candidates = List.of(
            new CheckInPolicyEngine.PlanCandidate(subC, planC, Set.of(), 0, null),
            new CheckInPolicyEngine.PlanCandidate(subCancelled, planCancelled, Set.of(), 0, null),
            new CheckInPolicyEngine.PlanCandidate(subExpiredOld, planA, Set.of(), 0, null),
            new CheckInPolicyEngine.PlanCandidate(subB, planB, Set.of(), 0, null),
            new CheckInPolicyEngine.PlanCandidate(subA, planA, Set.of(), 0, null)
        );

        List<ActivePlanExpiryDto> result = CheckInPolicyEngine.extractDisplayPlans(candidates, today, 3, subB);
        assertThat(result).hasSize(2);
        assertThat(result.get(0).planName()).isEqualTo("Plan A Mensual");
        assertThat(result.get(0).endDate()).isEqualTo(today.plusDays(5));
        assertThat(result.get(0).daysRemaining()).isEqualTo(6);
        assertThat(result.get(0).expired()).isFalse();

        assertThat(result.get(1).planName()).isEqualTo("Plan B Trimestral");
        assertThat(result.get(1).endDate()).isEqualTo(today.plusDays(15));
        assertThat(result.get(1).daysRemaining()).isEqualTo(16);
        assertThat(result.get(1).expired()).isFalse();
    }

    @Test
    @DisplayName("N1: extractDisplayPlans retorna hasta 2 planes vencidos más recientes cuando no hay activos (DENIED)")
    void extractDisplayPlansFallsBackToMostRecentlyExpired() {
        LocalDate today = LocalDate.of(2026, 12, 22);

        SubscriptionPlan planOld = new SubscriptionPlan(tenantId, "Plan Antiguo", PlanMode.DURATION);
        SubscriptionPlan planRecent1 = new SubscriptionPlan(tenantId, "Plan Vencido Reciente", PlanMode.DURATION);
        SubscriptionPlan planRecent2 = new SubscriptionPlan(tenantId, "Plan Vencido Anterior", PlanMode.DURATION);
        SubscriptionPlan planCancelled = new SubscriptionPlan(tenantId, "Plan Cancelado", PlanMode.DURATION);

        CustomerSubscription subOld = new CustomerSubscription(
            tenantId, branchA, customerId, UUID.randomUUID(), SubscriptionStatus.EXPIRED, today.minusDays(120), today.minusDays(90)
        );
        CustomerSubscription subRecent2 = new CustomerSubscription(
            tenantId, branchA, customerId, UUID.randomUUID(), SubscriptionStatus.EXPIRED, today.minusDays(50), today.minusDays(20)
        );
        CustomerSubscription subRecent1 = new CustomerSubscription(
            tenantId, branchA, customerId, UUID.randomUUID(), SubscriptionStatus.ACTIVE, today.minusDays(35), today.minusDays(4)
        );
        CustomerSubscription subCancelled = new CustomerSubscription(
            tenantId, branchA, customerId, UUID.randomUUID(), SubscriptionStatus.CANCELLED, today.minusDays(10), today.minusDays(1)
        );

        var candidates = List.of(
            new CheckInPolicyEngine.PlanCandidate(subOld, planOld, Set.of(), 0, null),
            new CheckInPolicyEngine.PlanCandidate(subCancelled, planCancelled, Set.of(), 0, null),
            new CheckInPolicyEngine.PlanCandidate(subRecent2, planRecent2, Set.of(), 0, null),
            new CheckInPolicyEngine.PlanCandidate(subRecent1, planRecent1, Set.of(), 0, null)
        );

        List<ActivePlanExpiryDto> result = CheckInPolicyEngine.extractDisplayPlans(candidates, today, 0, null);
        assertThat(result).hasSize(2);
        assertThat(result.get(0).planName()).isEqualTo("Plan Vencido Reciente");
        assertThat(result.get(0).endDate()).isEqualTo(today.minusDays(4));
        assertThat(result.get(0).daysRemaining()).isZero();
        assertThat(result.get(0).expired()).isTrue();

        assertThat(result.get(1).planName()).isEqualTo("Plan Vencido Anterior");
        assertThat(result.get(1).endDate()).isEqualTo(today.minusDays(20));
        assertThat(result.get(1).daysRemaining()).isZero();
        assertThat(result.get(1).expired()).isTrue();
    }

    @Test
    @DisplayName("N1: extractDisplayPlans conserva plan de sesiones recién agotado en el check-in actual y marca gracia como expired=true")
    void extractDisplayPlansKeepsChosenDepletedPackAndMarksGraceExpired() {
        LocalDate today = LocalDate.of(2026, 12, 22);

        SubscriptionPlan pack = sessionPackPlan(5, 100);
        CustomerSubscription packSub = new CustomerSubscription(
            tenantId, branchA, customerId, UUID.randomUUID(), SubscriptionStatus.EXPIRED, today.minusDays(5), today.plusDays(10)
        );
        packSub.setRemainingSessions(0);

        SubscriptionPlan gracePlan = new SubscriptionPlan(tenantId, "Plan En Gracia", PlanMode.DURATION);
        CustomerSubscription graceSub = new CustomerSubscription(
            tenantId, branchA, customerId, UUID.randomUUID(), SubscriptionStatus.ACTIVE, today.minusDays(32), today.minusDays(2)
        );

        var candidates = List.of(
            new CheckInPolicyEngine.PlanCandidate(packSub, pack, Set.of(), 1, Instant.now()),
            new CheckInPolicyEngine.PlanCandidate(graceSub, gracePlan, Set.of(), 0, null)
        );

        List<ActivePlanExpiryDto> result = CheckInPolicyEngine.extractDisplayPlans(candidates, today, 3, packSub);
        assertThat(result).hasSize(2);
        assertThat(result.get(0).planName()).isEqualTo("Plan En Gracia");
        assertThat(result.get(0).endDate()).isEqualTo(today.minusDays(2));
        assertThat(result.get(0).daysRemaining()).isZero();
        assertThat(result.get(0).expired()).isTrue();

        assertThat(result.get(1).planName()).isEqualTo("Pack 10 Sesiones");
        assertThat(result.get(1).remainingSessions()).isZero();
        assertThat(result.get(1).endDate()).isEqualTo(today.plusDays(10));
        assertThat(result.get(1).expired()).isFalse();
    }
}
