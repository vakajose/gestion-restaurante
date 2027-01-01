package com.restaurant.app.modules.catalog.internal;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface DishRepository extends JpaRepository<Dish, UUID> {

    @Query("SELECT d FROM Dish d WHERE d.tenantId = :tenantId AND d.deletedAt IS NULL ORDER BY d.sortOrder ASC, d.name ASC")
    List<Dish> findByTenantIdOrderByNameAsc(@Param("tenantId") UUID tenantId);

    @Query("SELECT d FROM Dish d WHERE d.tenantId = :tenantId AND d.deletedAt IS NULL")
    List<Dish> findByTenantId(@Param("tenantId") UUID tenantId);

    Optional<Dish> findByIdAndTenantId(UUID id, UUID tenantId);

    Optional<Dish> findFirstByTenantIdAndCodeIgnoreCase(UUID tenantId, String code);

    boolean existsByTenantIdAndBranchIdAndCode(UUID tenantId, UUID branchId, String code);

    boolean existsByTenantIdAndBranchIdIsNullAndCode(UUID tenantId, String code);

    @Query("SELECT d FROM Dish d WHERE d.tenantId = :tenantId AND (d.branchId IS NULL OR d.branchId = :branchId) AND d.isActive = true AND d.deletedAt IS NULL ORDER BY d.sortOrder ASC, d.name ASC")
    List<Dish> findActiveDishesForBranch(@Param("tenantId") UUID tenantId, @Param("branchId") UUID branchId);

    @Query("SELECT d FROM Dish d WHERE d.tenantId = :tenantId AND (d.branchId IS NULL OR d.branchId = :branchId) AND d.deletedAt IS NULL ORDER BY d.sortOrder ASC, d.name ASC")
    List<Dish> findAllDishesForBranch(@Param("tenantId") UUID tenantId, @Param("branchId") UUID branchId);

    @Query("SELECT d.code FROM Dish d WHERE d.tenantId = :tenantId AND d.code LIKE :prefixPattern")
    List<String> findCodesByTenantAndPrefixPattern(@Param("tenantId") UUID tenantId, @Param("prefixPattern") String prefixPattern);

    @Query("SELECT COUNT(d) FROM Dish d WHERE d.tenantId = :tenantId AND d.deletedAt IS NULL")
    long countByTenantId(@Param("tenantId") UUID tenantId);

    @Query("SELECT COUNT(d) FROM Dish d WHERE d.tenantId = :tenantId AND d.isActive = true AND d.deletedAt IS NULL")
    long countByTenantIdAndIsActiveTrue(@Param("tenantId") UUID tenantId);

    @Query("SELECT CASE WHEN COUNT(d) > 0 THEN true ELSE false END FROM Dish d WHERE d.tenantId = :tenantId AND d.categoryId = :categoryId AND d.deletedAt IS NULL")
    boolean existsByTenantIdAndCategoryId(@Param("tenantId") UUID tenantId, @Param("categoryId") UUID categoryId);

    List<Dish> findByTenantIdAndCategoryIdAndDeletedAtIsNull(UUID tenantId, UUID categoryId);

    List<Dish> findByTenantIdAndInventoryItemIdAndDeletedAtIsNull(UUID tenantId, UUID inventoryItemId);

    List<Dish> findByTenantIdAndDeletedAtIsNotNullOrderByDeletedAtDesc(UUID tenantId);

    /** Hay al menos un producto vigente que descuenta inventario al venderse. */
    @Query("""
        SELECT COUNT(d) > 0 FROM Dish d
        WHERE d.tenantId = :tenantId AND d.deletedAt IS NULL AND (
            d.inventoryStrategy = com.restaurant.app.modules.catalog.api.InventoryStrategy.DISH_AS_INVENTORY_UNIT
                AND d.inventoryItemId IS NOT NULL
            OR d.inventoryStrategy = com.restaurant.app.modules.catalog.api.InventoryStrategy.RECIPE_BOM_STRICT
                AND EXISTS (SELECT 1 FROM DishRecipe r WHERE r.dishId = d.id))
        """)
    boolean existsLinkedToInventory(@Param("tenantId") UUID tenantId);
}
