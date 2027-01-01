package com.restaurant.app.modules.finance.internal.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
interface ShiftAuthorizationRepository extends JpaRepository<ShiftAuthorizationEntity, UUID> {

    Optional<ShiftAuthorizationEntity> findByTenantIdAndId(UUID tenantId, UUID id);

    List<ShiftAuthorizationEntity> findByTenantIdAndBranchIdOrderByCreatedAtDesc(UUID tenantId, UUID branchId);

    List<ShiftAuthorizationEntity> findByTenantIdAndBranchIdAndStatusOrderByCreatedAtDesc(UUID tenantId, UUID branchId, String status);

    List<ShiftAuthorizationEntity> findByTenantIdAndCashShiftIdAndStatus(UUID tenantId, UUID cashShiftId, String status);

    List<ShiftAuthorizationEntity> findByTenantIdAndCashShiftIdAndRequestTypeOrderByCreatedAtDesc(
        UUID tenantId, UUID cashShiftId, String requestType
    );

    Optional<ShiftAuthorizationEntity> findFirstByTenantIdAndRequestTypeAndReferenceIdAndStatus(
        UUID tenantId, String requestType, UUID referenceId, String status
    );

    List<ShiftAuthorizationEntity> findByTenantIdOrderByCreatedAtDesc(UUID tenantId);

    List<ShiftAuthorizationEntity> findByTenantIdAndStatusOrderByCreatedAtDesc(UUID tenantId, String status);
}
