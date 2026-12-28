package com.restaurant.app.modules.subscriptions.internal;

import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface AttendanceLogRepository extends JpaRepository<AttendanceLog, UUID>, JpaSpecificationExecutor<AttendanceLog> {

    Optional<AttendanceLog> findByTenantIdAndClientEventId(UUID tenantId, UUID clientEventId);

    List<AttendanceLog> findTop50ByTenantIdAndBranchIdOrderByCheckedInAtDesc(UUID tenantId, UUID branchId);

    default Page<AttendanceLog> searchLogs(
        UUID tenantId,
        UUID branchId,
        UUID customerId,
        Instant fromInstant,
        Pageable pageable
    ) {
        Specification<AttendanceLog> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("tenantId"), tenantId));
            if (branchId != null) {
                predicates.add(cb.equal(root.get("branchId"), branchId));
            }
            if (customerId != null) {
                predicates.add(cb.equal(root.get("customerId"), customerId));
            }
            if (fromInstant != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("checkedInAt"), fromInstant));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        Pageable sorted = pageable.getSort().isSorted()
            ? pageable
            : PageRequest.of(
                pageable.getPageNumber(),
                pageable.getPageSize(),
                Sort.by(Sort.Direction.DESC, "checkedInAt")
            );
        return findAll(spec, sorted);
    }

    default List<AttendanceLog> searchAnalyticsRange(
        UUID tenantId,
        UUID branchId,
        Instant fromInstant,
        Instant toExclusiveInstant
    ) {
        Specification<AttendanceLog> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("tenantId"), tenantId));
            if (branchId != null) {
                predicates.add(cb.equal(root.get("branchId"), branchId));
            }
            if (fromInstant != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("checkedInAt"), fromInstant));
            }
            if (toExclusiveInstant != null) {
                predicates.add(cb.lessThan(root.get("checkedInAt"), toExclusiveInstant));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        return findAll(spec, Sort.by(Sort.Direction.DESC, "checkedInAt"));
    }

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

    @Query("""
        SELECT new com.restaurant.app.modules.subscriptions.internal.GrantedAttendanceProjection(
            l.id,
            l.customerId,
            l.subscriptionId,
            l.checkedInAt,
            l.decision,
            s.planId,
            p.name,
            p.planMode,
            s.startDate,
            s.endDate,
            s.paidAmount,
            s.initialSessions,
            p.durationDays
        )
        FROM AttendanceLog l
        LEFT JOIN CustomerSubscription s ON s.id = l.subscriptionId AND s.tenantId = l.tenantId
        LEFT JOIN MemberSubscriptionPlan p ON p.id = s.planId AND p.tenantId = l.tenantId
        WHERE l.tenantId = :tenantId
          AND (:branchId IS NULL OR l.branchId = :branchId)
          AND l.decision IN (
            com.restaurant.app.modules.subscriptions.api.AccessDecision.GRANTED,
            com.restaurant.app.modules.subscriptions.api.AccessDecision.GRANTED_GRACE,
            com.restaurant.app.modules.subscriptions.api.AccessDecision.OFFLINE_OPTIMISTIC
          )
          AND l.checkedInAt >= :fromUtc
          AND l.checkedInAt < :toExclusiveUtc
        ORDER BY l.checkedInAt ASC
        """)
    List<GrantedAttendanceProjection> findGrantedWithSubscriptionMeta(
        @Param("tenantId") UUID tenantId,
        @Param("branchId") UUID branchId,
        @Param("fromUtc") Instant fromUtc,
        @Param("toExclusiveUtc") Instant toExclusiveUtc
    );
}
