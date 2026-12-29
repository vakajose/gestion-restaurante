package com.restaurant.app.modules.inventory.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface InventoryCategoryRepository extends JpaRepository<InventoryCategory, UUID> {

    List<InventoryCategory> findByTenantIdAndDeletedAtIsNullOrderBySortOrderAscNameAsc(UUID tenantId);

    Optional<InventoryCategory> findByIdAndTenantId(UUID id, UUID tenantId);

    Optional<InventoryCategory> findByTenantIdAndCodeIgnoreCaseAndDeletedAtIsNull(UUID tenantId, String code);

    boolean existsByTenantIdAndCodeIgnoreCaseAndDeletedAtIsNull(UUID tenantId, String code);

    boolean existsByTenantIdAndCodeIgnoreCaseAndDeletedAtIsNullAndIdNot(UUID tenantId, String code, UUID id);

    List<InventoryCategory> findByTenantIdAndMaterializedPathStartingWithAndDeletedAtIsNull(UUID tenantId, String pathPrefix);

    List<InventoryCategory> findByTenantIdAndParentIdAndDeletedAtIsNull(UUID tenantId, UUID parentId);

    List<InventoryCategory> findByTenantIdAndDeletedAtIsNotNullOrderByDeletedAtDesc(UUID tenantId);
}
