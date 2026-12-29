package com.restaurant.app.modules.inventory.internal;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface InventoryLotRepository extends JpaRepository<InventoryLot, UUID> {

    Optional<InventoryLot> findByIdAndTenantId(UUID id, UUID tenantId);

    Optional<InventoryLot> findByTenantIdAndBranchIdAndInventoryItemIdAndLotCodeIgnoreCase(
        UUID tenantId,
        UUID branchId,
        UUID inventoryItemId,
        String lotCode
    );

    List<InventoryLot> findByTenantIdAndBranchIdAndInventoryItemIdAndCurrentQuantityGreaterThanOrderByCreatedAtAsc(
        UUID tenantId,
        UUID branchId,
        UUID inventoryItemId,
        BigDecimal minQuantity
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT l FROM InventoryLot l
        WHERE l.tenantId = :tenantId
          AND l.branchId = :branchId
          AND l.inventoryItemId = :itemId
          AND l.currentQuantity > 0
        ORDER BY l.receivedDate ASC, l.createdAt ASC
        """)
    List<InventoryLot> findActiveLotsForUpdate(
        @Param("tenantId") UUID tenantId,
        @Param("branchId") UUID branchId,
        @Param("itemId") UUID itemId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT l FROM InventoryLot l
        WHERE l.tenantId = :tenantId
          AND l.branchId = :branchId
          AND l.inventoryItemId = :itemId
          AND UPPER(l.lotCode) = UPPER(:lotCode)
        """)
    Optional<InventoryLot> findByTenantIdAndBranchIdAndInventoryItemIdAndLotCodeIgnoreCaseForUpdate(
        @Param("tenantId") UUID tenantId,
        @Param("branchId") UUID branchId,
        @Param("itemId") UUID itemId,
        @Param("lotCode") String lotCode
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT l FROM InventoryLot l
        WHERE l.tenantId = :tenantId
          AND l.id = :lotId
        """)
    Optional<InventoryLot> findByIdAndTenantIdForUpdate(
        @Param("tenantId") UUID tenantId,
        @Param("lotId") UUID lotId
    );

    List<InventoryLot> findByTenantIdAndBranchIdOrderByExpirationDateAscCreatedAtAsc(UUID tenantId, UUID branchId);

    List<InventoryLot> findByTenantIdAndBranchIdAndInventoryItemIdIn(
        UUID tenantId,
        UUID branchId,
        Collection<UUID> itemIds
    );

    List<InventoryLot> findByTenantIdAndBranchIdAndInventoryItemIdInAndCurrentQuantityGreaterThan(
        UUID tenantId,
        UUID branchId,
        Collection<UUID> itemIds,
        BigDecimal minQuantity
    );
}
