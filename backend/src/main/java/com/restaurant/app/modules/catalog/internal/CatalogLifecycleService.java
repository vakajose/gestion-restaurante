package com.restaurant.app.modules.catalog.internal;

import com.restaurant.app.core.audit.api.AuditCategory;
import com.restaurant.app.core.audit.api.AuditSeverity;
import com.restaurant.app.core.audit.api.TenantAuditEvent;
import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.common.exception.ResourceConflictException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.core.entitlements.api.QuotaResource;
import com.restaurant.app.core.entitlements.api.TenantEntitlementService;
import com.restaurant.app.core.lifecycle.api.ArchivedEntityDto;
import com.restaurant.app.core.lifecycle.api.LifecycleAction;
import com.restaurant.app.core.lifecycle.api.LifecycleDependencyContributor;
import com.restaurant.app.core.lifecycle.api.LifecycleDependencyDto;
import com.restaurant.app.core.lifecycle.api.LifecycleEntityType;
import com.restaurant.app.core.lifecycle.api.LifecycleExecutionRequest;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactAccumulator;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactDto;
import com.restaurant.app.core.lifecycle.api.LifecycleResolutionOptionDto;
import com.restaurant.app.core.lifecycle.api.LifecycleResolutionStrategy;
import com.restaurant.app.modules.catalog.api.InventoryStrategy;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional
class CatalogLifecycleService {

    private final DishRepository dishRepository;
    private final ComboRepository comboRepository;
    private final CategoryRepository categoryRepository;
    private final IngredientRepository ingredientRepository;
    private final DishRecipeRepository dishRecipeRepository;
    private final ModifierGroupRepository modifierGroupRepository;
    private final DailyMenuRepository dailyMenuRepository;
    private final BranchServiceSessionRepository branchServiceSessionRepository;
    private final CatalogServiceImpl catalogService;
    private final ObjectProvider<DailyMenuServiceImpl> dailyMenuServiceProvider;
    private final TenantEntitlementService tenantEntitlementService;
    private final ObjectProvider<List<LifecycleDependencyContributor>> contributorsProvider;
    private final ObjectProvider<ApplicationEventPublisher> eventPublisherProvider;

    CatalogLifecycleService(
        DishRepository dishRepository,
        ComboRepository comboRepository,
        CategoryRepository categoryRepository,
        IngredientRepository ingredientRepository,
        DishRecipeRepository dishRecipeRepository,
        ModifierGroupRepository modifierGroupRepository,
        DailyMenuRepository dailyMenuRepository,
        BranchServiceSessionRepository branchServiceSessionRepository,
        CatalogServiceImpl catalogService,
        ObjectProvider<DailyMenuServiceImpl> dailyMenuServiceProvider,
        TenantEntitlementService tenantEntitlementService,
        ObjectProvider<List<LifecycleDependencyContributor>> contributorsProvider,
        ObjectProvider<ApplicationEventPublisher> eventPublisherProvider
    ) {
        this.dishRepository = dishRepository;
        this.comboRepository = comboRepository;
        this.categoryRepository = categoryRepository;
        this.ingredientRepository = ingredientRepository;
        this.dishRecipeRepository = dishRecipeRepository;
        this.modifierGroupRepository = modifierGroupRepository;
        this.dailyMenuRepository = dailyMenuRepository;
        this.branchServiceSessionRepository = branchServiceSessionRepository;
        this.catalogService = catalogService;
        this.dailyMenuServiceProvider = dailyMenuServiceProvider;
        this.tenantEntitlementService = tenantEntitlementService;
        this.contributorsProvider = contributorsProvider;
        this.eventPublisherProvider = eventPublisherProvider;
    }

    @Transactional(readOnly = true)
    LifecycleImpactDto evaluateImpact(
        UUID tenantId,
        LifecycleEntityType entityType,
        UUID entityId,
        LifecycleAction action
    ) {
        return switch (entityType) {
            case DISH -> evaluateDishImpact(tenantId, entityId, action);
            case COMBO -> evaluateComboImpact(tenantId, entityId, action);
            case CATEGORY -> evaluateCategoryImpact(tenantId, entityId, action);
            case INGREDIENT -> evaluateIngredientImpact(tenantId, entityId, action);
            case MODIFIER_GROUP -> evaluateModifierGroupImpact(tenantId, entityId, action);
            case DAILY_MENU -> evaluateDailyMenuImpact(tenantId, entityId, action);
            default -> throw new IllegalArgumentException("Tipo de entidad no soportado en Catálogo: " + entityType);
        };
    }

    void executeDelete(
        UUID tenantId,
        UUID actorId,
        String actorUsername,
        LifecycleEntityType entityType,
        UUID entityId,
        LifecycleExecutionRequest rawRequest
    ) {
        LifecycleExecutionRequest request = rawRequest != null ? rawRequest : LifecycleExecutionRequest.empty();
        LifecycleImpactDto impact = evaluateImpact(tenantId, entityType, entityId, LifecycleAction.DELETE);
        assertCanProceed(impact);

        LifecycleResolutionStrategy effectiveResolution = resolveEffectiveStrategy(entityType, LifecycleAction.DELETE, impact, request);
        LifecycleExecutionRequest effectiveRequest = new LifecycleExecutionRequest(
            effectiveResolution,
            request.targetCategoryId(),
            request.targetIngredientId(),
            request.applyToLinkedInventory()
        );

        applyLocalResolution(tenantId, entityType, entityId, LifecycleAction.DELETE, impact, effectiveRequest);
        applyContributorResolutions(tenantId, entityType, entityId, LifecycleAction.DELETE, effectiveRequest);
        markEntityDeleted(tenantId, actorId, entityType, entityId);
        publishAudit(tenantId, actorId, actorUsername, "LIFECYCLE_DELETED", AuditSeverity.WARN, entityType, entityId);
    }

    Object updateStatus(
        UUID tenantId,
        UUID actorId,
        String actorUsername,
        LifecycleEntityType entityType,
        UUID entityId,
        boolean isActive,
        LifecycleExecutionRequest rawRequest
    ) {
        if (!isActive) {
            LifecycleExecutionRequest request = rawRequest != null ? rawRequest : LifecycleExecutionRequest.empty();
            LifecycleImpactDto impact = evaluateImpact(tenantId, entityType, entityId, LifecycleAction.DISABLE);
            assertCanProceed(impact);

            LifecycleResolutionStrategy effectiveResolution = resolveEffectiveStrategy(entityType, LifecycleAction.DISABLE, impact, request);
            LifecycleExecutionRequest effectiveRequest = new LifecycleExecutionRequest(
                effectiveResolution,
                request.targetCategoryId(),
                request.targetIngredientId(),
                request.applyToLinkedInventory()
            );

            applyLocalResolution(tenantId, entityType, entityId, LifecycleAction.DISABLE, impact, effectiveRequest);
            applyContributorResolutions(tenantId, entityType, entityId, LifecycleAction.DISABLE, effectiveRequest);
        }

        Object result = applyEntityActiveState(tenantId, entityType, entityId, isActive);
        publishAudit(
            tenantId,
            actorId,
            actorUsername,
            isActive ? "LIFECYCLE_ENABLED" : "LIFECYCLE_DISABLED",
            AuditSeverity.INFO,
            entityType,
            entityId
        );
        return result;
    }

    @Transactional(readOnly = true)
    List<ArchivedEntityDto> listArchived(UUID tenantId, LifecycleEntityType typeFilter, String query) {
        List<ArchivedEntityDto> items = new ArrayList<>();
        Map<UUID, String> categoryMap = catalogService.getCategoryMap(tenantId);

        if (typeFilter == null || typeFilter == LifecycleEntityType.DISH) {
            dishRepository.findByTenantIdAndDeletedAtIsNotNullOrderByDeletedAtDesc(tenantId)
                .forEach(d -> items.add(new ArchivedEntityDto(
                    LifecycleEntityType.DISH, d.getId(), d.getCode(), d.getName(),
                    categoryMap.getOrDefault(d.getCategoryId(), ""), d.getDeletedAt(), d.getDeletedBy()
                )));
        }
        if (typeFilter == null || typeFilter == LifecycleEntityType.COMBO) {
            comboRepository.findByTenantIdAndDeletedAtIsNotNullOrderByDeletedAtDesc(tenantId)
                .forEach(c -> items.add(new ArchivedEntityDto(
                    LifecycleEntityType.COMBO, c.getId(), c.getCode(), c.getName(),
                    categoryMap.getOrDefault(c.getCategoryId(), ""), c.getDeletedAt(), c.getDeletedBy()
                )));
        }
        if (typeFilter == null || typeFilter == LifecycleEntityType.CATEGORY) {
            categoryRepository.findByTenantIdAndDeletedAtIsNotNullOrderByDeletedAtDesc(tenantId)
                .forEach(c -> items.add(new ArchivedEntityDto(
                    LifecycleEntityType.CATEGORY, c.getId(), c.getCodePrefix(), c.getName(),
                    null, c.getDeletedAt(), c.getDeletedBy()
                )));
        }
        if (typeFilter == null || typeFilter == LifecycleEntityType.INGREDIENT) {
            ingredientRepository.findByTenantIdAndDeletedAtIsNotNullOrderByDeletedAtDesc(tenantId)
                .forEach(i -> items.add(new ArchivedEntityDto(
                    LifecycleEntityType.INGREDIENT, i.getId(), i.getUnitOfMeasure(), i.getName(),
                    null, i.getDeletedAt(), i.getDeletedBy()
                )));
        }
        if (typeFilter == null || typeFilter == LifecycleEntityType.MODIFIER_GROUP) {
            modifierGroupRepository.findByTenantIdAndDeletedAtIsNotNullOrderByDeletedAtDesc(tenantId)
                .forEach(mg -> items.add(new ArchivedEntityDto(
                    LifecycleEntityType.MODIFIER_GROUP, mg.getId(), null, mg.getName(),
                    null, mg.getDeletedAt(), mg.getDeletedBy()
                )));
        }
        if (typeFilter == null || typeFilter == LifecycleEntityType.DAILY_MENU) {
            dailyMenuRepository.findByTenantIdAndDeletedAtIsNotNullOrderByDeletedAtDesc(tenantId)
                .forEach(m -> items.add(new ArchivedEntityDto(
                    LifecycleEntityType.DAILY_MENU, m.getId(), null, m.getName(),
                    null, m.getDeletedAt(), m.getDeletedBy()
                )));
        }

        String normalizedQ = query != null ? query.trim().toLowerCase(Locale.ROOT) : "";
        return items.stream()
            .filter(item -> normalizedQ.isEmpty()
                || (item.name() != null && item.name().toLowerCase(Locale.ROOT).contains(normalizedQ))
                || (item.code() != null && item.code().toLowerCase(Locale.ROOT).contains(normalizedQ)))
            .sorted(Comparator.comparing(ArchivedEntityDto::deletedAt, Comparator.nullsLast(Comparator.reverseOrder())))
            .toList();
    }

    Object restore(
        UUID tenantId,
        UUID actorId,
        String actorUsername,
        LifecycleEntityType entityType,
        UUID entityId
    ) {
        Object result = switch (entityType) {
            case DISH -> restoreDish(tenantId, entityId);
            case COMBO -> restoreCombo(tenantId, entityId);
            case CATEGORY -> restoreCategory(tenantId, entityId);
            case INGREDIENT -> restoreIngredient(tenantId, entityId);
            case MODIFIER_GROUP -> restoreModifierGroup(tenantId, entityId);
            case DAILY_MENU -> restoreDailyMenu(tenantId, entityId);
            default -> throw new IllegalArgumentException("Tipo de entidad no soportado para restaurar: " + entityType);
        };
        publishAudit(tenantId, actorId, actorUsername, "LIFECYCLE_RESTORED", AuditSeverity.INFO, entityType, entityId);
        return result;
    }

    private Object restoreDish(UUID tenantId, UUID dishId) {
        Dish dish = dishRepository.findByIdAndTenantId(dishId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Vendible", dishId));
        if (!dish.isDeleted()) {
            throw new BusinessRuleException("El vendible no se encuentra archivado.");
        }
        dish.restorePaused();
        Dish saved = dishRepository.save(dish);
        catalogService.invalidateCatalogCache(tenantId, saved.getBranchId());
        String catName = categoryRepository.findByIdAndTenantId(saved.getCategoryId(), tenantId)
            .map(Category::getName).orElse("");
        return catalogService.toDishDto(saved, catName);
    }

    private Object restoreCombo(UUID tenantId, UUID comboId) {
        Combo combo = comboRepository.findByIdAndTenantId(comboId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Combo", comboId));
        if (!combo.isDeleted()) {
            throw new BusinessRuleException("El combo no se encuentra archivado.");
        }
        combo.restorePaused();
        Combo saved = comboRepository.save(combo);
        catalogService.invalidateCatalogCache(tenantId, saved.getBranchId());
        return CatalogMapper.toComboDto(saved, catalogService.getDishNameMap(tenantId), catalogService.getCategoryMap(tenantId));
    }

    @Transactional(readOnly = true)
    Optional<String> findRestoreConflictReason(UUID tenantId, LifecycleEntityType entityType, UUID entityId) {
        if (entityType == LifecycleEntityType.CATEGORY) {
            return categoryRepository.findByIdAndTenantId(entityId, tenantId)
                .flatMap(cat -> findCategoryRestoreConflict(tenantId, cat));
        }
        return Optional.empty();
    }

    private Optional<String> findCategoryRestoreConflict(UUID tenantId, Category category) {
        if (category.getCodePrefix() != null
            && categoryRepository.existsByTenantIdAndCodePrefixIgnoreCaseAndIdNot(
                tenantId, category.getCodePrefix(), category.getId()
            )) {
            return Optional.of(
                "No se puede restaurar la categoría porque ya existe otra categoría activa con el prefijo '"
                    + category.getCodePrefix() + "'."
            );
        }
        if (category.getName() != null
            && categoryRepository.existsByTenantIdAndNameIgnoreCaseAndIdNot(
                tenantId, category.getName(), category.getId()
            )) {
            return Optional.of(
                "No se puede restaurar la categoría porque ya existe otra categoría activa con el nombre '"
                    + category.getName() + "'."
            );
        }
        return Optional.empty();
    }

    private Object restoreCategory(UUID tenantId, UUID categoryId) {
        Category cat = categoryRepository.findByIdAndTenantId(categoryId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Categoría", categoryId));
        if (!cat.isDeleted()) {
            throw new BusinessRuleException("La categoría no se encuentra archivada.");
        }
        findCategoryRestoreConflict(tenantId, cat).ifPresent(reason -> {
            throw new ResourceConflictException(reason);
        });
        cat.restorePaused();
        Category saved = categoryRepository.save(cat);
        catalogService.invalidateCatalogCache(tenantId, null);
        return catalogService.toCategoryDto(saved);
    }

    private Object restoreIngredient(UUID tenantId, UUID ingredientId) {
        Ingredient ing = ingredientRepository.findByIdAndTenantId(ingredientId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Materia prima", ingredientId));
        if (!ing.isDeleted()) {
            throw new BusinessRuleException("La materia prima no se encuentra archivada.");
        }
        ing.restorePaused();
        Ingredient saved = ingredientRepository.save(ing);
        catalogService.invalidateCatalogCache(tenantId, null);
        return catalogService.toIngredientDto(saved);
    }

    private Object restoreModifierGroup(UUID tenantId, UUID groupId) {
        ModifierGroup group = modifierGroupRepository.findByIdAndTenantId(groupId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Grupo de complementos", groupId));
        if (!group.isDeleted()) {
            throw new BusinessRuleException("El grupo de complementos no se encuentra archivado.");
        }
        group.restorePaused();
        ModifierGroup saved = modifierGroupRepository.save(group);
        catalogService.invalidateCatalogCache(tenantId, null);
        return CatalogMapper.toModifierGroupDto(saved);
    }

    private Object restoreDailyMenu(UUID tenantId, UUID menuId) {
        DailyMenu menu = dailyMenuRepository.findByIdAndTenantId(menuId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Lista de ventas", menuId));
        if (!menu.isDeleted()) {
            throw new BusinessRuleException("La lista de ventas no se encuentra archivada.");
        }
        menu.restorePaused();
        DailyMenu saved = dailyMenuRepository.save(menu);
        DailyMenuServiceImpl dailyMenuService = dailyMenuServiceProvider != null ? dailyMenuServiceProvider.getIfAvailable() : null;
        return dailyMenuService != null ? dailyMenuService.toDailyMenuDto(saved) : Map.of("id", saved.getId(), "isActive", saved.isActive());
    }

    private void assertCanProceed(LifecycleImpactDto impact) {
        if (!impact.canProceed()) {
            String message = impact.blockers().isEmpty()
                ? "La operación está bloqueada por reglas de negocio."
                : impact.blockers().getFirst().message();
            throw new BusinessRuleException(message);
        }
    }

    private LifecycleResolutionStrategy resolveEffectiveStrategy(
        LifecycleEntityType entityType,
        LifecycleAction action,
        LifecycleImpactDto impact,
        LifecycleExecutionRequest request
    ) {
        if (request.resolution() != null) {
            return request.resolution();
        }
        if (impact.strictDependents().isEmpty()) {
            return action == LifecycleAction.DELETE
                ? LifecycleResolutionStrategy.DETACH_AND_CONTINUE
                : LifecycleResolutionStrategy.KEEP_DEPENDENTS;
        }
        // Compatibilidad heredada: DELETE /modifier-groups/{id} sin cuerpo desvincula automáticamente
        if (entityType == LifecycleEntityType.MODIFIER_GROUP && action == LifecycleAction.DELETE) {
            return LifecycleResolutionStrategy.DETACH_AND_CONTINUE;
        }
        if (entityType == LifecycleEntityType.CATEGORY) {
            throw new ResourceConflictException("No se puede eliminar la categoría porque tiene vendibles o combos asociados. Reasígnalos primero.");
        }
        throw new BusinessRuleException(
            "Existen dependencias estrictas (" + impact.strictDependents().size() + "). Selecciona una estrategia de resolución antes de continuar."
        );
    }

    private void applyLocalResolution(
        UUID tenantId,
        LifecycleEntityType entityType,
        UUID entityId,
        LifecycleAction action,
        LifecycleImpactDto impact,
        LifecycleExecutionRequest request
    ) {
        LifecycleResolutionStrategy strategy = request.resolution();
        switch (entityType) {
            case DISH -> applyDishResolution(tenantId, entityId, action, impact, strategy);
            case COMBO -> applyComboResolution(tenantId, entityId, action);
            case CATEGORY -> applyCategoryResolution(tenantId, entityId, impact, request);
            case INGREDIENT -> applyIngredientResolution(tenantId, entityId, action, impact, request);
            case MODIFIER_GROUP -> applyModifierGroupResolution(tenantId, entityId, impact, strategy);
            case DAILY_MENU -> { /* limpieza en markEntityDeleted */ }
            default -> { /* sin acción local */ }
        }
    }

    private void applyDishResolution(
        UUID tenantId,
        UUID dishId,
        LifecycleAction action,
        LifecycleImpactDto impact,
        LifecycleResolutionStrategy strategy
    ) {
        if (strategy == LifecycleResolutionStrategy.PAUSE_STRICT_DEPENDENTS
            || strategy == LifecycleResolutionStrategy.PAUSE_ALL_DEPENDENTS) {
            for (LifecycleDependencyDto dep : impact.strictDependents()) {
                if ("COMBO".equals(dep.entityType())) {
                    pauseComboAndNotify(tenantId, dep.entityId());
                }
            }
        }
        if (action == LifecycleAction.DELETE || strategy == LifecycleResolutionStrategy.DETACH_AND_CONTINUE) {
            for (DailyMenu menu : dailyMenuRepository.findByTenantIdAndDeletedAtIsNull(tenantId)) {
                boolean removed = menu.getItems().removeIf(i -> i.getDish() != null && dishId.equals(i.getDish().getId()));
                if (removed) {
                    dailyMenuRepository.save(menu);
                }
            }
        }
    }

    private void applyComboResolution(UUID tenantId, UUID comboId, LifecycleAction action) {
        if (action == LifecycleAction.DELETE) {
            for (DailyMenu menu : dailyMenuRepository.findByTenantIdAndDeletedAtIsNull(tenantId)) {
                boolean removed = menu.getCombos().removeIf(c -> comboId.equals(c.getComboId()));
                if (removed) {
                    dailyMenuRepository.save(menu);
                }
            }
        }
    }

    private void applyCategoryResolution(
        UUID tenantId,
        UUID categoryId,
        LifecycleImpactDto impact,
        LifecycleExecutionRequest request
    ) {
        if (impact.strictDependents().isEmpty()) {
            return;
        }
        if (request.resolution() != LifecycleResolutionStrategy.REASSIGN_TO || request.targetCategoryId() == null) {
            throw new ValidationException("Debe seleccionar una categoría destino para reasignar los elementos.");
        }
        if (categoryId.equals(request.targetCategoryId())) {
            throw new ValidationException("La categoría destino debe ser distinta a la categoría actual.");
        }
        if (!categoryRepository.existsByIdAndTenantId(request.targetCategoryId(), tenantId)) {
            throw new EntityNotFoundException("Categoría destino", request.targetCategoryId());
        }

        for (Dish d : dishRepository.findByTenantIdAndCategoryIdAndDeletedAtIsNull(tenantId, categoryId)) {
            d.setCategoryId(request.targetCategoryId());
            dishRepository.save(d);
        }
        for (Combo c : comboRepository.findByTenantIdAndCategoryIdAndDeletedAtIsNull(tenantId, categoryId)) {
            c.setCategoryId(request.targetCategoryId());
            comboRepository.save(c);
        }
    }

    private void applyIngredientResolution(
        UUID tenantId,
        UUID ingredientId,
        LifecycleAction action,
        LifecycleImpactDto impact,
        LifecycleExecutionRequest request
    ) {
        LifecycleResolutionStrategy strategy = request.resolution();
        if (strategy == LifecycleResolutionStrategy.PAUSE_STRICT_DEPENDENTS
            || strategy == LifecycleResolutionStrategy.PAUSE_ALL_DEPENDENTS) {
            for (LifecycleDependencyDto dep : impact.strictDependents()) {
                if ("DISH".equals(dep.entityType())) {
                    pauseDishAndNotify(tenantId, dep.entityId());
                }
            }
        }
        if (action == LifecycleAction.DELETE || strategy == LifecycleResolutionStrategy.DETACH_AND_CONTINUE) {
            for (Dish d : dishRepository.findByTenantId(tenantId)) {
                if (dishRecipeRepository.existsByDishIdAndIngredientId(d.getId(), ingredientId)) {
                    List<DishRecipe> kept = dishRecipeRepository.findByDishId(d.getId()).stream()
                        .filter(r -> !ingredientId.equals(r.getIngredientId()))
                        .toList();
                    dishRecipeRepository.deleteByDishId(d.getId());
                    dishRecipeRepository.saveAll(kept);
                }
            }
            for (ModifierGroup group : modifierGroupRepository.findAllWithModifiersByTenantId(tenantId)) {
                boolean changed = false;
                for (Modifier mod : group.getModifiers()) {
                    if (ingredientId.equals(mod.getIngredientId())) {
                        mod.setIngredientId(null);
                        changed = true;
                    }
                }
                if (changed) {
                    modifierGroupRepository.save(group);
                }
            }
        }
    }

    private void applyModifierGroupResolution(
        UUID tenantId,
        UUID groupId,
        LifecycleImpactDto impact,
        LifecycleResolutionStrategy strategy
    ) {
        if (strategy == LifecycleResolutionStrategy.PAUSE_STRICT_DEPENDENTS
            || strategy == LifecycleResolutionStrategy.PAUSE_ALL_DEPENDENTS) {
            for (LifecycleDependencyDto dep : impact.strictDependents()) {
                if ("DISH".equals(dep.entityType())) {
                    pauseDishAndNotify(tenantId, dep.entityId());
                } else if ("COMBO".equals(dep.entityType())) {
                    pauseComboAndNotify(tenantId, dep.entityId());
                }
            }
        }
        if (strategy == LifecycleResolutionStrategy.DETACH_AND_CONTINUE) {
            for (Dish d : dishRepository.findByTenantId(tenantId)) {
                if (d.getModifierGroups().removeIf(mg -> groupId.equals(mg.getId()))) {
                    dishRepository.save(d);
                }
            }
            for (Combo c : comboRepository.findByTenantId(tenantId)) {
                if (c.getModifierGroups().removeIf(cmg -> groupId.equals(cmg.getModifierGroup().getId()))) {
                    comboRepository.save(c);
                }
            }
        }
    }

    private void pauseDishAndNotify(UUID tenantId, UUID dishId) {
        dishRepository.findByIdAndTenantId(dishId, tenantId).filter(d -> !d.isDeleted()).ifPresent(d -> {
            d.setActive(false);
            Dish saved = dishRepository.save(d);
            DailyMenuServiceImpl dailyMenuService = dailyMenuServiceProvider != null ? dailyMenuServiceProvider.getIfAvailable() : null;
            if (dailyMenuService != null) {
                dailyMenuService.onDishUpdated(saved);
            }
        });
    }

    private void pauseComboAndNotify(UUID tenantId, UUID comboId) {
        comboRepository.findByIdAndTenantId(comboId, tenantId).filter(c -> !c.isDeleted()).ifPresent(c -> {
            c.setActive(false);
            Combo saved = comboRepository.save(c);
            DailyMenuServiceImpl dailyMenuService = dailyMenuServiceProvider != null ? dailyMenuServiceProvider.getIfAvailable() : null;
            if (dailyMenuService != null) {
                dailyMenuService.onComboDeactivated(saved);
            }
        });
    }

    private void markEntityDeleted(UUID tenantId, UUID actorId, LifecycleEntityType entityType, UUID entityId) {
        switch (entityType) {
            case DISH -> {
                Dish d = dishRepository.findByIdAndTenantId(entityId, tenantId)
                    .filter(item -> !item.isDeleted())
                    .orElseThrow(() -> new EntityNotFoundException("Vendible", entityId));
                d.markDeleted(actorId);
                Dish saved = dishRepository.save(d);
                DailyMenuServiceImpl dm = dailyMenuServiceProvider != null ? dailyMenuServiceProvider.getIfAvailable() : null;
                if (dm != null) {
                    dm.onDishUpdated(saved);
                }
                catalogService.invalidateCatalogCache(tenantId, saved.getBranchId());
            }
            case COMBO -> {
                Combo c = comboRepository.findByIdAndTenantId(entityId, tenantId)
                    .filter(item -> !item.isDeleted())
                    .orElseThrow(() -> new EntityNotFoundException("Combo", entityId));
                c.markDeleted(actorId);
                Combo saved = comboRepository.save(c);
                DailyMenuServiceImpl dm = dailyMenuServiceProvider != null ? dailyMenuServiceProvider.getIfAvailable() : null;
                if (dm != null) {
                    dm.onComboDeactivated(saved);
                }
                catalogService.invalidateCatalogCache(tenantId, saved.getBranchId());
            }
            case CATEGORY -> {
                Category cat = categoryRepository.findByIdAndTenantId(entityId, tenantId)
                    .filter(item -> !item.isDeleted())
                    .orElseThrow(() -> new EntityNotFoundException("Categoría", entityId));
                cat.markDeleted(actorId);
                categoryRepository.save(cat);
                catalogService.invalidateCatalogCache(tenantId, null);
            }
            case INGREDIENT -> {
                Ingredient ing = ingredientRepository.findByIdAndTenantId(entityId, tenantId)
                    .filter(item -> !item.isDeleted())
                    .orElseThrow(() -> new EntityNotFoundException("Materia prima", entityId));
                ing.markDeleted(actorId);
                ingredientRepository.save(ing);
                catalogService.invalidateCatalogCache(tenantId, null);
            }
            case MODIFIER_GROUP -> {
                ModifierGroup group = modifierGroupRepository.findByIdAndTenantId(entityId, tenantId)
                    .filter(item -> !item.isDeleted())
                    .orElseThrow(() -> new EntityNotFoundException("Grupo de complementos", entityId));
                group.markDeleted(actorId);
                modifierGroupRepository.saveAndFlush(group);
                catalogService.invalidateCatalogCache(tenantId, null);
            }
            case DAILY_MENU -> {
                DailyMenu menu = dailyMenuRepository.findByIdAndTenantId(entityId, tenantId)
                    .filter(item -> !item.isDeleted())
                    .orElseThrow(() -> new EntityNotFoundException("Lista de ventas", entityId));
                menu.markDeleted(actorId);
                DailyMenuServiceImpl dm = dailyMenuServiceProvider != null ? dailyMenuServiceProvider.getIfAvailable() : null;
                if (dm != null) {
                    dm.archiveMenuCleanup(menu);
                }
                dailyMenuRepository.save(menu);
            }
            default -> throw new IllegalArgumentException("Tipo no soportado: " + entityType);
        }
    }

    private Object applyEntityActiveState(UUID tenantId, LifecycleEntityType entityType, UUID entityId, boolean isActive) {
        DailyMenuServiceImpl dm = dailyMenuServiceProvider != null ? dailyMenuServiceProvider.getIfAvailable() : null;
        return switch (entityType) {
            case DISH -> {
                Dish d = dishRepository.findByIdAndTenantId(entityId, tenantId)
                    .filter(item -> !item.isDeleted())
                    .orElseThrow(() -> new EntityNotFoundException("Vendible", entityId));
                if (!d.isActive() && isActive) {
                    long activeDishes = dishRepository.countByTenantIdAndIsActiveTrue(tenantId);
                    tenantEntitlementService.assertQuotaAvailable(tenantId, QuotaResource.DISHES, activeDishes + 1);
                }
                d.setActive(isActive);
                Dish saved = dishRepository.save(d);
                if (dm != null) {
                    dm.onDishUpdated(saved);
                }
                catalogService.invalidateCatalogCache(tenantId, saved.getBranchId());
                String catName = categoryRepository.findByIdAndTenantId(saved.getCategoryId(), tenantId)
                    .map(Category::getName).orElse("");
                yield catalogService.toDishDto(saved, catName);
            }
            case COMBO -> {
                Combo c = comboRepository.findByIdAndTenantId(entityId, tenantId)
                    .filter(item -> !item.isDeleted())
                    .orElseThrow(() -> new EntityNotFoundException("Combo", entityId));
                c.setActive(isActive);
                Combo saved = comboRepository.save(c);
                if (dm != null) {
                    if (isActive) {
                        dm.onComboCreatedOrActivated(saved);
                    } else {
                        dm.onComboDeactivated(saved);
                    }
                }
                catalogService.invalidateCatalogCache(tenantId, saved.getBranchId());
                yield CatalogMapper.toComboDto(saved, catalogService.getDishNameMap(tenantId), catalogService.getCategoryMap(tenantId));
            }
            case CATEGORY -> {
                Category cat = categoryRepository.findByIdAndTenantId(entityId, tenantId)
                    .filter(item -> !item.isDeleted())
                    .orElseThrow(() -> new EntityNotFoundException("Categoría", entityId));
                cat.setActive(isActive);
                Category saved = categoryRepository.save(cat);
                catalogService.invalidateCatalogCache(tenantId, null);
                yield catalogService.toCategoryDto(saved);
            }
            case INGREDIENT -> {
                Ingredient ing = ingredientRepository.findByIdAndTenantId(entityId, tenantId)
                    .filter(item -> !item.isDeleted())
                    .orElseThrow(() -> new EntityNotFoundException("Materia prima", entityId));
                ing.setActive(isActive);
                Ingredient saved = ingredientRepository.save(ing);
                catalogService.invalidateCatalogCache(tenantId, null);
                yield catalogService.toIngredientDto(saved);
            }
            case MODIFIER_GROUP -> {
                ModifierGroup group = modifierGroupRepository.findByIdAndTenantId(entityId, tenantId)
                    .filter(item -> !item.isDeleted())
                    .orElseThrow(() -> new EntityNotFoundException("Grupo de complementos", entityId));
                group.setActive(isActive);
                ModifierGroup saved = modifierGroupRepository.save(group);
                catalogService.invalidateCatalogCache(tenantId, null);
                yield CatalogMapper.toModifierGroupDto(saved);
            }
            case DAILY_MENU -> {
                DailyMenu menu = dailyMenuRepository.findByIdAndTenantId(entityId, tenantId)
                    .filter(item -> !item.isDeleted())
                    .orElseThrow(() -> new EntityNotFoundException("Lista de ventas", entityId));
                if (!isActive && menu.isFullCatalog()) {
                    throw new BusinessRuleException("No se puede deshabilitar la lista predeterminada 'Catálogo Completo'.");
                }
                menu.setActive(isActive);
                DailyMenu saved = dailyMenuRepository.save(menu);
                yield dm != null ? dm.toDailyMenuDto(saved) : Map.of("id", saved.getId(), "isActive", saved.isActive());
            }
            default -> throw new IllegalArgumentException("Tipo no soportado: " + entityType);
        };
    }

    private void applyContributorResolutions(
        UUID tenantId,
        LifecycleEntityType entityType,
        UUID entityId,
        LifecycleAction action,
        LifecycleExecutionRequest request
    ) {
        List<LifecycleDependencyContributor> contributors = contributorsProvider != null
            ? contributorsProvider.getIfAvailable(List::of)
            : List.of();
        for (LifecycleDependencyContributor contributor : contributors) {
            contributor.applyResolution(tenantId, entityType, entityId, action, request);
        }
    }

    private void publishAudit(
        UUID tenantId,
        UUID actorId,
        String actorUsername,
        String action,
        AuditSeverity severity,
        LifecycleEntityType entityType,
        UUID entityId
    ) {
        ApplicationEventPublisher publisher = eventPublisherProvider != null ? eventPublisherProvider.getIfAvailable() : null;
        if (publisher == null) {
            return;
        }
        publisher.publishEvent(TenantAuditEvent.normal(
            tenantId,
            null,
            actorId,
            actorUsername,
            action,
            AuditCategory.CATALOG,
            severity,
            entityType.name(),
            entityId != null ? entityId.toString() : null,
            Map.of("entityType", entityType.name()),
            null,
            null
        ));
    }

    // -------------------------------------------------------------------------
    // Evaluación de impacto pre-vuelo (reutilizada desde TASK-1026)
    // -------------------------------------------------------------------------

    private LifecycleImpactDto evaluateDishImpact(UUID tenantId, UUID dishId, LifecycleAction action) {
        Dish dish = dishRepository.findByIdAndTenantId(dishId, tenantId)
            .filter(d -> !d.isDeleted())
            .orElseThrow(() -> new EntityNotFoundException("Vendible", dishId));

        LifecycleImpactAccumulator acc = new LifecycleImpactAccumulator(
            LifecycleEntityType.DISH, dish.getId(), dish.getName(), action
        );
        acc.putAttribute("dishCode", dish.getCode());

        List<Dish> activeTenantDishes = dishRepository.findByTenantId(tenantId).stream()
            .filter(d -> d.isActive() && !d.isDeleted())
            .toList();
        Set<UUID> activeDishIds = activeTenantDishes.stream().map(Dish::getId).collect(Collectors.toSet());
        Map<UUID, Dish> activeDishMap = activeTenantDishes.stream()
            .collect(Collectors.toMap(Dish::getId, d -> d, (a, b) -> a));

        evaluateCombosReferencingDish(tenantId, dish, activeDishIds, activeDishMap, acc);
        evaluateDailyMenusReferencingDish(tenantId, dishId, acc);
        contributeCrossModuleImpact(tenantId, LifecycleEntityType.DISH, dishId, action, acc);

        if (acc.hasStrictDependents()) {
            acc.addResolution(new LifecycleResolutionOptionDto(
                LifecycleResolutionStrategy.PAUSE_STRICT_DEPENDENTS,
                "Pausar dependientes estrictos y continuar",
                "Pausa automáticamente los combos/planes que no pueden operar sin este vendible."
            ));
        }
        if (acc.hasCompatibleDependents()) {
            acc.addResolution(new LifecycleResolutionOptionDto(
                LifecycleResolutionStrategy.KEEP_DEPENDENTS,
                "Mantener dependientes compatibles",
                "Los combos y listas que aún tienen alternativas activas seguirán operando sin este vendible."
            ));
        }

        return acc.build();
    }

    private void evaluateCombosReferencingDish(
        UUID tenantId,
        Dish targetDish,
        Set<UUID> activeDishIds,
        Map<UUID, Dish> activeDishMap,
        LifecycleImpactAccumulator acc
    ) {
        List<Combo> combos = comboRepository.findAllNonDeletedForBranch(tenantId, null);
        for (Combo combo : combos) {
            if (!combo.isActive()) {
                continue;
            }
            for (ComboItem item : combo.getItems()) {
                evaluateComboItemAgainstDish(combo, item, targetDish, activeDishIds, activeDishMap, acc);
            }
        }
    }

    private void evaluateComboItemAgainstDish(
        Combo combo,
        ComboItem item,
        Dish targetDish,
        Set<UUID> activeDishIds,
        Map<UUID, Dish> activeDishMap,
        LifecycleImpactAccumulator acc
    ) {
        UUID dishId = targetDish.getId();
        boolean isFixedMode = "FIXED".equalsIgnoreCase(item.getSelectionMode())
            || "FIXED".equalsIgnoreCase(item.getSelectionSource());

        if (isFixedMode) {
            if (dishId.equals(item.getDefaultDishId())) {
                if (item.isRequired() || item.getMinSelections() > 0) {
                    acc.addStrictDependent(
                        "COMBO", combo.getId(), combo.getName(),
                        "No puede continuar porque este vendible es obligatorio en el bloque '" + item.getName() + "'.",
                        "Pausar el combo o editar su composición antes de continuar."
                    );
                } else {
                    acc.addCompatibleDependent(
                        "COMBO", combo.getId(), combo.getName(),
                        "Participa como elemento opcional en el bloque '" + item.getName() + "'.",
                        "El combo puede continuar sin este elemento."
                    );
                }
            }
            return;
        }

        if ("CATEGORY".equalsIgnoreCase(item.getSelectionSource())
            && targetDish.getCategoryId() != null
            && targetDish.getCategoryId().equals(item.getCategoryId())) {
            long remaining = activeDishMap.values().stream()
                .filter(d -> targetDish.getCategoryId().equals(d.getCategoryId()) && !d.getId().equals(dishId))
                .count();
            int requiredCount = item.isRequired() ? Math.max(1, item.getMinSelections()) : item.getMinSelections();
            if (remaining < requiredCount) {
                acc.addStrictDependent(
                    "COMBO", combo.getId(), combo.getName(),
                    "El bloque por categoría '" + item.getName() + "' requiere mínimo " + requiredCount + " opciones y quedarían " + remaining + ".",
                    "Pausar el combo o agregar más ítems a la categoría."
                );
            } else {
                acc.addCompatibleDependent(
                    "COMBO", combo.getId(), combo.getName(),
                    "El bloque '" + item.getName() + "' aún conserva " + remaining + " opción(es) activa(s).",
                    "El combo puede continuar funcionando sin este elemento."
                );
            }
            return;
        }

        boolean inOptions = item.getOptions().stream().anyMatch(o -> dishId.equals(o.getDishId()));
        boolean isDefault = dishId.equals(item.getDefaultDishId());
        if (!inOptions && !isDefault) {
            return;
        }

        Set<UUID> remainingActiveOptions = new HashSet<>();
        for (ComboItemOption opt : item.getOptions()) {
            if (!dishId.equals(opt.getDishId()) && activeDishIds.contains(opt.getDishId())) {
                remainingActiveOptions.add(opt.getDishId());
            }
        }
        if (item.getDefaultDishId() != null && !dishId.equals(item.getDefaultDishId()) && activeDishIds.contains(item.getDefaultDishId())) {
            remainingActiveOptions.add(item.getDefaultDishId());
        }

        int requiredCount = item.isRequired() ? Math.max(1, item.getMinSelections()) : item.getMinSelections();
        if (remainingActiveOptions.size() < requiredCount) {
            acc.addStrictDependent(
                "COMBO", combo.getId(), combo.getName(),
                "No puede continuar: el bloque '" + item.getName() + "' requiere mínimo " + requiredCount + " opción(es) y quedarían " + remainingActiveOptions.size() + ".",
                "Pausar el combo o agregar otra opción en el bloque."
            );
        } else {
            acc.addCompatibleDependent(
                "COMBO", combo.getId(), combo.getName(),
                "Puede continuar: el bloque '" + item.getName() + "' conserva " + remainingActiveOptions.size() + " opción(es) activa(s).",
                "Se ocultará esta opción del combo."
            );
        }
    }

    private void evaluateDailyMenusReferencingDish(UUID tenantId, UUID dishId, LifecycleImpactAccumulator acc) {
        List<DailyMenu> menus = dailyMenuRepository.findByTenantIdAndDeletedAtIsNull(tenantId);
        for (DailyMenu menu : menus) {
            if (menu.isFullCatalog() || !menu.isActive()) {
                continue;
            }
            boolean containsDish = menu.getItems().stream()
                .anyMatch(item -> item.getDish() != null && dishId.equals(item.getDish().getId()));
            if (containsDish) {
                acc.addCompatibleDependent(
                    "DAILY_MENU", menu.getId(), menu.getName(),
                    "Forma parte de la lista de ventas '" + menu.getName() + "'.",
                    "Se retirará automáticamente de la lista al confirmar."
                );
            }
        }
    }

    private LifecycleImpactDto evaluateComboImpact(UUID tenantId, UUID comboId, LifecycleAction action) {
        Combo combo = comboRepository.findByIdAndTenantId(comboId, tenantId)
            .filter(c -> !c.isDeleted())
            .orElseThrow(() -> new EntityNotFoundException("Combo", comboId));

        LifecycleImpactAccumulator acc = new LifecycleImpactAccumulator(
            LifecycleEntityType.COMBO, combo.getId(), combo.getName(), action
        );

        for (DailyMenu menu : dailyMenuRepository.findByTenantIdAndDeletedAtIsNull(tenantId)) {
            if (!menu.isFullCatalog() && menu.isActive()
                && menu.getCombos().stream().anyMatch(c -> comboId.equals(c.getComboId()))) {
                acc.addCompatibleDependent(
                    "DAILY_MENU", menu.getId(), menu.getName(),
                    "Incluido en la lista de ventas '" + menu.getName() + "'.",
                    "Se retirará automáticamente de la lista."
                );
            }
        }

        contributeCrossModuleImpact(tenantId, LifecycleEntityType.COMBO, comboId, action, acc);

        if (acc.hasStrictDependents()) {
            acc.addResolution(new LifecycleResolutionOptionDto(
                LifecycleResolutionStrategy.PAUSE_STRICT_DEPENDENTS,
                "Pausar dependientes estrictos y continuar",
                "Pausa los planes/reglas dependientes afectados."
            ));
        }
        return acc.build();
    }

    private LifecycleImpactDto evaluateCategoryImpact(UUID tenantId, UUID categoryId, LifecycleAction action) {
        Category category = categoryRepository.findByIdAndTenantId(categoryId, tenantId)
            .filter(c -> !c.isDeleted())
            .orElseThrow(() -> new EntityNotFoundException("Categoría", categoryId));

        LifecycleImpactAccumulator acc = new LifecycleImpactAccumulator(
            LifecycleEntityType.CATEGORY, category.getId(), category.getName(), action
        );

        if (categoryRepository.countByTenantId(tenantId) <= 1) {
            acc.addBlocker("LAST_CATEGORY", "No se puede eliminar ni deshabilitar la última categoría del catálogo.");
        }

        List<Dish> dishesInCategory = dishRepository.findByTenantIdAndCategoryIdAndDeletedAtIsNull(tenantId, categoryId);
        for (Dish d : dishesInCategory) {
            acc.addStrictDependent(
                "DISH", d.getId(), d.getName(),
                "Vendible asignado a esta categoría (" + d.getCode() + ").",
                "Reasignar a otra categoría antes de archivar."
            );
        }

        List<Combo> combosInCategory = comboRepository.findByTenantIdAndCategoryIdAndDeletedAtIsNull(tenantId, categoryId);
        for (Combo c : combosInCategory) {
            acc.addStrictDependent(
                "COMBO", c.getId(), c.getName(),
                "Combo asignado a esta categoría (" + c.getCode() + ").",
                "Reasignar a otra categoría antes de archivar."
            );
        }

        for (DailyMenu menu : dailyMenuRepository.findByTenantIdAndDeletedAtIsNull(tenantId)) {
            if (!menu.isFullCatalog() && menu.getRules().stream()
                .anyMatch(r -> "CATEGORY".equalsIgnoreCase(r.getRuleType()) && categoryId.toString().equalsIgnoreCase(r.getTargetValue()))) {
                acc.addCompatibleDependent(
                    "DAILY_MENU", menu.getId(), menu.getName(),
                    "Lista de ventas usa una regla por esta categoría.",
                    "Se ajustará la regla al archivar."
                );
            }
        }

        contributeCrossModuleImpact(tenantId, LifecycleEntityType.CATEGORY, categoryId, action, acc);

        if (acc.build().canProceed() && acc.hasStrictDependents()) {
            acc.addResolution(new LifecycleResolutionOptionDto(
                LifecycleResolutionStrategy.REASSIGN_TO,
                "Reasignar elementos a otra categoría",
                "Mueve todos los vendibles y combos de esta categoría a la categoría destino antes de continuar.",
                true,
                "CATEGORY"
            ));
        }

        return acc.build();
    }

    private LifecycleImpactDto evaluateIngredientImpact(UUID tenantId, UUID ingredientId, LifecycleAction action) {
        Ingredient ing = ingredientRepository.findByIdAndTenantId(ingredientId, tenantId)
            .filter(i -> !i.isDeleted())
            .orElseThrow(() -> new EntityNotFoundException("Materia prima", ingredientId));

        LifecycleImpactAccumulator acc = new LifecycleImpactAccumulator(
            LifecycleEntityType.INGREDIENT, ing.getId(), ing.getName(), action
        );
        if (ing.getInventoryItemId() != null) {
            acc.putAttribute("inventoryItemId", ing.getInventoryItemId());
        }

        for (Dish dish : dishRepository.findByTenantId(tenantId)) {
            if (dishRecipeRepository.existsByDishIdAndIngredientId(dish.getId(), ingredientId)) {
                if (dish.getInventoryStrategy() == InventoryStrategy.RECIPE_BOM_STRICT && dish.isActive()) {
                    acc.addStrictDependent(
                        "DISH", dish.getId(), dish.getName(),
                        "Usa esta materia prima en receta BOM estricta (" + dish.getCode() + ").",
                        "Pausar vendibles afectados o retirar la materia prima de sus recetas."
                    );
                } else {
                    acc.addCompatibleDependent(
                        "DISH", dish.getId(), dish.getName(),
                        "Referencia esta materia prima en receta.",
                        "Puede continuar tras retirar la línea de receta."
                    );
                }
            }
        }

        for (ModifierGroup group : modifierGroupRepository.findAllWithModifiersByTenantId(tenantId)) {
            boolean usedInModifier = group.getModifiers().stream()
                .anyMatch(m -> ingredientId.equals(m.getIngredientId()));
            if (usedInModifier) {
                acc.addCompatibleDependent(
                    "MODIFIER_GROUP", group.getId(), group.getName(),
                    "Tiene complementos vinculados a esta materia prima.",
                    "Los complementos quedarán sin descuento automático de insumo."
                );
            }
        }

        contributeCrossModuleImpact(tenantId, LifecycleEntityType.INGREDIENT, ingredientId, action, acc);

        if (acc.hasStrictDependents()) {
            acc.addResolution(new LifecycleResolutionOptionDto(
                LifecycleResolutionStrategy.PAUSE_STRICT_DEPENDENTS,
                "Pausar vendibles elaborados afectados",
                "Pausa automáticamente los vendibles con receta BOM estricta que usan esta materia prima."
            ));
        }
        if (acc.hasStrictDependents() || acc.hasCompatibleDependents()) {
            acc.addResolution(new LifecycleResolutionOptionDto(
                LifecycleResolutionStrategy.DETACH_AND_CONTINUE,
                "Quitar de recetas y continuar",
                "Elimina esta materia prima de las recetas/complementos afectados sin pausar los vendibles."
            ));
        }

        return acc.build();
    }

    private LifecycleImpactDto evaluateModifierGroupImpact(UUID tenantId, UUID groupId, LifecycleAction action) {
        ModifierGroup group = modifierGroupRepository.findByIdAndTenantId(groupId, tenantId)
            .filter(mg -> !mg.isDeleted())
            .orElseThrow(() -> new EntityNotFoundException("Grupo de complementos", groupId));

        LifecycleImpactAccumulator acc = new LifecycleImpactAccumulator(
            LifecycleEntityType.MODIFIER_GROUP, group.getId(), group.getName(), action
        );

        boolean strict = group.isRequired() || group.getMinSelectable() > 0;
        for (Dish dish : dishRepository.findByTenantId(tenantId)) {
            if (dish.getModifierGroups().stream().anyMatch(mg -> groupId.equals(mg.getId()))) {
                if (strict) {
                    acc.addStrictDependent(
                        "DISH", dish.getId(), dish.getName(),
                        "Este grupo de complementos es obligatorio para vender '" + dish.getName() + "'.",
                        "Desvincular del vendible o pausar el vendible."
                    );
                } else {
                    acc.addCompatibleDependent(
                        "DISH", dish.getId(), dish.getName(),
                        "Complemento opcional asignado a '" + dish.getName() + "'.",
                        "El vendible puede continuar sin este grupo opcional."
                    );
                }
            }
        }

        for (Combo combo : comboRepository.findAllNonDeletedForBranch(tenantId, null)) {
            if (combo.getModifierGroups().stream().anyMatch(cmg -> groupId.equals(cmg.getModifierGroup().getId()))) {
                if (strict) {
                    acc.addStrictDependent(
                        "COMBO", combo.getId(), combo.getName(),
                        "Complemento obligatorio asignado al combo '" + combo.getName() + "'.",
                        "Desvincular o pausar el combo."
                    );
                } else {
                    acc.addCompatibleDependent(
                        "COMBO", combo.getId(), combo.getName(),
                        "Complemento opcional asignado al combo '" + combo.getName() + "'.",
                        "El combo puede continuar sin este grupo opcional."
                    );
                }
            }
        }

        if (acc.hasStrictDependents()) {
            acc.addResolution(new LifecycleResolutionOptionDto(
                LifecycleResolutionStrategy.PAUSE_STRICT_DEPENDENTS,
                "Pausar vendibles/combos con dependencia obligatoria",
                "Pausa los vendibles y combos donde este complemento era obligatorio."
            ));
        }
        if (acc.hasStrictDependents() || acc.hasCompatibleDependents()) {
            acc.addResolution(new LifecycleResolutionOptionDto(
                LifecycleResolutionStrategy.DETACH_AND_CONTINUE,
                "Desvincular grupo y continuar",
                "Retira la asignación de este grupo de los vendibles/combos afectados."
            ));
        }

        return acc.build();
    }

    private LifecycleImpactDto evaluateDailyMenuImpact(UUID tenantId, UUID menuId, LifecycleAction action) {
        DailyMenu menu = dailyMenuRepository.findByIdAndTenantId(menuId, tenantId)
            .filter(m -> !m.isDeleted())
            .orElseThrow(() -> new EntityNotFoundException("Lista de ventas", menuId));

        LifecycleImpactAccumulator acc = new LifecycleImpactAccumulator(
            LifecycleEntityType.DAILY_MENU, menu.getId(), menu.getName(), action
        );

        if (menu.isFullCatalog()) {
            acc.addBlocker("FULL_CATALOG_PROTECTED", "No se puede deshabilitar ni eliminar la lista predeterminada 'Catálogo Completo'.");
        }

        for (BranchServiceSession session : branchServiceSessionRepository.findOpenSessionsByTenant(tenantId)) {
            if (menuId.equals(session.getDailyMenuId())) {
                acc.addWarning("Esta lista de ventas está asignada actualmente a la sesión de servicio abierta hoy.");
            }
        }

        return acc.build();
    }

    private void contributeCrossModuleImpact(
        UUID tenantId,
        LifecycleEntityType entityType,
        UUID entityId,
        LifecycleAction action,
        LifecycleImpactAccumulator acc
    ) {
        List<LifecycleDependencyContributor> contributors = contributorsProvider != null
            ? contributorsProvider.getIfAvailable(List::of)
            : List.of();
        for (LifecycleDependencyContributor contributor : contributors) {
            contributor.contributeImpact(tenantId, entityType, entityId, action, acc);
        }
    }
}
