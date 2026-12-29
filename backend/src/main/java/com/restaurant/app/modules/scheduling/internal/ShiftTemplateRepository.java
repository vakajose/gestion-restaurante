package com.restaurant.app.modules.scheduling.internal;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface ShiftTemplateRepository extends JpaRepository<ShiftTemplate, UUID> {

    Optional<ShiftTemplate> findByIdAndTenantId(UUID id, UUID tenantId);

    Optional<ShiftTemplate> findByIdAndTenantIdAndDeletedAtIsNull(UUID id, UUID tenantId);

    List<ShiftTemplate> findByTenantIdAndDeletedAtIsNotNullOrderByDeletedAtDesc(UUID tenantId);

    List<ShiftTemplate> findByTenantIdAndDisciplineIdAndDeletedAtIsNull(UUID tenantId, UUID disciplineId);

    List<ShiftTemplate> findByTenantIdAndSpaceIdAndDeletedAtIsNull(UUID tenantId, UUID spaceId);

    List<ShiftTemplate> findByTenantIdAndDefaultStaffIdAndDeletedAtIsNull(UUID tenantId, UUID defaultStaffId);

    @Query("""
        SELECT t FROM ShiftTemplate t
        WHERE t.tenantId = :tenantId
          AND t.deletedAt IS NULL
          AND (:branchId IS NULL OR t.branchId = :branchId)
          AND (:activeOnly IS NULL OR t.active = :activeOnly)
        ORDER BY t.startTime ASC, t.title ASC
        """)
    List<ShiftTemplate> searchTemplates(
        @Param("tenantId") UUID tenantId,
        @Param("branchId") UUID branchId,
        @Param("activeOnly") Boolean activeOnly
    );

    @Query("""
        SELECT t FROM ShiftTemplate t
        WHERE t.tenantId = :tenantId
          AND t.deletedAt IS NULL
          AND t.active = TRUE
          AND (:branchId IS NULL OR t.branchId = :branchId)
          AND t.effectiveFrom <= :toDate
          AND (t.effectiveUntil IS NULL OR t.effectiveUntil >= :fromDate)
        ORDER BY t.startTime ASC
        """)
    List<ShiftTemplate> findEffectiveTemplatesInRange(
        @Param("tenantId") UUID tenantId,
        @Param("branchId") UUID branchId,
        @Param("fromDate") LocalDate fromDate,
        @Param("toDate") LocalDate toDate
    );
}
