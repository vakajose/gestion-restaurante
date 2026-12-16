package com.restaurant.app.modules.pos.internal;

import com.restaurant.app.core.lifecycle.api.LifecycleEntityType;
import com.restaurant.app.core.lifecycle.api.RecycleBinContributor;
import com.restaurant.app.core.lifecycle.api.RecycleBinItemDto;
import com.restaurant.app.core.lifecycle.api.RecycleBinModule;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Component
class CommercialRecycleBinContributor implements RecycleBinContributor {

    private static final Set<LifecycleEntityType> SUPPORTED_TYPES = EnumSet.of(
        LifecycleEntityType.PRICING_RULE,
        LifecycleEntityType.PROMOTION
    );

    private final PricingRuleService pricingRuleService;
    private final PromotionService promotionService;

    CommercialRecycleBinContributor(PricingRuleService pricingRuleService, PromotionService promotionService) {
        this.pricingRuleService = pricingRuleService;
        this.promotionService = promotionService;
    }

    @Override
    public RecycleBinModule module() {
        return RecycleBinModule.COMMERCIAL;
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
        List<RecycleBinItemDto> items = new ArrayList<>();

        if (typeFilter == null || typeFilter == LifecycleEntityType.PRICING_RULE) {
            for (PricingRule rule : pricingRuleService.listArchived(tenantId)) {
                if (!q.isEmpty() && (rule.getName() == null || !rule.getName().toLowerCase(Locale.ROOT).contains(q))) {
                    continue;
                }
                items.add(new RecycleBinItemDto(
                    RecycleBinModule.COMMERCIAL,
                    RecycleBinModule.COMMERCIAL.displayName(),
                    LifecycleEntityType.PRICING_RULE,
                    "Regla de Precios",
                    rule.getId(),
                    null,
                    rule.getName(),
                    rule.getRuleType(),
                    rule.getDeletedAt(),
                    rule.getDeletedBy(),
                    null,
                    true,
                    null
                ));
            }
        }

        if (typeFilter == null || typeFilter == LifecycleEntityType.PROMOTION) {
            for (Promotion promo : promotionService.listArchived(tenantId)) {
                if (!q.isEmpty() && (promo.getName() == null || !promo.getName().toLowerCase(Locale.ROOT).contains(q))) {
                    continue;
                }
                items.add(new RecycleBinItemDto(
                    RecycleBinModule.COMMERCIAL,
                    RecycleBinModule.COMMERCIAL.displayName(),
                    LifecycleEntityType.PROMOTION,
                    "Promoción Comercial",
                    promo.getId(),
                    null,
                    promo.getName(),
                    promo.getApplicationMode(),
                    promo.getDeletedAt(),
                    promo.getDeletedBy(),
                    null,
                    true,
                    null
                ));
            }
        }
        return items;
    }

    @Override
    @Transactional
    public void restore(UUID tenantId, UUID actorId, String actorUsername, LifecycleEntityType entityType, UUID entityId) {
        if (entityType == LifecycleEntityType.PRICING_RULE) {
            pricingRuleService.restoreRule(tenantId, entityId);
        } else if (entityType == LifecycleEntityType.PROMOTION) {
            promotionService.restorePromotion(tenantId, entityId);
        } else {
            throw new IllegalArgumentException("Tipo no soportado en Papelera Comercial: " + entityType);
        }
    }
}
