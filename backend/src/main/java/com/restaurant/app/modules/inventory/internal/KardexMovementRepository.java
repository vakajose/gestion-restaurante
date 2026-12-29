package com.restaurant.app.modules.inventory.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

interface KardexMovementRepository extends JpaRepository<KardexMovement, UUID> {

    List<KardexMovement> findByTenantIdAndBranchIdOrderByMovementDateDesc(UUID tenantId, UUID branchId);

    List<KardexMovement> findByTenantIdAndBranchIdAndIngredientIdOrderByMovementDateDesc(UUID tenantId, UUID branchId, UUID ingredientId);

    List<KardexMovement> findByTenantIdAndBranchIdAndDishIdOrderByMovementDateDesc(UUID tenantId, UUID branchId, UUID dishId);

    List<KardexMovement> findByTenantIdAndBranchIdAndInventoryItemIdOrderByMovementDateDesc(UUID tenantId, UUID branchId, UUID inventoryItemId);

    boolean existsByTenantIdAndBranchIdAndIngredientId(UUID tenantId, UUID branchId, UUID ingredientId);

    boolean existsByTenantIdAndBranchIdAndInventoryItemId(UUID tenantId, UUID branchId, UUID inventoryItemId);

    boolean existsByTenantIdAndInventoryItemId(UUID tenantId, UUID inventoryItemId);

    List<KardexMovement> findByTenantIdAndBranchIdAndReferenceIdAndInventoryItemIdAndLotIdIsNotNullOrderByMovementDateDesc(
        UUID tenantId,
        UUID branchId,
        UUID referenceId,
        UUID inventoryItemId
    );
}
