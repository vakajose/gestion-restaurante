package com.restaurant.app.modules.subscriptions.internal;

import com.restaurant.app.core.lifecycle.api.LifecycleAction;
import com.restaurant.app.core.lifecycle.api.LifecycleDependencyContributor;
import com.restaurant.app.core.lifecycle.api.LifecycleEntityType;
import com.restaurant.app.core.lifecycle.api.LifecycleExecutionRequest;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactAccumulator;
import com.restaurant.app.core.lifecycle.api.LifecycleResolutionOptionDto;
import com.restaurant.app.core.lifecycle.api.LifecycleResolutionStrategy;
import com.restaurant.app.modules.subscriptions.api.TriggerSource;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
class SubscriptionsLifecycleContributor implements LifecycleDependencyContributor {

    private final SubscriptionPlanTriggerRepository triggerRepository;
    private final SubscriptionPlanRepository planRepository;

    SubscriptionsLifecycleContributor(
        SubscriptionPlanTriggerRepository triggerRepository,
        SubscriptionPlanRepository planRepository
    ) {
        this.triggerRepository = triggerRepository;
        this.planRepository = planRepository;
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
        if (entityType != LifecycleEntityType.DISH && entityType != LifecycleEntityType.COMBO) {
            return;
        }

        List<SubscriptionPlanTrigger> triggers = triggerRepository
            .findByTenantIdAndTriggerSourceAndCatalogItemIdAndIsActiveTrue(tenantId, TriggerSource.CATALOG_ITEM, entityId);
        if (triggers.isEmpty()) {
            return;
        }

        Map<UUID, SubscriptionPlan> plansById = planRepository.findByTenantIdOrderBySelectionPriorityAscNameAsc(tenantId)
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
        if (tenantId == null || entityId == null || request == null || request.resolution() == null) {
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
}
