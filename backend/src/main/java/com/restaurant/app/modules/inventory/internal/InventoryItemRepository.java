package com.restaurant.app.modules.inventory.internal;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface InventoryItemRepository extends JpaRepository<InventoryItem, UUID>, JpaSpecificationExecutor<InventoryItem> {

    Optional<InventoryItem> findByIdAndTenantId(UUID id, UUID tenantId);

    Optional<InventoryItem> findByTenantIdAndCodeIgnoreCase(UUID tenantId, String code);

    boolean existsByTenantIdAndCodeIgnoreCase(UUID tenantId, String code);

    boolean existsByTenantIdAndCodeIgnoreCaseAndIdNot(UUID tenantId, String code, UUID id);

    boolean existsByTenantIdAndBarcodeIgnoreCaseAndDeletedAtIsNull(UUID tenantId, String barcode);

    boolean existsByTenantIdAndBarcodeIgnoreCaseAndDeletedAtIsNullAndIdNot(UUID tenantId, String barcode, UUID id);

    long countByTenantIdAndDeletedAtIsNull(UUID tenantId);

    List<InventoryItem> findByTenantIdAndDeletedAtIsNull(UUID tenantId);

    List<InventoryItem> findByTenantIdAndCategoryIdAndDeletedAtIsNull(UUID tenantId, UUID categoryId);

    boolean existsByTenantIdAndCategoryIdAndDeletedAtIsNull(UUID tenantId, UUID categoryId);

    List<InventoryItem> findByTenantIdAndIdIn(UUID tenantId, Collection<UUID> ids);

    @Query("SELECT i.code FROM InventoryItem i WHERE i.tenantId = :tenantId AND UPPER(i.code) LIKE UPPER(:prefixPattern)")
    List<String> findCodesByTenantIdAndPrefixPattern(@Param("tenantId") UUID tenantId, @Param("prefixPattern") String prefixPattern);

    List<InventoryItem> findByTenantIdAndDeletedAtIsNotNullOrderByDeletedAtDesc(UUID tenantId);
}
