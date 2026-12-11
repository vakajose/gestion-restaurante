package com.restaurant.app.modules.catalog.internal;

import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.lifecycle.api.LifecycleAction;
import com.restaurant.app.core.lifecycle.api.LifecycleDependencyContributor;
import com.restaurant.app.core.lifecycle.api.LifecycleEntityType;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactAccumulator;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactDto;
import com.restaurant.app.core.lifecycle.api.LifecycleResolutionOptionDto;
import com.restaurant.app.core.lifecycle.api.LifecycleResolutionStrategy;
import com.restaurant.app.modules.catalog.api.InventoryStrategy;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
class CatalogLifecycleService {

    private final DishRepository dishRepository;
    private final ComboRepository comboRepository;
    private final CategoryRepository categoryRepository;
    private final IngredientRepository ingredientRepository;
    private final DishRecipeRepository dishRecipeRepository;
    private final ModifierGroupRepository modifierGroupRepository;
    private final DailyMenuRepository dailyMenuRepository;
    private final BranchServiceSessionRepository branchServiceSessionRepository;
    private final ObjectProvider<List<LifecycleDependencyContributor>> contributorsProvider;

    CatalogLifecycleService(
        DishRepository dishRepository,
        ComboRepository comboRepository,
        CategoryRepository categoryRepository,
        IngredientRepository ingredientRepository,
        DishRecipeRepository dishRecipeRepository,
        ModifierGroupRepository modifierGroupRepository,
        DailyMenuRepository dailyMenuRepository,
        BranchServiceSessionRepository branchServiceSessionRepository,
        ObjectProvider<List<LifecycleDependencyContributor>> contributorsProvider
    ) {
        this.dishRepository = dishRepository;
        this.comboRepository = comboRepository;
        this.categoryRepository = categoryRepository;
        this.ingredientRepository = ingredientRepository;
        this.dishRecipeRepository = dishRecipeRepository;
        this.modifierGroupRepository = modifierGroupRepository;
        this.dailyMenuRepository = dailyMenuRepository;
        this.branchServiceSessionRepository = branchServiceSessionRepository;
        this.contributorsProvider = contributorsProvider;
    }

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
