package com.restaurant.app.modules.inventory.internal;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

interface InventoryCountSessionRepository extends JpaRepository<InventoryCountSession, UUID> {

    Optional<InventoryCountSession> findByIdAndTenantId(UUID id, UUID tenantId);

    Page<InventoryCountSession> findByTenantIdAndBranchIdOrderByCreatedAtDesc(
        UUID tenantId,
        UUID branchId,
        Pageable pageable
    );

    long countByTenantIdAndBranchId(UUID tenantId, UUID branchId);

    boolean existsByTenantIdAndBranchIdAndSessionCode(UUID tenantId, UUID branchId, String sessionCode);

    /** Vale la fecha en que se creó el conteo: es cuando se comparó con el sistema. */
    @Query("""
        SELECT new com.restaurant.app.modules.inventory.internal.InventoryStockHistory$ItemMoment(
            line.inventoryItemId, MAX(s.createdAt))
        FROM InventoryCountSession s JOIN InventoryCountLine line ON line.sessionId = s.id
        WHERE s.tenantId = :tenantId AND s.branchId = :branchId AND line.inventoryItemId IN :itemIds
          AND s.status = com.restaurant.app.modules.inventory.api.InventoryCountStatus.APPLIED
          AND s.createdAt > :since
        GROUP BY line.inventoryItemId
        """)
    List<InventoryStockHistory.ItemMoment> findLastAppliedCounts(
        @Param("tenantId") UUID tenantId,
        @Param("branchId") UUID branchId,
        @Param("itemIds") Set<UUID> itemIds,
        @Param("since") Instant since
    );
}
