package com.restaurant.app.modules.compensation.internal.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

interface OperatorAttributionRepository extends JpaRepository<OperatorAttributionEntity, UUID> {

    List<OperatorAttributionEntity> findByTenantIdAndAttendanceIdInOrderByAttributedAt(UUID tenantId, Collection<UUID> attendanceIds);

    @Modifying(flushAutomatically = true)
    @Query("DELETE FROM OperatorAttributionEntity a WHERE a.tenantId = :tenantId AND a.attendanceId = :attendanceId")
    void deleteOfVisit(@Param("tenantId") UUID tenantId, @Param("attendanceId") UUID attendanceId);
}
