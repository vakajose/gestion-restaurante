package com.restaurant.app.modules.subscriptions.internal;

import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.core.lifecycle.api.LifecycleAction;
import com.restaurant.app.core.lifecycle.api.LifecycleExecutionRequest;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactAccumulator;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactDto;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.catalog.api.CatalogPublicApi;
import com.restaurant.app.modules.company.api.BranchPublicApi;
import com.restaurant.app.modules.subscriptions.api.BranchScope;
import com.restaurant.app.modules.subscriptions.internal.disciplines.application.PlanDisciplineService;
import com.restaurant.app.modules.subscriptions.api.CatalogItemKind;
import com.restaurant.app.modules.subscriptions.api.CreateSubscriptionPlanRequest;
import com.restaurant.app.modules.subscriptions.api.PlanMode;
import com.restaurant.app.modules.subscriptions.api.PlanTriggerDto;
import com.restaurant.app.modules.subscriptions.api.ReplacePlanTriggersRequest;
import com.restaurant.app.modules.subscriptions.api.SubscriptionPlanDto;
import com.restaurant.app.modules.subscriptions.api.SubscriptionStatus;
import com.restaurant.app.modules.subscriptions.api.TriggerSource;
import com.restaurant.app.modules.subscriptions.api.UpdateSubscriptionPlanRequest;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
class SubscriptionPlanServiceImpl {

    private static final List<SubscriptionStatus> ACTIVE_PLAN_STATUSES = List.of(
        SubscriptionStatus.ACTIVE,
        SubscriptionStatus.FROZEN,
        SubscriptionStatus.SCHEDULED
    );

    private final SubscriptionPlanRepository planRepository;
    private final SubscriptionPlanBranchRepository planBranchRepository;
    private final SubscriptionPlanTriggerRepository planTriggerRepository;
    private final BranchPublicApi branchPublicApi;
    private final CustomerSubscriptionRepository customerSubscriptionRepository;
    private final ObjectProvider<CatalogPublicApi> catalogPublicApiProvider;
    private final PlanDisciplineService planDisciplines;

    SubscriptionPlanServiceImpl(
        SubscriptionPlanRepository planRepository,
        SubscriptionPlanBranchRepository planBranchRepository,
        SubscriptionPlanTriggerRepository planTriggerRepository,
        BranchPublicApi branchPublicApi
    ) {
        this(planRepository, planBranchRepository, planTriggerRepository, branchPublicApi, null, null, null);
    }

    @Autowired
    SubscriptionPlanServiceImpl(
        SubscriptionPlanRepository planRepository,
        SubscriptionPlanBranchRepository planBranchRepository,
        SubscriptionPlanTriggerRepository planTriggerRepository,
        BranchPublicApi branchPublicApi,
        ObjectProvider<CustomerSubscriptionRepository> customerSubscriptionRepositoryProvider,
        ObjectProvider<CatalogPublicApi> catalogPublicApiProvider,
        PlanDisciplineService planDisciplines
    ) {
        this.planDisciplines = planDisciplines;
        this.planRepository = planRepository;
        this.planBranchRepository = planBranchRepository;
        this.planTriggerRepository = planTriggerRepository;
        this.branchPublicApi = branchPublicApi;
        this.customerSubscriptionRepository = customerSubscriptionRepositoryProvider != null
            ? customerSubscriptionRepositoryProvider.getIfAvailable()
            : null;
        this.catalogPublicApiProvider = catalogPublicApiProvider;
    }

    @Transactional(readOnly = true)
    public List<SubscriptionPlanDto> listPlans(Boolean activeOnly) {
        UUID tenantId = TenantContextHolder.getTenantId();
        List<SubscriptionPlan> plans = Boolean.TRUE.equals(activeOnly)
            ? planRepository.findByTenantIdAndIsActiveAndDeletedAtIsNullOrderBySelectionPriorityAscNameAsc(tenantId, true)
            : planRepository.findByTenantIdAndDeletedAtIsNullOrderBySelectionPriorityAscNameAsc(tenantId);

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
        SubscriptionPlan plan = planRepository.findByIdAndTenantIdAndDeletedAtIsNull(planId, tenantId)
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
        if (planDisciplines != null) {
            planDisciplines.requireStillAvailable(
                tenantId, saved.getId(), ContractLookupAdapter.onlyBranch(saved.getBranchScope(), saved.getDefaultBranchId()));
        }
        List<UUID> savedBranches = syncPlanBranches(tenantId, saved.getId(), saved.getBranchScope(), req.allowedBranchIds());
        List<PlanTriggerDto> triggers = planTriggerRepository.findByPlanIdAndTenantId(planId, tenantId).stream()
            .map(this::toTriggerDto)
            .toList();
        return toDto(saved, savedBranches, triggers);
    }

    @Transactional(readOnly = true)
    public LifecycleImpactDto evaluateImpact(UUID planId, LifecycleAction action) {
        UUID tenantId = TenantContextHolder.getTenantId();
        SubscriptionPlan plan = planRepository.findByIdAndTenantIdAndDeletedAtIsNull(planId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Plan de suscripción no encontrado"));

        LifecycleImpactAccumulator acc = new LifecycleImpactAccumulator(
            com.restaurant.app.core.lifecycle.api.LifecycleEntityType.MEMBERSHIP_PLAN,
            plan.getId(),
            plan.getName(),
            action
        );

        List<SubscriptionPlanTrigger> triggers = planTriggerRepository.findByPlanIdAndTenantId(planId, tenantId);
        CatalogPublicApi catalogApi = catalogPublicApiProvider != null ? catalogPublicApiProvider.getIfAvailable() : null;
        if (catalogApi != null) {
            for (SubscriptionPlanTrigger trigger : triggers) {
                if (!trigger.isActive() || trigger.getTriggerSource() != TriggerSource.CATALOG_ITEM || trigger.getCatalogItemId() == null) {
                    continue;
                }
                addSellableTriggerDependent(catalogApi, trigger, acc);
            }
        }

        long activeSubs = customerSubscriptionRepository != null
            ? customerSubscriptionRepository.countByTenantIdAndPlanIdAndStatusIn(tenantId, planId, ACTIVE_PLAN_STATUSES)
            : 0L;

        if (action == LifecycleAction.DISABLE && activeSubs > 0) {
            acc.addWarning("Existen " + activeSubs + " suscripción(es) vigente(s) asociadas a este plan; conservarán su vigencia hasta expirar.");
        } else if (action == LifecycleAction.DELETE) {
            if (activeSubs > 0) {
                acc.addBlocker(
                    "ACTIVE_SUBSCRIPTIONS",
                    "No se puede archivar porque existen " + activeSubs
                        + " suscripción(es) vigente(s) (ACTIVE/FROZEN/SCHEDULED). Pausa el plan para detener nuevas ventas hasta que venzan."
                );
            }
            if (!triggers.isEmpty()) {
                acc.addWarning("Al archivar se desactivarán automáticamente las reglas/disparadores de este plan.");
            }
        }

        return acc.build();
    }

    @Transactional
    public SubscriptionPlanDto updateStatus(UUID planId, boolean active) {
        return updateStatus(planId, active, LifecycleExecutionRequest.empty());
    }

    @Transactional
    public SubscriptionPlanDto updateStatus(UUID planId, boolean active, LifecycleExecutionRequest execution) {
        UUID tenantId = TenantContextHolder.getTenantId();
        SubscriptionPlan plan = planRepository.findByIdAndTenantIdAndDeletedAtIsNull(planId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Plan de suscripción no encontrado"));
        plan.setActive(active);
        SubscriptionPlan saved = planRepository.save(plan);

        List<SubscriptionPlanTrigger> triggers = planTriggerRepository.findByPlanIdAndTenantId(planId, tenantId);
        if (!active && execution != null && !execution.selectedDependentIds().isEmpty()) {
            pauseSelectedTriggerSellables(tenantId, triggers, execution.selectedDependentIds());
        }

        List<UUID> branchIds = planBranchRepository.findByPlanIdAndTenantId(planId, tenantId).stream()
            .map(SubscriptionPlanBranch::getBranchId)
            .toList();
        List<PlanTriggerDto> triggerDtos = triggers.stream()
            .map(this::toTriggerDto)
            .toList();
        return toDto(saved, branchIds, triggerDtos);
    }

    @Transactional
    public void deletePlan(UUID planId, LifecycleExecutionRequest execution) {
        UUID tenantId = TenantContextHolder.getTenantId();
        SubscriptionPlan plan = planRepository.findByIdAndTenantIdAndDeletedAtIsNull(planId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Plan de suscripción no encontrado"));

        long activeSubs = customerSubscriptionRepository != null
            ? customerSubscriptionRepository.countByTenantIdAndPlanIdAndStatusIn(tenantId, planId, ACTIVE_PLAN_STATUSES)
            : 0L;
        if (activeSubs > 0) {
            throw new BusinessRuleException(
                "No se puede archivar el plan porque tiene " + activeSubs + " suscripción(es) vigente(s). Pausa el plan primero."
            );
        }

        plan.markDeleted(TenantContextHolder.getUserId());
        planRepository.save(plan);

        List<SubscriptionPlanTrigger> triggers = planTriggerRepository.findByPlanIdAndTenantId(planId, tenantId);
        for (SubscriptionPlanTrigger trigger : triggers) {
            if (trigger.isActive()) {
                trigger.setActive(false);
            }
        }
        planTriggerRepository.saveAll(triggers);

        if (execution != null && !execution.selectedDependentIds().isEmpty()) {
            pauseSelectedTriggerSellables(tenantId, triggers, execution.selectedDependentIds());
        }
    }

    @Transactional(readOnly = true)
    List<SubscriptionPlan> listArchived(UUID tenantId) {
        return planRepository.findByTenantIdAndDeletedAtIsNotNullOrderByDeletedAtDesc(tenantId);
    }

    @Transactional
    void restorePlan(UUID tenantId, UUID planId) {
        SubscriptionPlan plan = planRepository.findByIdAndTenantId(planId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Plan de suscripción no encontrado"));
        if (!plan.isDeleted()) {
            return;
        }
        plan.restorePaused();
        planRepository.save(plan);
    }

    private void addSellableTriggerDependent(
        CatalogPublicApi catalogApi,
        SubscriptionPlanTrigger trigger,
        LifecycleImpactAccumulator acc
    ) {
        UUID itemId = trigger.getCatalogItemId();
        if (trigger.getCatalogItemKind() == CatalogItemKind.COMBO) {
            var comboOpt = catalogApi.findComboById(itemId);
            if (comboOpt.isPresent() && comboOpt.get().isActive()) {
                acc.addCompatibleDependent(
                    "COMBO",
                    itemId,
                    comboOpt.get().name(),
                    "Combo POS que activa este plan al venderse.",
                    "KEEP_DEPENDENTS"
                );
                return;
            }
        }
        var dishOpt = catalogApi.findDishById(itemId);
        if (dishOpt.isPresent() && dishOpt.get().isActive()) {
            acc.addCompatibleDependent(
                "DISH",
                itemId,
                dishOpt.get().name(),
                "Vendible POS que activa este plan al venderse.",
                "KEEP_DEPENDENTS"
            );
        } else {
            var comboFallback = catalogApi.findComboById(itemId);
            if (comboFallback.isPresent() && comboFallback.get().isActive()) {
                acc.addCompatibleDependent(
                    "COMBO",
                    itemId,
                    comboFallback.get().name(),
                    "Combo POS que activa este plan al venderse.",
                    "KEEP_DEPENDENTS"
                );
            }
        }
    }

    private void pauseSelectedTriggerSellables(
        UUID tenantId,
        List<SubscriptionPlanTrigger> triggers,
        List<UUID> selectedIds
    ) {
        CatalogPublicApi catalogApi = catalogPublicApiProvider != null ? catalogPublicApiProvider.getIfAvailable() : null;
        if (catalogApi == null) {
            return;
        }
        Set<UUID> planSellableIds = triggers.stream()
            .filter(t -> t.getTriggerSource() == TriggerSource.CATALOG_ITEM && t.getCatalogItemId() != null)
            .map(SubscriptionPlanTrigger::getCatalogItemId)
            .collect(Collectors.toCollection(LinkedHashSet::new));
        for (UUID selectedId : selectedIds) {
            if (selectedId != null && planSellableIds.contains(selectedId)) {
                catalogApi.deactivateSellableIfActive(tenantId, selectedId);
            }
        }
    }

    @Transactional
    public void seedStarterPlansForGymOnboarding(UUID tenantId, UUID branchId) {
        if (tenantId == null || !planRepository.findByTenantIdAndDeletedAtIsNullOrderBySelectionPriorityAscNameAsc(tenantId).isEmpty()) {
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
            planBranchRepository.save(new SubscriptionPlanBranch(savedPack.getId(), tenantId, branchId));
        }
    }

    @Transactional
    public SubscriptionPlanDto replaceTriggers(UUID planId, ReplacePlanTriggersRequest req) {
        UUID tenantId = TenantContextHolder.getTenantId();
        SubscriptionPlan plan = planRepository.findByIdAndTenantIdAndDeletedAtIsNull(planId, tenantId)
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
