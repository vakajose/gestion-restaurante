package com.restaurant.app.modules.staff.internal;

import com.restaurant.app.modules.staff.api.EngagementType;
import com.restaurant.app.modules.staff.api.StaffCategory;
import com.restaurant.app.modules.staff.api.StaffStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface StaffMemberRepository extends JpaRepository<StaffMember, UUID> {

    Optional<StaffMember> findByIdAndTenantId(UUID id, UUID tenantId);

    Optional<StaffMember> findByIdAndTenantIdAndDeletedAtIsNull(UUID id, UUID tenantId);

    List<StaffMember> findByTenantIdAndIdInAndDeletedAtIsNull(UUID tenantId, Collection<UUID> ids);

    List<StaffMember> findByTenantIdAndDeletedAtIsNotNullOrderByDeletedAtDesc(UUID tenantId);

    @Query("""
        SELECT s FROM StaffMember s
        WHERE s.tenantId = :tenantId
          AND s.deletedAt IS NULL
          AND (:branchId IS NULL OR s.branchId IS NULL OR s.branchId = :branchId)
          AND (:status IS NULL OR s.status = :status)
          AND (:category IS NULL OR s.staffCategory = :category)
          AND (:engagementType IS NULL OR s.engagementType = :engagementType)
        ORDER BY s.fullName ASC
        """)
    List<StaffMember> searchStaff(
        @Param("tenantId") UUID tenantId,
        @Param("branchId") UUID branchId,
        @Param("status") StaffStatus status,
        @Param("category") StaffCategory category,
        @Param("engagementType") EngagementType engagementType
    );

    @Query("""
        SELECT COUNT(s) > 0 FROM StaffMember s
        WHERE s.tenantId = :tenantId
          AND s.deletedAt IS NULL
          AND UPPER(TRIM(s.documentNumber)) = UPPER(TRIM(:documentNumber))
          AND (:excludeId IS NULL OR s.id <> :excludeId)
        """)
    boolean existsActiveByDocumentNumber(
        @Param("tenantId") UUID tenantId,
        @Param("documentNumber") String documentNumber,
        @Param("excludeId") UUID excludeId
    );

    @Query("""
        SELECT COUNT(s) > 0 FROM StaffMember s
        WHERE s.tenantId = :tenantId
          AND s.deletedAt IS NULL
          AND s.userId = :userId
          AND (:excludeId IS NULL OR s.id <> :excludeId)
        """)
    boolean existsActiveByUserId(
        @Param("tenantId") UUID tenantId,
        @Param("userId") UUID userId,
        @Param("excludeId") UUID excludeId
    );
}
