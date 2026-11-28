package com.restaurant.app.modules.subscriptions.internal;

import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.company.api.BranchPublicApi;
import com.restaurant.app.modules.subscriptions.api.BranchScope;
import com.restaurant.app.modules.subscriptions.api.CreateSubscriptionPlanRequest;
import com.restaurant.app.modules.subscriptions.api.PlanMode;
import com.restaurant.app.modules.subscriptions.api.PlanTriggerDto;
import com.restaurant.app.modules.subscriptions.api.ReplacePlanTriggersRequest;
import com.restaurant.app.modules.subscriptions.api.SubscriptionPlanDto;
import com.restaurant.app.modules.subscriptions.api.TriggerSource;
import com.restaurant.app.modules.subscriptions.api.UpdateSubscriptionPlanRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
class SubscriptionPlanServiceImpl {

    private final SubscriptionPlanRepository planRepository;
    private final SubscriptionPlanBranchRepository planBranchRepository;
    private final SubscriptionPlanTriggerRepository planTriggerRepository;
    private final BranchPublicApi branchPublicApi;

    SubscriptionPlanServiceImpl(
        SubscriptionPlanRepository planRepository,
        SubscriptionPlanBranchRepository planBranchRepository,
        SubscriptionPlanTriggerRepository planTriggerRepository,
        BranchPublicApi branchPublicApi
    ) {
        this.planRepository = planRepository;
        this.planBranchRepository = planBranchRepository;
        this.planTriggerRepository = planTriggerRepository;
        this.branchPublicApi = branchPublicApi;
    }

    @Transactional(readOnly = true)
    public List<SubscriptionPlanDto> listPlans(Boolean activeOnly) {
        UUID tenantId = TenantContextHolder.getTenantId();
        List<SubscriptionPlan> plans = Boolean.TRUE.equals(activeOnly)
            ? planRepository.findByTenantIdAndIsActiveOrderBySelectionPriorityAscNameAsc(tenantId, true)
            : planRepository.findByTenantIdOrderBySelectionPriorityAscNameAsc(tenantId);

        if (plans.isEmpty()) {
            return List.of();
        }
        List<UUID> planIds = plans.stream().map(SubscriptionPlan::getId).toList();
        Map<UUID, List<UUID>> branchesByPlan = planBranchRepository.findByTenantIdAndPlanIdIn(tenantId, planIds).stream()
            .collect(Collectors.groupingBy(
                SubscriptionPlanBranch::getPlanId,
                Collectors.mapping(SubscriptionPlanBranch::getBranchId, Collectors.toList())
            ));
        Map<UUID, List<PlanTriggerDto>> triggersByPlan = planTriggerRepository.findByTenantIdAndPlanIdIn(tenantId, planIds).stream()
            .collect(Collectors.groupingBy(
                SubscriptionPlanTrigger::getPlanId,
                Collectors.mapping(this::toTriggerDto, Collectors.toList())
            ));

        return plans.stream()
            .map(p -> toDto(p, branchesByPlan.getOrDefault(p.getId(), List.of()), triggersByPlan.getOrDefault(p.getId(), List.of())))
            .toList();
    }

    @Transactional
    public SubscriptionPlanDto createPlan(CreateSubscriptionPlanRequest req) {
        UUID tenantId = TenantContextHolder.getTenantId();
        validatePlanSpec(req.planMode(), req.durationDays(), req.totalSessions(), req.branchScope(), req.defaultBranchId(), req.allowedBranchIds(), tenantId);

        SubscriptionPlan plan = new SubscriptionPlan(tenantId, req.name().trim(), req.planMode());
        applyPlanAttributes(
            plan,
            req.description(),
            req.planMode(),
            req.durationDays(),
            req.totalSessions(),
            req.branchScope(),
            req.defaultBranchId(),
            req.allowedDaysMask(),
            req.allowedTimeFrom(),
            req.allowedTimeTo(),
            req.maxCheckinsPerDay(),
            req.allowFreeze(),
            req.maxFreezeDays(),
            req.selectionPriority()
        );
        SubscriptionPlan saved = planRepository.save(plan);
        List<UUID> savedBranches = syncPlanBranches(tenantId, saved.getId(), saved.getBranchScope(), req.allowedBranchIds());
        return toDto(saved, savedBranches, List.of());
    }

    @Transactional
    public SubscriptionPlanDto updatePlan(UUID planId, UpdateSubscriptionPlanRequest req) {
        UUID tenantId = TenantContextHolder.getTenantId();
        SubscriptionPlan plan = planRepository.findByIdAndTenantId(planId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Plan de suscripción no encontrado"));

        validatePlanSpec(req.planMode(), req.durationDays(), req.totalSessions(), req.branchScope(), req.defaultBranchId(), req.allowedBranchIds(), tenantId);

        plan.setName(req.name().trim());
        applyPlanAttributes(
            plan,
            req.description(),
            req.planMode(),
            req.durationDays(),
            req.totalSessions(),
            req.branchScope(),
            req.defaultBranchId(),
            req.allowedDaysMask(),
            req.allowedTimeFrom(),
            req.allowedTimeTo(),
            req.maxCheckinsPerDay(),
            req.allowFreeze(),
            req.maxFreezeDays(),
            req.selectionPriority()
        );
        SubscriptionPlan saved = planRepository.save(plan);
        List<UUID> savedBranches = syncPlanBranches(tenantId, saved.getId(), saved.getBranchScope(), req.allowedBranchIds());
        List<PlanTriggerDto> triggers = planTriggerRepository.findByPlanIdAndTenantId(planId, tenantId).stream()
            .map(this::toTriggerDto)
            .toList();
        return toDto(saved, savedBranches, triggers);
    }

    @Transactional
    public SubscriptionPlanDto updateStatus(UUID planId, boolean active) {
        UUID tenantId = TenantContextHolder.getTenantId();
        SubscriptionPlan plan = planRepository.findByIdAndTenantId(planId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Plan de suscripción no encontrado"));
        plan.setActive(active);
        SubscriptionPlan saved = planRepository.save(plan);
        List<UUID> branchIds = planBranchRepository.findByPlanIdAndTenantId(planId, tenantId).stream()
            .map(SubscriptionPlanBranch::getBranchId)
            .toList();
        List<PlanTriggerDto> triggers = planTriggerRepository.findByPlanIdAndTenantId(planId, tenantId).stream()
            .map(this::toTriggerDto)
            .toList();
        return toDto(saved, branchIds, triggers);
    }

    @Transactional
    public void seedStarterPlansForGymOnboarding(UUID tenantId, UUID branchId) {
        if (tenantId == null || !planRepository.findByTenantIdOrderBySelectionPriorityAscNameAsc(tenantId).isEmpty()) {
            return;
        }
        SubscriptionPlan monthly = new SubscriptionPlan(tenantId, "Plan Mensual Full", PlanMode.DURATION);
        monthly.setDescription("Acceso mensual ilimitado con congelamiento permitido.");
        monthly.setDurationDays(30);
        monthly.setBranchScope(BranchScope.ALL_BRANCHES);
        monthly.setDefaultBranchId(branchId);
        monthly.setAllowFreeze(true);
        monthly.setMaxFreezeDays(15);
        monthly.setSelectionPriority(100);
        planRepository.save(monthly);

        SubscriptionPlan tenPack = new SubscriptionPlan(tenantId, "Paquete 10 Sesiones", PlanMode.SESSION_PACK);
        tenPack.setDescription("Tiquetera flexible válida por 60 días.");
        tenPack.setDurationDays(60);
        tenPack.setTotalSessions(10);
        tenPack.setBranchScope(BranchScope.SINGLE_BRANCH);
        tenPack.setDefaultBranchId(branchId);
        tenPack.setAllowFreeze(false);
        tenPack.setMaxFreezeDays(0);
        tenPack.setSelectionPriority(50);
        SubscriptionPlan savedPack = planRepository.save(tenPack);
        if (branchId != null) {
            planBranchRepository.save(new SubscriptionPlanBranch(tenantId, savedPack.getId(), branchId));
        }
    }

    @Transactional
    public SubscriptionPlanDto replaceTriggers(UUID planId, ReplacePlanTriggersRequest req) {
        UUID tenantId = TenantContextHolder.getTenantId();
        SubscriptionPlan plan = planRepository.findByIdAndTenantId(planId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Plan de suscripción no encontrado"));

        for (ReplacePlanTriggersRequest.TriggerItem item : req.triggers()) {
            if (item.triggerSource() == TriggerSource.CATALOG_ITEM
                && (item.catalogItemId() == null || item.catalogItemKind() == null)) {
                throw new ValidationException("Los activadores CATALOG_ITEM requieren catalogItemId y catalogItemKind (DISH o COMBO)");
            }
        }

        planTriggerRepository.deleteByPlanIdAndTenantId(planId, tenantId);
        List<SubscriptionPlanTrigger> created = req.triggers().stream()
            .map(t -> new SubscriptionPlanTrigger(
                tenantId,
                planId,
                t.triggerSource(),
                t.triggerSource() == TriggerSource.CATALOG_ITEM ? t.catalogItemId() : null,
                t.triggerSource() == TriggerSource.CATALOG_ITEM ? t.catalogItemKind() : null,
                t.quantityMultiplier() != null ? t.quantityMultiplier() : 1,
                t.isActive() == null || t.isActive()
            ))
            .toList();
        List<PlanTriggerDto> triggerDtos = planTriggerRepository.saveAll(created).stream()
            .map(this::toTriggerDto)
            .toList();
        List<UUID> branchIds = planBranchRepository.findByPlanIdAndTenantId(planId, tenantId).stream()
            .map(SubscriptionPlanBranch::getBranchId)
            .toList();
        return toDto(plan, branchIds, triggerDtos);
    }

    private void validatePlanSpec(
        PlanMode mode,
        Integer durationDays,
        Integer totalSessions,
        BranchScope scope,
        UUID defaultBranchId,
        List<UUID> allowedBranchIds,
        UUID tenantId
    ) {
        if (mode == PlanMode.DURATION && (durationDays == null || durationDays < 1)) {
            throw new ValidationException("Un plan por duración (DURATION) requiere durationDays >= 1");
        }
        if (mode == PlanMode.SESSION_PACK && (totalSessions == null || totalSessions < 1)) {
            throw new ValidationException("Un paquete de sesiones (SESSION_PACK) requiere totalSessions >= 1");
        }
        if (defaultBranchId != null && branchPublicApi.findBranchById(tenantId, defaultBranchId).isEmpty()) {
            throw new EntityNotFoundException("La sucursal predeterminada no pertenece a la empresa actual");
        }
        if (scope == BranchScope.SELECTED_BRANCHES) {
            if (allowedBranchIds == null || allowedBranchIds.isEmpty()) {
                throw new ValidationException("El alcance SELECTED_BRANCHES requiere al menos una sucursal habilitada");
            }
            for (UUID bId : allowedBranchIds) {
                if (branchPublicApi.findBranchById(tenantId, bId).isEmpty()) {
                    throw new EntityNotFoundException("Una de las sucursales seleccionadas no pertenece a la empresa actual");
                }
            }
        }
    }

    private void applyPlanAttributes(
        SubscriptionPlan plan,
        String description,
        PlanMode mode,
        Integer durationDays,
        Integer totalSessions,
        BranchScope scope,
        UUID defaultBranchId,
        String allowedDaysMask,
        java.time.LocalTime timeFrom,
        java.time.LocalTime timeTo,
        Integer maxCheckinsPerDay,
        Boolean allowFreeze,
        Integer maxFreezeDays,
        Integer selectionPriority
    ) {
        plan.setDescription(description != null && !description.isBlank() ? description.trim() : null);
        plan.setPlanMode(mode);
        plan.setDurationDays(durationDays);
        plan.setTotalSessions(mode == PlanMode.SESSION_PACK ? totalSessions : null);
        plan.setBranchScope(scope != null ? scope : BranchScope.SINGLE_BRANCH);
        plan.setDefaultBranchId(defaultBranchId);
        plan.setAllowedDaysMask(
            allowedDaysMask != null && !allowedDaysMask.isBlank()
                ? allowedDaysMask.trim().toUpperCase()
                : "MON,TUE,WED,THU,FRI,SAT,SUN"
        );
        plan.setAllowedTimeFrom(timeFrom);
        plan.setAllowedTimeTo(timeTo);
        plan.setMaxCheckinsPerDay(maxCheckinsPerDay);
        boolean canFreeze = Boolean.TRUE.equals(allowFreeze);
        plan.setAllowFreeze(canFreeze);
        plan.setMaxFreezeDays(canFreeze && maxFreezeDays != null ? maxFreezeDays : 0);
        plan.setSelectionPriority(selectionPriority != null ? selectionPriority : 100);
    }

    private List<UUID> syncPlanBranches(UUID tenantId, UUID planId, BranchScope scope, List<UUID> branchIds) {
        planBranchRepository.deleteByPlanIdAndTenantId(planId, tenantId);
        if (scope != BranchScope.SELECTED_BRANCHES || branchIds == null || branchIds.isEmpty()) {
            return List.of();
        }
        List<SubscriptionPlanBranch> rows = branchIds.stream()
            .distinct()
            .map(bId -> new SubscriptionPlanBranch(planId, tenantId, bId))
            .toList();
        return planBranchRepository.saveAll(rows).stream()
            .map(SubscriptionPlanBranch::getBranchId)
            .toList();
    }

    private PlanTriggerDto toTriggerDto(SubscriptionPlanTrigger t) {
        return new PlanTriggerDto(
            t.getId(),
            t.getPlanId(),
            t.getTriggerSource(),
            t.getCatalogItemId(),
            t.getCatalogItemKind(),
            t.getQuantityMultiplier(),
            t.isActive(),
            t.getCreatedAt()
        );
    }

    private SubscriptionPlanDto toDto(
        SubscriptionPlan p,
        List<UUID> allowedBranchIds,
        List<PlanTriggerDto> triggers
    ) {
        return new SubscriptionPlanDto(
            p.getId(),
            p.getTenantId(),
            p.getName(),
            p.getDescription(),
            p.getPlanMode(),
            p.getDurationDays(),
            p.getTotalSessions(),
            p.getBranchScope(),
            p.getDefaultBranchId(),
            allowedBranchIds,
            p.getAllowedDaysMask(),
            p.getAllowedTimeFrom(),
            p.getAllowedTimeTo(),
            p.getMaxCheckinsPerDay(),
            p.isAllowFreeze(),
            p.getMaxFreezeDays(),
            p.getSelectionPriority(),
            p.isActive(),
            triggers,
            p.getCreatedAt(),
            p.getUpdatedAt()
        );
    }
}
