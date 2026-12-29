package com.restaurant.app.modules.catalog.internal;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface DailyMenuRepository extends JpaRepository<DailyMenu, UUID> {

    Optional<DailyMenu> findByIdAndTenantId(UUID id, UUID tenantId);

    @Query("SELECT m FROM DailyMenu m WHERE m.tenantId = :tenantId AND (:branchId IS NULL OR m.branchId IS NULL OR m.branchId = :branchId) AND (:templateOnly IS NULL OR :templateOnly = FALSE OR m.isTemplate = TRUE) AND m.isActive = TRUE AND m.deletedAt IS NULL ORDER BY m.isFullCatalog DESC, m.name ASC")
    List<DailyMenu> findMenus(
        @Param("tenantId") UUID tenantId,
        @Param("branchId") UUID branchId,
        @Param("templateOnly") Boolean templateOnly
    );

    @Query("SELECT m FROM DailyMenu m WHERE m.tenantId = :tenantId AND (:branchId IS NULL OR m.branchId IS NULL OR m.branchId = :branchId) AND (:templateOnly IS NULL OR :templateOnly = FALSE OR m.isTemplate = TRUE) AND m.deletedAt IS NULL ORDER BY m.isFullCatalog DESC, m.name ASC")
    List<DailyMenu> findAllNonDeletedMenus(
        @Param("tenantId") UUID tenantId,
        @Param("branchId") UUID branchId,
        @Param("templateOnly") Boolean templateOnly
    );

    @Query("SELECT m FROM DailyMenu m WHERE m.tenantId = :tenantId AND m.branchId = :branchId AND m.isFullCatalog = TRUE AND m.isActive = TRUE AND m.deletedAt IS NULL ORDER BY m.createdAt ASC")
    List<DailyMenu> findFullCatalogMenusForBranch(@Param("tenantId") UUID tenantId, @Param("branchId") UUID branchId);

    @Query("SELECT m FROM DailyMenu m WHERE m.tenantId = :tenantId AND m.branchId IS NULL AND m.isFullCatalog = TRUE AND m.isActive = TRUE AND m.deletedAt IS NULL ORDER BY m.createdAt ASC")
    List<DailyMenu> findFullCatalogMenusForTenant(@Param("tenantId") UUID tenantId);

    @Query("SELECT m FROM DailyMenu m WHERE m.tenantId = :tenantId AND m.isFullCatalog = TRUE AND m.isActive = TRUE AND m.deletedAt IS NULL")
    List<DailyMenu> findAllFullCatalogMenusByTenant(@Param("tenantId") UUID tenantId);

    @Query("SELECT m FROM DailyMenu m WHERE m.tenantId = :tenantId AND m.branchId = :branchId AND UPPER(m.defaultDayOfWeek) = UPPER(:dayOfWeek) AND m.isActive = TRUE AND m.deletedAt IS NULL")
    List<DailyMenu> findBranchDefaultMenusByDay(
        @Param("tenantId") UUID tenantId,
        @Param("branchId") UUID branchId,
        @Param("dayOfWeek") String dayOfWeek
    );

    @Query("SELECT m FROM DailyMenu m WHERE m.tenantId = :tenantId AND m.branchId IS NULL AND UPPER(m.defaultDayOfWeek) = UPPER(:dayOfWeek) AND m.isActive = TRUE AND m.deletedAt IS NULL")
    List<DailyMenu> findTenantDefaultMenusByDay(
        @Param("tenantId") UUID tenantId,
        @Param("dayOfWeek") String dayOfWeek
    );

    @Query("SELECT m FROM DailyMenu m WHERE m.tenantId = :tenantId AND m.deletedAt IS NULL")
    List<DailyMenu> findByTenantIdAndDeletedAtIsNull(@Param("tenantId") UUID tenantId);

    List<DailyMenu> findByTenantIdAndDeletedAtIsNotNullOrderByDeletedAtDesc(UUID tenantId);
}
