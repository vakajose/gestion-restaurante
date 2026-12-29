package com.restaurant.app.modules.compensation.internal;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface StaffPolicyAssignmentRepository extends JpaRepository<StaffPolicyAssignment, UUID> {

    @Query("""
        SELECT a FROM StaffPolicyAssignment a
        WHERE a.tenantId = :tenantId
          AND (:staffMemberId IS NULL OR a.staffMemberId = :staffMemberId)
          AND (:includeHistory = true OR a.effectiveUntil IS NULL)
        ORDER BY a.effectiveFrom DESC, a.createdAt DESC
        """)
    List<StaffPolicyAssignment> findAssignments(
        @Param("tenantId") UUID tenantId,
        @Param("staffMemberId") UUID staffMemberId,
        @Param("includeHistory") boolean includeHistory
    );

    @Query("""
        SELECT a FROM StaffPolicyAssignment a
        WHERE a.tenantId = :tenantId
          AND a.staffMemberId = :staffMemberId
          AND a.effectiveUntil IS NULL
          AND ((:disciplineId IS NULL AND a.disciplineId IS NULL) OR a.disciplineId = :disciplineId)
        """)
    Optional<StaffPolicyAssignment> findOpenAssignment(
        @Param("tenantId") UUID tenantId,
        @Param("staffMemberId") UUID staffMemberId,
        @Param("disciplineId") UUID disciplineId
    );

    Optional<StaffPolicyAssignment> findByIdAndTenantId(UUID id, UUID tenantId);

    long countByTenantIdAndPolicyIdAndEffectiveUntilIsNull(UUID tenantId, UUID policyId);
}
