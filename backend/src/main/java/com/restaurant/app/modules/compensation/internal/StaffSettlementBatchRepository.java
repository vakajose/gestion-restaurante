package com.restaurant.app.modules.compensation.internal;

import com.restaurant.app.modules.compensation.api.SettlementStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface StaffSettlementBatchRepository extends JpaRepository<StaffSettlementBatch, UUID> {

    Optional<StaffSettlementBatch> findByIdAndTenantId(UUID id, UUID tenantId);

    long countByTenantIdAndStaffMemberIdAndStatusIn(
        UUID tenantId,
        UUID staffMemberId,
        Collection<SettlementStatus> statuses
    );

    Optional<StaffSettlementBatch> findFirstByTenantIdAndStaffMemberIdAndStatusInOrderByPeriodToDesc(
        UUID tenantId,
        UUID staffMemberId,
        Collection<SettlementStatus> statuses
    );

    @Query("""
        SELECT b FROM StaffSettlementBatch b
        WHERE b.tenantId = :tenantId
          AND b.staffMemberId = :staffMemberId
          AND b.status IN :statuses
          AND b.periodFrom <= :periodTo
          AND b.periodTo >= :periodFrom
        ORDER BY b.periodTo DESC
        """)
    List<StaffSettlementBatch> findOverlappingBatches(
        @Param("tenantId") UUID tenantId,
        @Param("staffMemberId") UUID staffMemberId,
        @Param("statuses") Collection<SettlementStatus> statuses,
        @Param("periodFrom") LocalDate periodFrom,
        @Param("periodTo") LocalDate periodTo
    );

    @Query("""
        SELECT b FROM StaffSettlementBatch b
        WHERE b.tenantId = :tenantId
          AND (:branchId IS NULL OR b.branchId = :branchId)
          AND (:staffMemberId IS NULL OR b.staffMemberId = :staffMemberId)
          AND (:status IS NULL OR b.status = :status)
          AND (CAST(:fromDate AS LocalDate) IS NULL OR b.periodTo >= :fromDate)
          AND (CAST(:toDate AS LocalDate) IS NULL OR b.periodFrom <= :toDate)
        ORDER BY b.periodTo DESC, b.createdAt DESC
        """)
    List<StaffSettlementBatch> searchBatches(
        @Param("tenantId") UUID tenantId,
        @Param("branchId") UUID branchId,
        @Param("staffMemberId") UUID staffMemberId,
        @Param("status") SettlementStatus status,
        @Param("fromDate") LocalDate fromDate,
        @Param("toDate") LocalDate toDate
    );
}
