package com.restaurant.app.modules.scheduling.internal;

import com.restaurant.app.modules.scheduling.api.SchedulingStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface ScheduleSpaceRepository extends JpaRepository<ScheduleSpace, UUID> {

    Optional<ScheduleSpace> findByIdAndTenantId(UUID id, UUID tenantId);

    Optional<ScheduleSpace> findByIdAndTenantIdAndDeletedAtIsNull(UUID id, UUID tenantId);

    List<ScheduleSpace> findByTenantIdAndDeletedAtIsNullOrderByNameAsc(UUID tenantId);

    List<ScheduleSpace> findByTenantIdAndDeletedAtIsNotNullOrderByDeletedAtDesc(UUID tenantId);

    @Query("""
        SELECT s FROM ScheduleSpace s
        WHERE s.tenantId = :tenantId
          AND s.deletedAt IS NULL
          AND (:branchId IS NULL OR s.branchId = :branchId)
          AND (:status IS NULL OR s.status = :status)
        ORDER BY s.name ASC
        """)
    List<ScheduleSpace> searchSpaces(
        @Param("tenantId") UUID tenantId,
        @Param("branchId") UUID branchId,
        @Param("status") SchedulingStatus status
    );
}
