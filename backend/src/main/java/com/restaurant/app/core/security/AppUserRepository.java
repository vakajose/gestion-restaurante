package com.restaurant.app.core.security;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface AppUserRepository extends JpaRepository<AppUser, UUID> {

    List<AppUser> findByTenantId(UUID tenantId);

    Optional<AppUser> findByTenantIdAndId(UUID tenantId, UUID id);

    boolean existsByTenantIdAndUsername(UUID tenantId, String username);

    boolean existsByTenantIdAndEmail(UUID tenantId, String email);

    Optional<AppUser> findByUsername(String username);

    Optional<AppUser> findByEmail(String email);

    Optional<AppUser> findByTenantIdAndUsername(UUID tenantId, String username);

    Optional<AppUser> findByTenantIdAndEmail(UUID tenantId, String email);

    @Query("SELECT u FROM AppUser u WHERE u.deletedAt IS NULL AND (u.username = :login OR (u.email IS NOT NULL AND LOWER(u.email) = LOWER(:login)))")
    Optional<AppUser> findByUsernameOrEmail(@Param("login") String login);

    @Query("SELECT u FROM AppUser u WHERE u.deletedAt IS NULL AND (u.tenantId = :tenantId) AND (u.username = :login OR (u.email IS NOT NULL AND LOWER(u.email) = LOWER(:login)))")
    Optional<AppUser> findByTenantIdAndUsernameOrEmail(@Param("tenantId") UUID tenantId, @Param("login") String login);

    @Query("SELECT u FROM AppUser u WHERE u.tenantId = :tenantId AND u.deletedAt IS NULL AND u.isActive = true AND u.email IS NOT NULL AND LOWER(u.email) = LOWER(:email)")
    Optional<AppUser> findActiveByTenantIdAndEmail(@Param("tenantId") UUID tenantId, @Param("email") String email);

    @Query("SELECT u FROM AppUser u WHERE u.deletedAt IS NULL AND u.isActive = true AND u.email IS NOT NULL AND LOWER(u.email) = LOWER(:email) ORDER BY u.createdAt ASC")
    List<AppUser> findActiveByEmail(@Param("email") String email);

    boolean existsByTenantIdAndRoleIgnoreCaseAndIsActiveTrue(UUID tenantId, String role);

    long countByTenantId(UUID tenantId);

    long countByTenantIdAndIsActiveTrue(UUID tenantId);

    List<AppUser> findByTenantIdAndDeletedAtIsNull(UUID tenantId);

    Optional<AppUser> findByTenantIdAndIdAndDeletedAtIsNull(UUID tenantId, UUID id);

    boolean existsByTenantIdAndUsernameAndDeletedAtIsNull(UUID tenantId, String username);

    boolean existsByTenantIdAndEmailIgnoreCaseAndDeletedAtIsNull(UUID tenantId, String email);

    Optional<AppUser> findByTenantIdAndUsernameAndDeletedAtIsNull(UUID tenantId, String username);

    long countByTenantIdAndDeletedAtIsNull(UUID tenantId);

    long countByTenantIdAndIsActiveTrueAndDeletedAtIsNull(UUID tenantId);

    long countByTenantIdAndRoleIgnoreCaseAndIsActiveTrueAndDeletedAtIsNull(UUID tenantId, String role);

    List<AppUser> findByTenantIdAndRoleIgnoreCaseAndDeletedAtIsNull(UUID tenantId, String role);

    List<AppUser> findByTenantIdAndRoleIdAndDeletedAtIsNull(UUID tenantId, UUID roleId);

    List<AppUser> findByTenantIdAndDeletedAtIsNotNullOrderByDeletedAtDesc(UUID tenantId);

    Optional<AppUser> findByTenantIdAndIdAndDeletedAtIsNotNull(UUID tenantId, UUID id);

    @Query("SELECT MIN(u.lastLoginAt) FROM AppUser u WHERE u.tenantId = :tenantId AND u.lastLoginAt IS NOT NULL")
    Instant findFirstLoginAtByTenantId(@Param("tenantId") UUID tenantId);

    @Query("SELECT u.tenantId, MIN(u.lastLoginAt) FROM AppUser u WHERE u.lastLoginAt IS NOT NULL GROUP BY u.tenantId")
    List<Object[]> findFirstLoginAtGroupedByTenant();
}
