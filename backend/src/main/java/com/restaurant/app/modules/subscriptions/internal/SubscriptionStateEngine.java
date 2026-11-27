package com.restaurant.app.modules.subscriptions.internal;

import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.UnauthorizedOperationException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.modules.subscriptions.api.PlanMode;
import com.restaurant.app.modules.subscriptions.api.SubscriptionStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

/**
 * Motor puro de invariantes y transiciones de estado para CustomerSubscription (State pattern).
 */
final class SubscriptionStateEngine {

    private SubscriptionStateEngine() {
    }

    static LocalDate resolveStartDate(
        LocalDate branchToday,
        String startStrategy,
        List<CustomerSubscription> existingCustomerSubscriptions
    ) {
        if (!"QUEUE_AFTER_CURRENT".equalsIgnoreCase(startStrategy) || existingCustomerSubscriptions == null) {
            return branchToday;
        }
        return existingCustomerSubscriptions.stream()
            .filter(s -> s.getStatus() == SubscriptionStatus.ACTIVE || s.getStatus() == SubscriptionStatus.SCHEDULED || s.getStatus() == SubscriptionStatus.FROZEN)
            .map(CustomerSubscription::getEndDate)
            .filter(end -> !end.isBefore(branchToday))
            .max(LocalDate::compareTo)
            .map(latestEnd -> latestEnd.plusDays(1))
            .orElse(branchToday);
    }

    static LocalDate computeEndDate(PlanMode mode, Integer durationDays, LocalDate startDate, int quantityMultiplier) {
        int safeQty = Math.max(1, quantityMultiplier);
        if (mode == PlanMode.DURATION) {
            int days = durationDays != null && durationDays > 0 ? durationDays : 30;
            long totalDays = (long) days * safeQty;
            return startDate.plusDays(Math.max(0, totalDays - 1));
        }
        int validityDays = durationDays != null && durationDays > 0 ? durationDays : 365;
        return startDate.plusDays(Math.max(0, (long) validityDays - 1));
    }

    static SubscriptionStatus resolveStatusForDate(LocalDate startDate, LocalDate branchToday) {
        return startDate.isAfter(branchToday) ? SubscriptionStatus.SCHEDULED : SubscriptionStatus.ACTIVE;
    }

    static void rescheduleStartDate(CustomerSubscription subscription, LocalDate newStartDate, LocalDate branchToday) {
        if (subscription.getStatus() == SubscriptionStatus.CANCELLED || subscription.getStatus() == SubscriptionStatus.EXPIRED) {
            throw new BusinessRuleException("No se puede reprogramar la fecha de inicio de una suscripción cancelada o expirada");
        }
        if (subscription.getStatus() == SubscriptionStatus.FROZEN) {
            throw new BusinessRuleException("Descongele la suscripción antes de modificar su fecha de inicio");
        }
        if (subscription.getUsedCount() > 0) {
            throw new BusinessRuleException("No se puede modificar la fecha de inicio porque el plan ya registra asistencias consumidas");
        }
        long spanDays = Math.max(0, ChronoUnit.DAYS.between(subscription.getStartDate(), subscription.getEndDate()));
        subscription.setStartDate(newStartDate);
        subscription.setEndDate(newStartDate.plusDays(spanDays));
        subscription.setStatus(resolveStatusForDate(newStartDate, branchToday));
    }

    static SubscriptionFreeze freeze(
        CustomerSubscription subscription,
        SubscriptionPlan plan,
        List<SubscriptionFreeze> priorFreezes,
        LocalDate freezeStartDate,
        LocalDate freezeEndDate,
        String reason,
        UUID actorUserId
    ) {
        if (!plan.isAllowFreeze()) {
            throw new BusinessRuleException("El plan '" + plan.getName() + "' no permite congelamiento");
        }
        if (subscription.getStatus() != SubscriptionStatus.ACTIVE) {
            throw new BusinessRuleException("Solo se pueden congelar suscripciones en estado ACTIVE");
        }
        if (freezeEndDate.isBefore(freezeStartDate)) {
            throw new ValidationException("La fecha de fin del congelamiento no puede ser anterior al inicio");
        }
        int daysRequested = (int) (ChronoUnit.DAYS.between(freezeStartDate, freezeEndDate) + 1);
        int usedFreezeDays = priorFreezes == null
            ? 0
            : priorFreezes.stream().mapToInt(SubscriptionFreeze::getDaysExtended).sum();
        int remainingAllowed = Math.max(0, plan.getMaxFreezeDays() - usedFreezeDays);
        if (daysRequested > remainingAllowed) {
            throw new BusinessRuleException(
                "El congelamiento de " + daysRequested + " días excede el saldo permitido del plan (" + remainingAllowed + " días disponibles)"
            );
        }

        subscription.setEndDate(subscription.getEndDate().plusDays(daysRequested));
        subscription.setStatus(SubscriptionStatus.FROZEN);
        return new SubscriptionFreeze(
            subscription.getTenantId(),
            subscription.getId(),
            freezeStartDate,
            freezeEndDate,
            daysRequested,
            reason != null ? reason.trim() : null,
            actorUserId
        );
    }

    static void unfreeze(CustomerSubscription subscription, LocalDate branchToday) {
        if (subscription.getStatus() != SubscriptionStatus.FROZEN) {
            throw new BusinessRuleException("La suscripción no se encuentra congelada");
        }
        subscription.setStatus(
            branchToday.isAfter(subscription.getEndDate())
                ? SubscriptionStatus.EXPIRED
                : resolveStatusForDate(subscription.getStartDate(), branchToday)
        );
    }

    static void cancel(
        CustomerSubscription subscription,
        String cancelUsedPolicy,
        boolean hasCancelUsedPermission,
        String reason,
        UUID actorUserId,
        UUID authorizedBy
    ) {
        if (subscription.getStatus() == SubscriptionStatus.CANCELLED) {
            throw new BusinessRuleException("La suscripción ya fue anulada previamente");
        }
        if (subscription.getUsedCount() > 0) {
            if ("BLOCK_USED_CANCELLATION".equalsIgnoreCase(cancelUsedPolicy)) {
                throw new BusinessRuleException("La política del negocio prohíbe anular suscripciones que ya tienen ingresos registrados");
            }
            if (!hasCancelUsedPermission) {
                throw new UnauthorizedOperationException("Se requiere permiso subscriptions:cancel_used para anular una suscripción con consumo");
            }
        }
        if (reason == null || reason.isBlank()) {
            throw new ValidationException("Debe especificar un motivo de anulación");
        }
        subscription.setStatus(SubscriptionStatus.CANCELLED);
        subscription.setCancelledReason(reason.trim());
        subscription.setCancelledBy(actorUserId);
        subscription.setCancelledAuthorizedBy(authorizedBy != null ? authorizedBy : actorUserId);
        subscription.setCancelledAt(Instant.now());
    }
}
