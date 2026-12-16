package com.restaurant.app.modules.pos.internal;

import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.lifecycle.api.LifecycleAction;
import com.restaurant.app.core.lifecycle.api.LifecycleEntityType;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactAccumulator;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactDto;
import com.restaurant.app.modules.company.api.BranchPublicApi;
import com.restaurant.app.modules.pos.api.CreatePromotionRequest;
import com.restaurant.app.modules.pos.api.PromotionDto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional
public class PromotionService {

    private final PromotionRepository promotionRepository;
    private final BranchPublicApi branchPublicApi;
    private final PromotionEngine promotionEngine;

    public PromotionService(PromotionRepository promotionRepository,
                            BranchPublicApi branchPublicApi,
                            PromotionEngine promotionEngine) {
        this.promotionRepository = promotionRepository;
        this.branchPublicApi = branchPublicApi;
        this.promotionEngine = promotionEngine;
    }

    @Transactional(readOnly = true)
    public List<PromotionDto> getPromotions(UUID tenantId, boolean activeOnly) {
        List<Promotion> list = activeOnly
                ? promotionRepository.findActiveWithBranchesByTenantId(tenantId)
                : promotionRepository.findAllWithBranchesByTenantId(tenantId);
        return list.stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public List<PromotionDto> getActivePromotionsForBranch(UUID tenantId, UUID branchId, Instant now) {
        String timezone = PromotionEngine.DEFAULT_TIMEZONE;
        if (branchId != null) {
            timezone = branchPublicApi.getBranchTimezone(branchId);
        }

        Instant evalTime = now != null ? now : Instant.now();
        final String effectiveTimezone = timezone;

        List<Promotion> promotions = promotionRepository.findActiveWithBranchesByTenantId(tenantId);
        return promotions.stream()
                .filter(p -> promotionEngine.isPromotionActiveNow(p, evalTime, effectiveTimezone, branchId))
                .map(this::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public PromotionDto findPromotionById(UUID tenantId, UUID id) {
        return promotionRepository.findByIdAndTenantIdAndDeletedAtIsNull(id, tenantId)
                .map(this::toDto)
                .orElseThrow(() -> new EntityNotFoundException("Promoción", id));
    }

    @Transactional(readOnly = true)
    public LifecycleImpactDto evaluateImpact(UUID tenantId, UUID id, LifecycleAction action) {
        Promotion promo = promotionRepository.findByIdAndTenantIdAndDeletedAtIsNull(id, tenantId)
                .orElseThrow(() -> new EntityNotFoundException("Promoción", id));
        LifecycleImpactAccumulator acc = new LifecycleImpactAccumulator(
                LifecycleEntityType.PROMOTION,
                promo.getId(),
                promo.getName(),
                action
        );
        if (promo.isActive()) {
            boolean currentlyActive = promotionEngine.isPromotionActiveNow(
                    promo,
                    Instant.now(),
                    PromotionEngine.DEFAULT_TIMEZONE,
                    null
            );
            if (currentlyActive) {
                acc.addWarning(
                        "La promoción está vigente en este momento; "
                                + (action == LifecycleAction.DELETE ? "al archivarla" : "al pausarla")
                                + " dejará de aplicarse en el POS (las ventas anteriores conservan sus descuentos registrados)."
                );
            }
        }
        return acc.build();
    }

    public PromotionDto updateStatus(UUID tenantId, UUID id, boolean active) {
        Promotion promo = promotionRepository.findByIdAndTenantIdAndDeletedAtIsNull(id, tenantId)
                .orElseThrow(() -> new EntityNotFoundException("Promoción", id));
        promo.setActive(active);
        return toDto(promotionRepository.save(promo));
    }

    public void deletePromotion(UUID tenantId, UUID id, UUID actorUserId) {
        Promotion promo = promotionRepository.findByIdAndTenantIdAndDeletedAtIsNull(id, tenantId)
                .orElseThrow(() -> new EntityNotFoundException("Promoción", id));
        promo.markDeleted(actorUserId);
        promotionRepository.save(promo);
    }

    @Transactional(readOnly = true)
    List<Promotion> listArchived(UUID tenantId) {
        return promotionRepository.findByTenantIdAndDeletedAtIsNotNullOrderByDeletedAtDesc(tenantId);
    }

    public void restorePromotion(UUID tenantId, UUID id) {
        Promotion promo = promotionRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new EntityNotFoundException("Promoción", id));
        if (!promo.isDeleted()) {
            return;
        }
        promo.restorePaused();
        promotionRepository.save(promo);
    }

    public PromotionDto createPromotion(UUID tenantId, CreatePromotionRequest req) {
        Promotion promo = new Promotion(
                tenantId,
                req.name(),
                req.description(),
                req.discountType(),
                req.discountValue(),
                req.scope(),
                req.targetCategoryId(),
                req.targetDishId(),
                req.applicationMode(),
                req.daysOfWeek(),
                req.startTime(),
                req.endTime(),
                req.startDate(),
                req.endDate(),
                req.minOrderAmount(),
                true
        );

        if (req.branchIds() != null) {
            for (UUID branchId : req.branchIds()) {
                promo.addBranch(branchId);
            }
        }

        Promotion saved = promotionRepository.save(promo);
        return toDto(saved);
    }

    private PromotionDto toDto(Promotion p) {
        Set<UUID> branchIds = p.getBranches() != null
                ? p.getBranches().stream().map(PromotionBranch::getBranchId).collect(Collectors.toSet())
                : Set.of();

        return new PromotionDto(
                p.getId(),
                p.getTenantId(),
                p.getName(),
                p.getDescription(),
                p.getDiscountType(),
                p.getDiscountValue(),
                p.getScope(),
                p.getTargetCategoryId(),
                p.getTargetDishId(),
                p.getApplicationMode(),
                p.getDaysOfWeek(),
                p.getStartTime(),
                p.getEndTime(),
                p.getStartDate(),
                p.getEndDate(),
                p.getMinOrderAmount(),
                p.isActive(),
                branchIds
        );
    }
}
