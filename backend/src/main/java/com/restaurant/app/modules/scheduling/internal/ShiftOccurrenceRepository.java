package com.restaurant.app.modules.scheduling.internal;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface ShiftOccurrenceRepository extends JpaRepository<ShiftOccurrence, UUID> {

    Optional<ShiftOccurrence> findByIdAndTenantId(UUID id, UUID tenantId);

    Optional<ShiftOccurrence> findByTemplateIdAndShiftDate(UUID templateId, LocalDate shiftDate);

    @Query("""
        SELECT o FROM ShiftOccurrence o
        WHERE o.tenantId = :tenantId
          AND (:branchId IS NULL OR o.branchId = :branchId)
          AND o.shiftDate >= :fromDate
          AND o.shiftDate <= :toDate
        ORDER BY o.shiftDate ASC, o.startTime ASC
        """)
    List<ShiftOccurrence> findInRange(
        @Param("tenantId") UUID tenantId,
        @Param("branchId") UUID branchId,
        @Param("fromDate") LocalDate fromDate,
        @Param("toDate") LocalDate toDate
    );
}
