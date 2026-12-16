package com.restaurant.app.modules.subscriptions.internal;

import com.restaurant.app.core.lifecycle.api.LifecycleAction;
import com.restaurant.app.core.lifecycle.api.LifecycleDependencyContributor;
import com.restaurant.app.core.lifecycle.api.LifecycleEntityType;
import com.restaurant.app.core.lifecycle.api.LifecycleExecutionRequest;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactAccumulator;
import com.restaurant.app.core.lifecycle.api.LifecycleResolutionOptionDto;
import com.restaurant.app.core.lifecycle.api.LifecycleResolutionStrategy;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.subscriptions.api.BranchScope;
import com.restaurant.app.modules.subscriptions.api.SubscriptionStatus;
import com.restaurant.app.modules.subscriptions.api.TriggerSource;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
class SubscriptionsLifecycleContributor implements LifecycleDependencyContributor {

    private static final List<SubscriptionStatus> ACTIVE_SUB_STATUSES = List.of(
        SubscriptionStatus.ACTIVE,
        SubscriptionStatus.FROZEN,
        SubscriptionStatus.SCHEDULED
    );

    private final SubscriptionPlanTriggerRepository triggerRepository;
    private final SubscriptionPlanRepository planRepository;
    private final CustomerSubscriptionRepository subscriptionRepository;
    private final AccessCredentialRepository credentialRepository;

    SubscriptionsLifecycleContributor(
        SubscriptionPlanTriggerRepository triggerRepository,
        SubscriptionPlanRepository planRepository
    ) {
        this(triggerRepository, planRepository, null, null);
    }

    @Autowired
    SubscriptionsLifecycleContributor(
        SubscriptionPlanTriggerRepository triggerRepository,
        SubscriptionPlanRepository planRepository,
        ObjectProvider<CustomerSubscriptionRepository> subscriptionRepositoryProvider,
        ObjectProvider<AccessCredentialRepository> credentialRepositoryProvider
    ) {
        this.triggerRepository = triggerRepository;
        this.planRepository = planRepository;
        this.subscriptionRepository = subscriptionRepositoryProvider != null ? subscriptionRepositoryProvider.getIfAvailable() : null;
        this.credentialRepository = credentialRepositoryProvider != null ? credentialRepositoryProvider.getIfAvailable() : null;
    }

    @Override
    public void contributeImpact(
        UUID tenantId,
        LifecycleEntityType entityType,
        UUID entityId,
        LifecycleAction action,
        LifecycleImpactAccumulator accumulator
    ) {
        if (tenantId == null || entityId == null) {
            return;
        }
        if (entityType == LifecycleEntityType.CUSTOMER) {
            contributeCustomerImpact(tenantId, entityId, action, accumulator);
            return;
        }
        if (entityType == LifecycleEntityType.BRANCH && action == LifecycleAction.DISABLE) {
            if (subscriptionRepository != null) {
                long singleBranchCount = subscriptionRepository.countActiveByBranchAndPlanScope(
                    tenantId,
                    entityId,
                    ACTIVE_SUB_STATUSES,
                    BranchScope.SINGLE_BRANCH
                );
                if (singleBranchCount > 0) {
                    accumulator.addBlocker(
                        "ACTIVE_SINGLE_BRANCH_SUBSCRIPTIONS",
                        "Existen " + singleBranchCount + " suscripciones vigentes exclusivas (SINGLE_BRANCH) en esta sucursal."
                    );
                }
            }
            return;
        }
        if (entityType != LifecycleEntityType.DISH && entityType != LifecycleEntityType.COMBO) {
            return;
        }

        List<SubscriptionPlanTrigger> triggers = triggerRepository
            .findByTenantIdAndTriggerSourceAndCatalogItemIdAndIsActiveTrue(tenantId, TriggerSource.CATALOG_ITEM, entityId);
        if (triggers.isEmpty()) {
            return;
        }

        Map<UUID, SubscriptionPlan> plansById = planRepository.findByTenantIdAndDeletedAtIsNullOrderBySelectionPriorityAscNameAsc(tenantId)
            .stream()
            .collect(Collectors.toMap(SubscriptionPlan::getId, p -> p, (a, b) -> a));

        for (SubscriptionPlanTrigger trigger : triggers) {
            SubscriptionPlan plan = plansById.get(trigger.getPlanId());
            if (plan != null && plan.isActive()) {
                accumulator.addStrictDependent(
                    "MEMBERSHIP_PLAN",
                    plan.getId(),
                    plan.getName(),
                    "El plan de membresía usa este ítem como disparador automático al venderse en POS.",
                    "Pausar los dependientes estrictos o desvincular el disparador del plan."
                );
            }
        }

        if (accumulator.hasStrictDependents()) {
            accumulator.addResolution(new LifecycleResolutionOptionDto(
                LifecycleResolutionStrategy.DETACH_AND_CONTINUE,
                "Desvincular de planes/dependientes compatibles y continuar",
                "Elimina el disparador del ítem en los planes afectados sin pausar el plan."
            ));
        }
    }

    @Override
    public void applyResolution(
        UUID tenantId,
        LifecycleEntityType entityType,
        UUID entityId,
        LifecycleAction action,
        LifecycleExecutionRequest request
    ) {
        if (tenantId == null || entityId == null) {
            return;
        }
        if (entityType == LifecycleEntityType.CUSTOMER) {
            if (action == LifecycleAction.DELETE) {
                cancelSubscriptionsAndRevokeCredentialsForArchivedCustomer(tenantId, entityId);
            }
            return;
        }
        if (request == null || request.resolution() == null) {
            return;
        }
        if (entityType != LifecycleEntityType.DISH && entityType != LifecycleEntityType.COMBO) {
            return;
        }

        List<SubscriptionPlanTrigger> triggers = triggerRepository
            .findByTenantIdAndTriggerSourceAndCatalogItemIdAndIsActiveTrue(tenantId, TriggerSource.CATALOG_ITEM, entityId);
        if (triggers.isEmpty()) {
            return;
        }

        if (request.resolution() == LifecycleResolutionStrategy.PAUSE_STRICT_DEPENDENTS
            || request.resolution() == LifecycleResolutionStrategy.PAUSE_ALL_DEPENDENTS) {
            for (SubscriptionPlanTrigger trigger : triggers) {
                planRepository.findByIdAndTenantId(trigger.getPlanId(), tenantId).ifPresent(plan -> {
                    plan.setActive(false);
                    planRepository.save(plan);
                });
            }
        } else if (request.resolution() == LifecycleResolutionStrategy.DETACH_AND_CONTINUE
            || action == LifecycleAction.DELETE) {
            triggerRepository.deleteAll(triggers);
        }
    }

    private void contributeCustomerImpact(
        UUID tenantId,
        UUID customerId,
        LifecycleAction action,
        LifecycleImpactAccumulator accumulator
    ) {
        List<CustomerSubscription> activeSubs = subscriptionRepository != null
            ? subscriptionRepository.findByTenantIdAndCustomerIdAndStatusInOrderByEndDateAsc(tenantId, customerId, ACTIVE_SUB_STATUSES)
            : List.of();
        long activeCredentials = credentialRepository != null
            ? credentialRepository.countByTenantIdAndCustomerIdAndIsActiveTrue(tenantId, customerId)
            : 0L;

        if (action == LifecycleAction.DISABLE) {
            if (!activeSubs.isEmpty()) {
                accumulator.addWarning(
                    "El socio tiene " + activeSubs.size()
                        + " suscripción(es) vigente(s); al inactivarlo se denegará el acceso (CUSTOMER_INACTIVE) sin congelar planes ni revocar tarjetas."
                );
            }
            return;
        }

        if (!activeSubs.isEmpty()) {
            Map<UUID, String> planNames = planRepository.findAllById(
                activeSubs.stream().map(CustomerSubscription::getPlanId).collect(Collectors.toSet())
            ).stream().collect(Collectors.toMap(SubscriptionPlan::getId, SubscriptionPlan::getName, (a, b) -> a));

            for (CustomerSubscription sub : activeSubs) {
                String planName = planNames.getOrDefault(sub.getPlanId(), "Membresía");
                accumulator.addCompatibleDependent(
                    "MEMBERSHIP_PLAN",
                    sub.getId(),
                    planName + " (" + sub.getStatus() + " · vence " + sub.getEndDate() + ")",
                    "Suscripción vigente del socio; se cancelará automáticamente al archivarlo.",
                    "DETACH_AND_CONTINUE"
                );
            }
        }
        if (activeCredentials > 0) {
            accumulator.addWarning(
                "Se revocarán automáticamente " + activeCredentials
                    + " credencial(es) de acceso activas, liberando tarjetas RFID físicas para otros socios."
            );
        }
    }

    private void cancelSubscriptionsAndRevokeCredentialsForArchivedCustomer(UUID tenantId, UUID customerId) {
        Instant now = Instant.now();
        UUID actorId = TenantContextHolder.getUserId();

        if (subscriptionRepository != null) {
            List<CustomerSubscription> activeSubs = subscriptionRepository
                .findByTenantIdAndCustomerIdAndStatusInOrderByEndDateAsc(tenantId, customerId, ACTIVE_SUB_STATUSES);
            for (CustomerSubscription sub : activeSubs) {
                sub.setStatus(SubscriptionStatus.CANCELLED);
                sub.setCancelledReason("Socio archivado");
                sub.setCancelledBy(actorId);
                sub.setCancelledAt(now);
            }
            if (!activeSubs.isEmpty()) {
                subscriptionRepository.saveAll(activeSubs);
            }
        }

        if (credentialRepository != null) {
            List<AccessCredential> activeCredentials = credentialRepository
                .findByTenantIdAndCustomerIdAndIsActiveTrue(tenantId, customerId);
            for (AccessCredential cred : activeCredentials) {
                cred.revoke(now);
            }
            if (!activeCredentials.isEmpty()) {
                credentialRepository.saveAll(activeCredentials);
            }
        }
    }
}
