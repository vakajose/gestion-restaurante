package com.restaurant.app.modules.catalog.api;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public interface CatalogPublicApi {

    Optional<DishRecipeDto> getRecipeByDishId(UUID dishId);

    default Optional<DishRecipeDto> getRecipeForDish(UUID tenantId, UUID dishId) {
        return getRecipeByDishId(dishId);
    }

    BigDecimal getEffectiveDishPrice(UUID dishId, UUID branchId);

    boolean isDishAvailableInBranch(UUID dishId, UUID branchId);

    List<DishPriceDto> getActiveMenuForBranch(UUID tenantId, UUID branchId);

    Optional<DishDto> findDishById(UUID dishId);

    List<ComboDto> getActiveCombosForBranch(UUID tenantId, UUID branchId);

    Optional<ComboDto> findComboById(UUID comboId);

    List<ModifierGroupDto> getModifierGroups(UUID tenantId);

    ModifierGroupDto createModifierGroup(UUID tenantId, CreateModifierGroupRequest request);

    void assignModifierGroupsToDish(UUID tenantId, UUID dishId, List<UUID> groupIds);

    List<ModifierGroupDto> getModifierGroupsForDish(UUID dishId);

    void seedDemoCatalog(UUID tenantId, UUID branchId, String businessTemplate);

    long countDishesByTenant(UUID tenantId, boolean activeOnly);

    Map<UUID, BigDecimal> getCatalogBaseCosts(UUID tenantId, UUID branchId);

    default void deactivateSellableIfActive(UUID tenantId, UUID sellableId) {
        // Implementación opcional según módulo
    }
}
