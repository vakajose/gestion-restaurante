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
import java.util.Set;
import java.util.UUID;

interface BranchStockRepository extends JpaRepository<BranchStock, UUID> {

    Optional<BranchStock> findByTenantIdAndBranchIdAndInventoryItemId(UUID tenantId, UUID branchId, UUID inventoryItemId);

    List<BranchStock> findByTenantIdAndBranchIdAndInventoryItemIdIn(UUID tenantId, UUID branchId, Collection<UUID> inventoryItemIds);

    /** Solo identificadores: cargar la entidad antes de bloquearla dejaría una versión vieja en la sesión. */
    @Query("""
        SELECT bs.inventoryItemId FROM BranchStock bs
        WHERE bs.tenantId = :tenantId
          AND bs.branchId = :branchId
          AND bs.inventoryItemId IN :itemIds
        """)
    Set<UUID> findStockedItemIds(
        @Param("tenantId") UUID tenantId,
        @Param("branchId") UUID branchId,
        @Param("itemIds") Collection<UUID> itemIds
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT bs FROM BranchStock bs
        WHERE bs.tenantId = :tenantId
          AND bs.branchId = :branchId
          AND bs.inventoryItemId IN :itemIds
        ORDER BY bs.inventoryItemId ASC
        """)
    List<BranchStock> findAllForUpdateByTenantIdAndBranchIdAndInventoryItemIdInOrderByInventoryItemIdAsc(
        @Param("tenantId") UUID tenantId,
        @Param("branchId") UUID branchId,
        @Param("itemIds") Collection<UUID> itemIds
    );

    @Query("""
        SELECT COALESCE(SUM(bs.currentQuantity), 0)
        FROM BranchStock bs
        WHERE bs.tenantId = :tenantId
          AND bs.inventoryItemId = :itemId
        """)
    BigDecimal sumQuantityByTenantIdAndInventoryItemId(
        @Param("tenantId") UUID tenantId,
        @Param("itemId") UUID itemId
    );

    List<BranchStock> findByTenantIdAndInventoryItemId(UUID tenantId, UUID inventoryItemId);

    List<BranchStock> findByTenantIdAndBranchId(UUID tenantId, UUID branchId);

    List<BranchStock> findByTenantId(UUID tenantId);

    @Query("""
        SELECT COUNT(bs),
               COUNT(DISTINCT bs.inventoryItemId),
               COALESCE(SUM(bs.currentQuantity), 0),
               COALESCE(SUM(bs.currentQuantity * bs.averageUnitCost), 0)
        FROM BranchStock bs
        WHERE bs.tenantId = :tenantId
        """)
    List<Object[]> aggregateTenantStockMetrics(@Param("tenantId") UUID tenantId);
}
