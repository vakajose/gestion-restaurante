package com.restaurant.app.modules.catalog.internal;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface CategoryRepository extends JpaRepository<Category, UUID> {

    @Query("SELECT c FROM Category c WHERE c.tenantId = :tenantId AND c.deletedAt IS NULL ORDER BY c.sortOrder ASC, c.name ASC")
    List<Category> findByTenantIdOrderBySortOrderAscNameAsc(@Param("tenantId") UUID tenantId);

    Optional<Category> findByIdAndTenantId(UUID id, UUID tenantId);

    @Query("SELECT CASE WHEN COUNT(c) > 0 THEN true ELSE false END FROM Category c WHERE c.id = :id AND c.tenantId = :tenantId AND c.deletedAt IS NULL")
    boolean existsByIdAndTenantId(@Param("id") UUID id, @Param("tenantId") UUID tenantId);

    @Query("SELECT CASE WHEN COUNT(c) > 0 THEN true ELSE false END FROM Category c WHERE c.tenantId = :tenantId AND LOWER(c.name) = LOWER(:name) AND c.deletedAt IS NULL")
    boolean existsByTenantIdAndNameIgnoreCase(@Param("tenantId") UUID tenantId, @Param("name") String name);

    @Query("SELECT CASE WHEN COUNT(c) > 0 THEN true ELSE false END FROM Category c WHERE c.tenantId = :tenantId AND LOWER(c.name) = LOWER(:name) AND c.id <> :id AND c.deletedAt IS NULL")
    boolean existsByTenantIdAndNameIgnoreCaseAndIdNot(@Param("tenantId") UUID tenantId, @Param("name") String name, @Param("id") UUID id);

    @Query("SELECT CASE WHEN COUNT(c) > 0 THEN true ELSE false END FROM Category c WHERE c.tenantId = :tenantId AND LOWER(c.codePrefix) = LOWER(:codePrefix) AND c.deletedAt IS NULL")
    boolean existsByTenantIdAndCodePrefixIgnoreCase(@Param("tenantId") UUID tenantId, @Param("codePrefix") String codePrefix);

    @Query("SELECT CASE WHEN COUNT(c) > 0 THEN true ELSE false END FROM Category c WHERE c.tenantId = :tenantId AND LOWER(c.codePrefix) = LOWER(:codePrefix) AND c.id <> :id AND c.deletedAt IS NULL")
    boolean existsByTenantIdAndCodePrefixIgnoreCaseAndIdNot(@Param("tenantId") UUID tenantId, @Param("codePrefix") String codePrefix, @Param("id") UUID id);

    @Query("SELECT COUNT(c) FROM Category c WHERE c.tenantId = :tenantId AND c.deletedAt IS NULL")
    long countByTenantId(@Param("tenantId") UUID tenantId);

    List<Category> findByTenantIdAndDeletedAtIsNotNullOrderByDeletedAtDesc(UUID tenantId);
}
