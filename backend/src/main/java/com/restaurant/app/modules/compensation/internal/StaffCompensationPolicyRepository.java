package com.restaurant.app.modules.compensation.internal;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface StaffCompensationPolicyRepository extends JpaRepository<StaffCompensationPolicy, UUID> {

    @Query("""
        SELECT p FROM StaffCompensationPolicy p
        WHERE p.tenantId = :tenantId
          AND p.active = TRUE
          AND (:staffMemberId IS NULL OR p.staffMemberId = :staffMemberId)
        ORDER BY p.staffMemberId ASC, p.disciplineId ASC
        """)
    List<StaffCompensationPolicy> findActivePolicies(
        @Param("tenantId") UUID tenantId,
        @Param("staffMemberId") UUID staffMemberId
    );

    @Query("""
        SELECT p FROM StaffCompensationPolicy p
        WHERE p.tenantId = :tenantId
          AND p.staffMemberId = :staffMemberId
          AND p.active = TRUE
          AND ((:disciplineId IS NULL AND p.disciplineId IS NULL) OR (:disciplineId IS NOT NULL AND p.disciplineId = :disciplineId))
        """)
    Optional<StaffCompensationPolicy> findActiveForStaffAndDiscipline(
        @Param("tenantId") UUID tenantId,
        @Param("staffMemberId") UUID staffMemberId,
        @Param("disciplineId") UUID disciplineId
    );
}
