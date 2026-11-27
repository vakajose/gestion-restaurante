package com.restaurant.app.modules.subscriptions.internal;

import com.restaurant.app.modules.customers.api.CustomerStatus;
import com.restaurant.app.modules.subscriptions.api.AccessDecision;
import com.restaurant.app.modules.subscriptions.api.BranchScope;
import com.restaurant.app.modules.subscriptions.api.PlanMode;
import com.restaurant.app.modules.subscriptions.api.SubscriptionStatus;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Motor puro de especificaciones (Specification), cadena de validación y
 * estrategia de desempate Multi-Plan para Check-In en gimnasio (ADR-0038).
 */
final class CheckInPolicyEngine {

    record PolicyConfig(
        int graceDays,
        int expiringWarningDays,
        int antipassbackMinutes,
        String antipassbackMode,
        String multiPlanStrategy
    ) {
    }

    record PlanCandidate(
        CustomerSubscription subscription,
        SubscriptionPlan plan,
        Set<UUID> selectedBranchIds,
        long todayCheckinsForSub,
        Instant lastCheckinAtForSub
    ) {
    }

    record EvaluationOutcome(
        AccessDecision decision,
        String denialReason,
        String message,
        CustomerSubscription selectedSubscription,
        SubscriptionPlan selectedPlan,
        long daysRemaining,
        Integer remainingSessions,
        boolean expiringSoon
    ) {
    }

    private record QualifiedCandidate(
        PlanCandidate candidate,
        AccessDecision grantDecision,
        long daysRemaining
    ) {
    }

    private CheckInPolicyEngine() {
    }

    static EvaluationOutcome evaluate(
        CustomerStatus customerStatus,
        List<PlanCandidate> candidates,
        PolicyConfig config,
        UUID targetBranchId,
        LocalDate branchToday,
        LocalTime branchNowTime,
        Instant nowUtc,
        Instant lastCustomerCheckinAt
    ) {
        if (customerStatus != CustomerStatus.ACTIVE) {
            return new EvaluationOutcome(
                AccessDecision.DENIED,
                "CUSTOMER_INACTIVE",
                "El perfil del socio se encuentra inactivo",
                null,
                null,
                0,
                null,
                false
            );
        }

        if (candidates == null || candidates.isEmpty()) {
            return new EvaluationOutcome(
                AccessDecision.DENIED,
                "NO_SUBSCRIPTIONS",
                "El socio no registra suscripciones vigentes",
                null,
                null,
                0,
                null,
                false
            );
        }

        List<QualifiedCandidate> qualified = new ArrayList<>();
        String primaryDenialReason = null;

        for (PlanCandidate candidate : candidates) {
            CustomerSubscription sub = candidate.subscription();
            SubscriptionPlan plan = candidate.plan();
            if (sub.getStatus() == SubscriptionStatus.CANCELLED) {
                continue;
            }
            if (sub.getStatus() == SubscriptionStatus.FROZEN) {
                primaryDenialReason = pickFirst(primaryDenialReason, "SUBSCRIPTION_FROZEN");
                continue;
            }
            if (sub.getStatus() == SubscriptionStatus.SCHEDULED || sub.getStartDate().isAfter(branchToday)) {
                primaryDenialReason = pickFirst(primaryDenialReason, "SUBSCRIPTION_NOT_STARTED");
                continue;
            }
            if (!matchesBranchScope(sub, plan, candidate.selectedBranchIds(), targetBranchId)) {
                primaryDenialReason = pickFirst(primaryDenialReason, "WRONG_BRANCH");
                continue;
            }
            if (!matchesDayOfWeek(plan.getAllowedDaysMask(), branchToday.getDayOfWeek())) {
                primaryDenialReason = pickFirst(primaryDenialReason, "DAY_NOT_ALLOWED");
                continue;
            }
            if (!matchesTimeWindow(plan.getAllowedTimeFrom(), plan.getAllowedTimeTo(), branchNowTime)) {
                primaryDenialReason = pickFirst(primaryDenialReason, "OUTSIDE_HOURS");
                continue;
            }
            if (plan.getMaxCheckinsPerDay() != null && candidate.todayCheckinsForSub() >= plan.getMaxCheckinsPerDay()) {
                primaryDenialReason = pickFirst(primaryDenialReason, "DAILY_LIMIT_REACHED");
                continue;
            }
            if (plan.getPlanMode() == PlanMode.SESSION_PACK
                && (sub.getRemainingSessions() == null || sub.getRemainingSessions() <= 0)) {
                primaryDenialReason = pickFirst(primaryDenialReason, "NO_REMAINING_SESSIONS");
                continue;
            }

            AccessDecision grantDecision;
            long daysRemaining;
            if (!branchToday.isAfter(sub.getEndDate())) {
                grantDecision = AccessDecision.GRANTED;
                daysRemaining = ChronoUnit.DAYS.between(branchToday, sub.getEndDate()) + 1;
            } else if (config.graceDays() > 0 && !branchToday.isAfter(sub.getEndDate().plusDays(config.graceDays()))) {
                grantDecision = AccessDecision.GRANTED_GRACE;
                daysRemaining = 0;
            } else {
                primaryDenialReason = pickFirst(primaryDenialReason, "SUBSCRIPTION_EXPIRED");
                continue;
            }

            qualified.add(new QualifiedCandidate(candidate, grantDecision, daysRemaining));
        }

        if (qualified.isEmpty()) {
            String reason = primaryDenialReason != null ? primaryDenialReason : "SUBSCRIPTION_EXPIRED";
            return new EvaluationOutcome(
                AccessDecision.DENIED,
                reason,
                humanMessageForDenial(reason),
                null,
                null,
                0,
                null,
                false
            );
        }

        boolean consumeLimitedFirst = "CONSUME_LIMITED_FIRST".equalsIgnoreCase(config.multiPlanStrategy());
        Comparator<QualifiedCandidate> comparator = buildMultiPlanComparator(consumeLimitedFirst);
        QualifiedCandidate winner = qualified.stream().min(comparator).orElseThrow();

        CustomerSubscription chosenSub = winner.candidate().subscription();
        SubscriptionPlan chosenPlan = winner.candidate().plan();

        if (isAntipassbackTriggered(config, chosenPlan, winner.candidate().lastCheckinAtForSub(), lastCustomerCheckinAt, nowUtc)) {
            long daysRem = Math.max(0, winner.daysRemaining());
            return new EvaluationOutcome(
                AccessDecision.DENIED,
                "ANTIPASSBACK_ACTIVE",
                "Ingreso reciente detectado (anti-rebote de " + config.antipassbackMinutes() + " min)",
                chosenSub,
                chosenPlan,
                daysRem,
                chosenSub.getRemainingSessions(),
                daysRem > 0 && daysRem <= config.expiringWarningDays()
            );
        }

        long daysRemaining = Math.max(0, winner.daysRemaining());
        Integer nextRemainingSessions = (chosenPlan.getPlanMode() == PlanMode.SESSION_PACK
            && chosenSub.getRemainingSessions() != null)
            ? Integer.valueOf(Math.max(0, chosenSub.getRemainingSessions() - 1))
            : chosenSub.getRemainingSessions();
        boolean expiringSoon = winner.grantDecision() == AccessDecision.GRANTED_GRACE
            || (daysRemaining > 0 && daysRemaining <= config.expiringWarningDays());

        String msg = winner.grantDecision() == AccessDecision.GRANTED_GRACE
            ? "Acceso en período de gracia — renovar membresía"
            : "Bienvenido — acceso concedido";

        return new EvaluationOutcome(
            winner.grantDecision(),
            null,
            msg,
            chosenSub,
            chosenPlan,
            daysRemaining,
            nextRemainingSessions,
            expiringSoon
        );
    }

    private static Comparator<QualifiedCandidate> buildMultiPlanComparator(boolean consumeLimitedFirst) {
        return Comparator
            .comparingInt((QualifiedCandidate qc) -> qc.grantDecision() == AccessDecision.GRANTED ? 0 : 1)
            .thenComparingInt(qc -> {
                boolean isLimited = qc.candidate().plan().getPlanMode() == PlanMode.SESSION_PACK;
                if (consumeLimitedFirst) {
                    return isLimited ? 0 : 1;
                }
                return isLimited ? 1 : 0;
            })
            .thenComparingInt(qc -> consumeLimitedFirst ? 0 : qc.candidate().plan().getSelectionPriority())
            .thenComparing(qc -> qc.candidate().subscription().getEndDate())
            .thenComparingInt(qc -> qc.candidate().plan().getSelectionPriority());
    }

    private static boolean isAntipassbackTriggered(
        PolicyConfig config,
        SubscriptionPlan chosenPlan,
        Instant lastCheckinForSub,
        Instant lastCustomerCheckin,
        Instant nowUtc
    ) {
        if (config.antipassbackMinutes() <= 0 || "DISABLED".equalsIgnoreCase(config.antipassbackMode())) {
            return false;
        }
        boolean planIsLimited = chosenPlan.getPlanMode() == PlanMode.SESSION_PACK
            || chosenPlan.getMaxCheckinsPerDay() != null;
        if ("LIMITED_ONLY".equalsIgnoreCase(config.antipassbackMode()) && !planIsLimited) {
            return false;
        }
        Instant reference = lastCheckinForSub != null ? lastCheckinForSub : lastCustomerCheckin;
        if (reference == null) {
            return false;
        }
        Instant cutoff = nowUtc.minus(config.antipassbackMinutes(), ChronoUnit.MINUTES);
        return reference.isAfter(cutoff);
    }

    private static boolean matchesBranchScope(
        CustomerSubscription sub,
        SubscriptionPlan plan,
        Set<UUID> selectedBranchIds,
        UUID targetBranchId
    ) {
        if (targetBranchId == null || plan.getBranchScope() == BranchScope.ALL_BRANCHES) {
            return true;
        }
        if (plan.getBranchScope() == BranchScope.SELECTED_BRANCHES) {
            return selectedBranchIds != null && selectedBranchIds.contains(targetBranchId);
        }
        UUID singleAllowed = plan.getDefaultBranchId() != null ? plan.getDefaultBranchId() : sub.getBranchId();
        return singleAllowed == null || singleAllowed.equals(targetBranchId);
    }

    private static boolean matchesDayOfWeek(String mask, DayOfWeek dayOfWeek) {
        if (mask == null || mask.isBlank()) {
            return true;
        }
        Map<DayOfWeek, String> codes = Map.of(
            DayOfWeek.MONDAY, "MON",
            DayOfWeek.TUESDAY, "TUE",
            DayOfWeek.WEDNESDAY, "WED",
            DayOfWeek.THURSDAY, "THU",
            DayOfWeek.FRIDAY, "FRI",
            DayOfWeek.SATURDAY, "SAT",
            DayOfWeek.SUNDAY, "SUN"
        );
        String expected = codes.get(dayOfWeek);
        return mask.toUpperCase(Locale.ROOT).contains(expected);
    }

    private static boolean matchesTimeWindow(LocalTime from, LocalTime to, LocalTime nowTime) {
        if (from == null || to == null) {
            return true;
        }
        if (!to.isBefore(from)) {
            return !nowTime.isBefore(from) && !nowTime.isAfter(to);
        }
        return !nowTime.isBefore(from) || !nowTime.isAfter(to);
    }

    private static String pickFirst(String current, String candidate) {
        return current != null ? current : candidate;
    }

    private static String humanMessageForDenial(String reason) {
        return switch (reason) {
            case "SUBSCRIPTION_FROZEN" -> "Suscripción congelada temporalmente";
            case "SUBSCRIPTION_NOT_STARTED" -> "Tu membresía aún no inicia su vigencia";
            case "WRONG_BRANCH" -> "Tu plan no habilita ingreso en esta sucursal";
            case "DAY_NOT_ALLOWED" -> "Tu plan no habilita ingreso hoy";
            case "OUTSIDE_HOURS" -> "Ingreso fuera del horario permitido por tu plan";
            case "DAILY_LIMIT_REACHED" -> "Límite máximo de ingresos diarios alcanzado";
            case "NO_REMAINING_SESSIONS" -> "Sesiones disponibles agotadas";
            case "SUBSCRIPTION_EXPIRED" -> "Tu membresía ha vencido";
            default -> "Sin acceso autorizado";
        };
    }
}
