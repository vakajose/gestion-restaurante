package com.restaurant.app.modules.subscriptions.internal;

import com.restaurant.app.core.lifecycle.api.LifecycleEntityType;
import com.restaurant.app.core.lifecycle.api.RecycleBinContributor;
import com.restaurant.app.core.lifecycle.api.RecycleBinItemDto;
import com.restaurant.app.core.lifecycle.api.RecycleBinModule;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Component
class SubscriptionsRecycleBinContributor implements RecycleBinContributor {

    private static final Set<LifecycleEntityType> SUPPORTED_TYPES = EnumSet.of(LifecycleEntityType.MEMBERSHIP_PLAN);

    private final SubscriptionPlanServiceImpl planService;

    SubscriptionsRecycleBinContributor(SubscriptionPlanServiceImpl planService) {
        this.planService = planService;
    }

    @Override
    public RecycleBinModule module() {
        return RecycleBinModule.SUBSCRIPTIONS;
    }

    @Override
    public Set<LifecycleEntityType> supportedTypes() {
        return SUPPORTED_TYPES;
    }

    @Override
    @Transactional(readOnly = true)
    public List<RecycleBinItemDto> listArchived(UUID tenantId, LifecycleEntityType typeFilter, String query) {
        if (typeFilter != null && !SUPPORTED_TYPES.contains(typeFilter)) {
            return List.of();
        }
        String q = query != null ? query.trim().toLowerCase(Locale.ROOT) : "";
        return planService.listArchived(tenantId).stream()
            .filter(plan -> q.isEmpty() || (plan.getName() != null && plan.getName().toLowerCase(Locale.ROOT).contains(q)))
            .map(plan -> new RecycleBinItemDto(
                RecycleBinModule.SUBSCRIPTIONS,
                RecycleBinModule.SUBSCRIPTIONS.displayName(),
                LifecycleEntityType.MEMBERSHIP_PLAN,
                "Plan de Membresía",
                plan.getId(),
                null,
                plan.getName(),
                plan.getPlanMode().name(),
                plan.getDeletedAt(),
                plan.getDeletedBy(),
                null,
                true,
                null
            ))
            .toList();
    }

    @Override
    @Transactional
    public void restore(UUID tenantId, UUID actorId, String actorUsername, LifecycleEntityType entityType, UUID entityId) {
        if (entityType != LifecycleEntityType.MEMBERSHIP_PLAN) {
            throw new IllegalArgumentException("Tipo no soportado en Papelera de Suscripciones: " + entityType);
        }
        planService.restorePlan(tenantId, entityId);
    }
}
