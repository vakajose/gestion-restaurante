package com.restaurant.app.modules.scheduling.internal;

import com.restaurant.app.modules.scheduling.api.SchedulingStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface DisciplineRepository extends JpaRepository<Discipline, UUID> {

    Optional<Discipline> findByIdAndTenantId(UUID id, UUID tenantId);

    Optional<Discipline> findByIdAndTenantIdAndDeletedAtIsNull(UUID id, UUID tenantId);

    List<Discipline> findByTenantIdAndDeletedAtIsNullOrderByNameAsc(UUID tenantId);

    List<Discipline> findByTenantIdAndDeletedAtIsNotNullOrderByDeletedAtDesc(UUID tenantId);

    @Query("""
        SELECT d FROM Discipline d
        WHERE d.tenantId = :tenantId
          AND d.deletedAt IS NULL
          AND (:branchId IS NULL OR d.branchId IS NULL OR d.branchId = :branchId)
          AND (:status IS NULL OR d.status = :status)
        ORDER BY d.defaultOpen DESC, d.name ASC
        """)
    List<Discipline> searchDisciplines(
        @Param("tenantId") UUID tenantId,
        @Param("branchId") UUID branchId,
        @Param("status") SchedulingStatus status
    );

    @Query("""
        SELECT d FROM Discipline d
        WHERE d.tenantId = :tenantId
          AND d.deletedAt IS NULL
          AND d.defaultOpen = TRUE
          AND ((:branchId IS NULL AND d.branchId IS NULL) OR (:branchId IS NOT NULL AND d.branchId = :branchId))
          AND (:excludeId IS NULL OR d.id <> :excludeId)
        """)
    List<Discipline> findOtherDefaultOpen(
        @Param("tenantId") UUID tenantId,
        @Param("branchId") UUID branchId,
        @Param("excludeId") UUID excludeId
    );
}
