package com.restaurant.app.modules.catalog.internal;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface DishRepository extends JpaRepository<Dish, UUID> {

    List<Dish> findByTenantIdOrderByNameAsc(UUID tenantId);

    List<Dish> findByTenantId(UUID tenantId);

    Optional<Dish> findByIdAndTenantId(UUID id, UUID tenantId);

    Optional<Dish> findFirstByTenantIdAndCodeIgnoreCase(UUID tenantId, String code);

    boolean existsByTenantIdAndBranchIdAndCode(UUID tenantId, UUID branchId, String code);

    boolean existsByTenantIdAndBranchIdIsNullAndCode(UUID tenantId, String code);

    @Query("SELECT d FROM Dish d WHERE d.tenantId = :tenantId AND (d.branchId IS NULL OR d.branchId = :branchId) AND d.isActive = true ORDER BY d.name ASC")
    List<Dish> findActiveDishesForBranch(@Param("tenantId") UUID tenantId, @Param("branchId") UUID branchId);

    @Query("SELECT d FROM Dish d WHERE d.tenantId = :tenantId AND (d.branchId IS NULL OR d.branchId = :branchId) ORDER BY d.name ASC")
    List<Dish> findAllDishesForBranch(@Param("tenantId") UUID tenantId, @Param("branchId") UUID branchId);

    @Query("SELECT d.code FROM Dish d WHERE d.tenantId = :tenantId AND d.code LIKE :prefixPattern")
    List<String> findCodesByTenantAndPrefixPattern(@Param("tenantId") UUID tenantId, @Param("prefixPattern") String prefixPattern);

    long countByTenantId(UUID tenantId);

    long countByTenantIdAndIsActiveTrue(UUID tenantId);

    boolean existsByTenantIdAndCategoryId(UUID tenantId, UUID categoryId);
}
