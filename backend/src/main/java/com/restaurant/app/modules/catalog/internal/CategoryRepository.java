package com.restaurant.app.modules.catalog.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface CategoryRepository extends JpaRepository<Category, UUID> {

    List<Category> findByTenantIdOrderBySortOrderAscNameAsc(UUID tenantId);

    Optional<Category> findByIdAndTenantId(UUID id, UUID tenantId);

    boolean existsByIdAndTenantId(UUID id, UUID tenantId);

    boolean existsByTenantIdAndNameIgnoreCase(UUID tenantId, String name);

    boolean existsByTenantIdAndNameIgnoreCaseAndIdNot(UUID tenantId, String name, UUID id);

    boolean existsByTenantIdAndCodePrefixIgnoreCase(UUID tenantId, String codePrefix);

    boolean existsByTenantIdAndCodePrefixIgnoreCaseAndIdNot(UUID tenantId, String codePrefix, UUID id);

    long countByTenantId(UUID tenantId);
}
