package com.restaurant.app.modules.pos.internal;

import com.restaurant.app.core.lifecycle.api.LifecycleAction;
import com.restaurant.app.core.lifecycle.api.LifecycleDependencyContributor;
import com.restaurant.app.core.lifecycle.api.LifecycleEntityType;
import com.restaurant.app.core.lifecycle.api.LifecycleExecutionRequest;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactAccumulator;
import com.restaurant.app.core.lifecycle.api.LifecycleResolutionOptionDto;
import com.restaurant.app.core.lifecycle.api.LifecycleResolutionStrategy;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
class PosLifecycleContributor implements LifecycleDependencyContributor {

    private final PromotionRepository promotionRepository;
    private final PricingRuleRepository pricingRuleRepository;

    PosLifecycleContributor(
        PromotionRepository promotionRepository,
        PricingRuleRepository pricingRuleRepository
    ) {
        this.promotionRepository = promotionRepository;
        this.pricingRuleRepository = pricingRuleRepository;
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
        if (entityType != LifecycleEntityType.DISH
            && entityType != LifecycleEntityType.COMBO
            && entityType != LifecycleEntityType.CATEGORY) {
            return;
        }

        List<Promotion> activePromos = promotionRepository.findActiveWithBranchesByTenantId(tenantId);
        for (Promotion promo : activePromos) {
            boolean matchesDish = entityType == LifecycleEntityType.DISH && entityId.equals(promo.getTargetDishId());
            boolean matchesCategory = entityType == LifecycleEntityType.CATEGORY && entityId.equals(promo.getTargetCategoryId());
            if (matchesDish || matchesCategory) {
                accumulator.addCompatibleDependent(
                    "PROMOTION",
                    promo.getId(),
                    promo.getName(),
                    "Promoción activa apunta a este elemento (alcance " + promo.getScope() + ").",
                    "Se desvinculará o pausará si eliges limpiar dependientes."
                );
            }
        }

        String idToken = entityId.toString();
        List<PricingRule> activeRules = pricingRuleRepository.findByTenantIdAndDeletedAtIsNullOrderByCreatedAtDesc(tenantId);
        for (PricingRule rule : activeRules) {
            if (rule.isActive() && rule.getConditionsJson() != null && rule.getConditionsJson().contains(idToken)) {
                accumulator.addCompatibleDependent(
                    "PRICING_RULE",
                    rule.getId(),
                    rule.getName(),
                    "Regla de precios activa referencia este ID en sus condiciones.",
                    "La regla dejará de aplicarse a este elemento o puede pausarse."
                );
            }
        }

        if (accumulator.hasCompatibleDependents()) {
            accumulator.addResolution(new LifecycleResolutionOptionDto(
                LifecycleResolutionStrategy.PAUSE_ALL_DEPENDENTS,
                "Pausar también promociones/reglas afectadas",
                "Desactiva los componentes dependientes además de aplicar la acción."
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
        if (entityType != LifecycleEntityType.DISH
            && entityType != LifecycleEntityType.COMBO
            && entityType != LifecycleEntityType.CATEGORY) {
            return;
        }

        boolean pauseAll = request.resolution() == LifecycleResolutionStrategy.PAUSE_ALL_DEPENDENTS;
        boolean detach = request.resolution() == LifecycleResolutionStrategy.DETACH_AND_CONTINUE
            || action == LifecycleAction.DELETE;
        if (!pauseAll && !detach) {
            return;
        }

        List<Promotion> activePromos = promotionRepository.findActiveWithBranchesByTenantId(tenantId);
        for (Promotion promo : activePromos) {
            boolean matchesDish = entityType == LifecycleEntityType.DISH && entityId.equals(promo.getTargetDishId());
            boolean matchesCategory = entityType == LifecycleEntityType.CATEGORY && entityId.equals(promo.getTargetCategoryId());
            if (matchesDish || matchesCategory) {
                if (pauseAll) {
                    promo.setActive(false);
                }
                if (matchesDish && (detach || action == LifecycleAction.DELETE)) {
                    promo.setTargetDishId(null);
                    if ("DISH".equalsIgnoreCase(promo.getScope())) {
                        promo.setActive(false);
                    }
                }
                if (matchesCategory && (detach || action == LifecycleAction.DELETE)) {
                    promo.setTargetCategoryId(null);
                    if ("CATEGORY".equalsIgnoreCase(promo.getScope())) {
                        promo.setActive(false);
                    }
                }
                promotionRepository.save(promo);
            }
        }

        if (pauseAll) {
            String idToken = entityId.toString();
            for (PricingRule rule : pricingRuleRepository.findByTenantIdAndDeletedAtIsNullOrderByCreatedAtDesc(tenantId)) {
                if (rule.isActive() && rule.getConditionsJson() != null && rule.getConditionsJson().contains(idToken)) {
                    rule.setActive(false);
                    pricingRuleRepository.save(rule);
                }
            }
        }
    }
}
