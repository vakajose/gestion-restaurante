package com.restaurant.app.modules.catalog.internal;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface IngredientRepository extends JpaRepository<Ingredient, UUID> {

    @Query("SELECT i FROM Ingredient i WHERE i.tenantId = :tenantId AND i.deletedAt IS NULL ORDER BY i.name ASC")
    List<Ingredient> findByTenantIdOrderByNameAsc(@Param("tenantId") UUID tenantId);

    Optional<Ingredient> findByIdAndTenantId(UUID id, UUID tenantId);

    @Query("SELECT i FROM Ingredient i WHERE i.tenantId = :tenantId AND i.inventoryItemId = :inventoryItemId AND i.deletedAt IS NULL")
    Optional<Ingredient> findByTenantIdAndInventoryItemId(@Param("tenantId") UUID tenantId, @Param("inventoryItemId") UUID inventoryItemId);

    @Query("SELECT i FROM Ingredient i WHERE i.tenantId = :tenantId AND LOWER(i.name) = LOWER(:name) AND i.deletedAt IS NULL")
    Optional<Ingredient> findByTenantIdAndNameIgnoreCase(@Param("tenantId") UUID tenantId, @Param("name") String name);

    @Query("SELECT CASE WHEN COUNT(i) > 0 THEN true ELSE false END FROM Ingredient i WHERE i.tenantId = :tenantId AND LOWER(i.name) = LOWER(:name) AND i.deletedAt IS NULL")
    boolean existsByTenantIdAndNameIgnoreCase(@Param("tenantId") UUID tenantId, @Param("name") String name);

    List<Ingredient> findByTenantIdAndIdIn(UUID tenantId, Collection<UUID> ids);

    @Query("SELECT COUNT(i) FROM Ingredient i WHERE i.tenantId = :tenantId AND i.deletedAt IS NULL")
    long countByTenantId(@Param("tenantId") UUID tenantId);

    List<Ingredient> findByTenantIdAndDeletedAtIsNotNullOrderByDeletedAtDesc(UUID tenantId);
}
