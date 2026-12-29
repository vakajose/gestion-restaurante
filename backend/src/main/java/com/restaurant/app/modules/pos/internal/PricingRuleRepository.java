package com.restaurant.app.modules.pos.internal;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface PricingRuleRepository extends JpaRepository<PricingRule, UUID> {

    List<PricingRule> findByTenantIdAndDeletedAtIsNullOrderByCreatedAtDesc(UUID tenantId);

    Optional<PricingRule> findByIdAndTenantId(UUID id, UUID tenantId);

    Optional<PricingRule> findByIdAndTenantIdAndDeletedAtIsNull(UUID id, UUID tenantId);

    List<PricingRule> findByTenantIdAndDeletedAtIsNotNullOrderByDeletedAtDesc(UUID tenantId);

    @Query("""
        SELECT r FROM PricingRule r
        WHERE r.tenantId = :tenantId
          AND r.deletedAt IS NULL
          AND r.isActive = true
          AND (r.branchId IS NULL OR r.branchId = :branchId)
        ORDER BY r.createdAt DESC
    """)
    List<PricingRule> findActiveRulesForBranch(
        @Param("tenantId") UUID tenantId,
        @Param("branchId") UUID branchId
    );

    @Query("""
        SELECT r FROM PricingRule r
        WHERE r.tenantId = :tenantId
          AND r.deletedAt IS NULL
          AND (:branchId IS NULL OR r.branchId IS NULL OR r.branchId = :branchId)
        ORDER BY r.createdAt DESC
    """)
    List<PricingRule> findByTenantIdAndOptionalBranchId(
        @Param("tenantId") UUID tenantId,
        @Param("branchId") UUID branchId
    );
}
