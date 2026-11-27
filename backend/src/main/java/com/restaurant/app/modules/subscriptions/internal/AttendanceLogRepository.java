package com.restaurant.app.modules.subscriptions.internal;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface AttendanceLogRepository extends JpaRepository<AttendanceLog, UUID> {

    Optional<AttendanceLog> findByTenantIdAndClientEventId(UUID tenantId, UUID clientEventId);

    List<AttendanceLog> findTop50ByTenantIdAndBranchIdOrderByCheckedInAtDesc(UUID tenantId, UUID branchId);

    @Query("""
        SELECT l FROM AttendanceLog l
        WHERE l.tenantId = :tenantId
          AND (:branchId IS NULL OR l.branchId = :branchId)
          AND (:customerId IS NULL OR l.customerId = :customerId)
          AND (:fromInstant IS NULL OR l.checkedInAt >= :fromInstant)
        ORDER BY l.checkedInAt DESC
        """)
    Page<AttendanceLog> searchLogs(
        @Param("tenantId") UUID tenantId,
        @Param("branchId") UUID branchId,
        @Param("customerId") UUID customerId,
        @Param("fromInstant") Instant fromInstant,
        Pageable pageable
    );

    List<AttendanceLog> findByTenantIdAndCustomerIdAndCheckedInAtGreaterThanEqualOrderByCheckedInAtDesc(
        UUID tenantId,
        UUID customerId,
        Instant since
    );

    @Query("""
        SELECT COUNT(l) FROM AttendanceLog l
        WHERE l.tenantId = :tenantId
          AND l.branchId = :branchId
          AND l.decision IN (
            com.restaurant.app.modules.subscriptions.api.AccessDecision.GRANTED,
            com.restaurant.app.modules.subscriptions.api.AccessDecision.GRANTED_GRACE,
            com.restaurant.app.modules.subscriptions.api.AccessDecision.OFFLINE_OPTIMISTIC
          )
          AND l.checkedInAt >= :dayStart
        """)
    long countTodayGrantedForBranch(
        @Param("tenantId") UUID tenantId,
        @Param("branchId") UUID branchId,
        @Param("dayStart") Instant dayStart
    );
}
