package com.restaurant.app.modules.company.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

interface TenantProgramOverrideRepository extends JpaRepository<TenantProgramOverride, TenantProgramOverride.Pk> {

    List<TenantProgramOverride> findByTenantId(UUID tenantId);

    void deleteByTenantId(UUID tenantId);
}
