package com.restaurant.app.modules.compensation.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface CompensationPolicyRepository extends JpaRepository<CompensationPolicy, UUID> {

    List<CompensationPolicy> findByTenantIdAndDeletedAtIsNullOrderByActiveDescNameAsc(UUID tenantId);

    List<CompensationPolicy> findByTenantIdAndActiveTrueAndDeletedAtIsNullOrderByNameAsc(UUID tenantId);

    Optional<CompensationPolicy> findByIdAndTenantIdAndDeletedAtIsNull(UUID id, UUID tenantId);

    Optional<CompensationPolicy> findByIdAndTenantId(UUID id, UUID tenantId);
}
