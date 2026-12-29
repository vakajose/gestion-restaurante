package com.restaurant.app.modules.inventory.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

interface KardexMovementRepository extends JpaRepository<KardexMovement, UUID> {

    List<KardexMovement> findByTenantIdAndBranchIdOrderByMovementDateDesc(UUID tenantId, UUID branchId);

    List<KardexMovement> findByTenantIdAndBranchIdAndInventoryItemIdOrderByMovementDateDesc(UUID tenantId, UUID branchId, UUID inventoryItemId);

    List<KardexMovement> findByTenantIdAndBranchIdAndMovementDateGreaterThanEqualAndMovementDateLessThanOrderByMovementDateDesc(
        UUID tenantId,
        UUID branchId,
        Instant fromInclusive,
        Instant toExclusive
    );

    List<KardexMovement> findByTenantIdAndMovementDateGreaterThanEqualAndMovementDateLessThanOrderByMovementDateDesc(
        UUID tenantId,
        Instant fromInclusive,
        Instant toExclusive
    );

    boolean existsByTenantIdAndBranchIdAndInventoryItemId(UUID tenantId, UUID branchId, UUID inventoryItemId);

    boolean existsByTenantIdAndInventoryItemId(UUID tenantId, UUID inventoryItemId);

    List<KardexMovement> findByTenantIdAndBranchIdAndReferenceIdAndInventoryItemIdAndLotIdIsNotNullOrderByMovementDateDesc(
        UUID tenantId,
        UUID branchId,
        UUID referenceId,
        UUID inventoryItemId
    );
}
