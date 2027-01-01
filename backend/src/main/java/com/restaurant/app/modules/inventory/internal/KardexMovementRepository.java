package com.restaurant.app.modules.inventory.internal;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Set;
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

    List<KardexMovement> findByTenantIdAndBranchIdAndReferenceIdAndMovementTypeIn(
        UUID tenantId,
        UUID branchId,
        UUID referenceId,
        Set<String> movementTypes
    );

    /** Los ajustes de un conteo llevan su sesión como referencia; los manuales no llevan ninguna. */
    @Query("""
        SELECT new com.restaurant.app.modules.inventory.internal.InventoryStockHistory$ItemMoment(
            m.inventoryItemId, MAX(m.movementDate))
        FROM KardexMovement m
        WHERE m.tenantId = :tenantId AND m.branchId = :branchId AND m.inventoryItemId IN :itemIds
          AND m.movementType = 'PHYSICAL_COUNT_ADJUSTMENT' AND m.referenceId IS NULL
          AND m.movementDate > :since
        GROUP BY m.inventoryItemId
        """)
    List<InventoryStockHistory.ItemMoment> findLastManualAdjustments(
        @Param("tenantId") UUID tenantId,
        @Param("branchId") UUID branchId,
        @Param("itemIds") Set<UUID> itemIds,
        @Param("since") Instant since
    );

    boolean existsByTenantIdAndReferenceIdAndMovementType(UUID tenantId, UUID referenceId, String movementType);

    /** Turno y autorización de un traslado ya registrado. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
        UPDATE KardexMovement m SET m.cashShiftId = :shiftId, m.authorizationId = :authorizationId
        WHERE m.tenantId = :tenantId AND m.referenceId = :referenceId
        """)
    void linkToShift(
        @Param("tenantId") UUID tenantId,
        @Param("referenceId") UUID referenceId,
        @Param("shiftId") UUID shiftId,
        @Param("authorizationId") UUID authorizationId
    );

    @Modifying(flushAutomatically = true)
    @Query("""
        UPDATE KardexMovement m SET m.automatic = true
        WHERE m.tenantId = :tenantId AND m.referenceId = :referenceId
        """)
    void markAutomatic(@Param("tenantId") UUID tenantId, @Param("referenceId") UUID referenceId);

    @Query("""
        SELECT m.inventoryItemId, SUM(m.quantity) FROM KardexMovement m
        WHERE m.tenantId = :tenantId AND m.branchId = :branchId
          AND m.movementType IN :types AND m.movementDate >= :since
        GROUP BY m.inventoryItemId
        """)
    List<Object[]> sumByItemSince(
        @Param("tenantId") UUID tenantId,
        @Param("branchId") UUID branchId,
        @Param("types") List<String> types,
        @Param("since") Instant since);
}
