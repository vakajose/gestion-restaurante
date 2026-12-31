package com.restaurant.app.modules.finance.internal.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface CashShiftRepository extends JpaRepository<CashShiftEntity, UUID>, JpaSpecificationExecutor<CashShiftEntity> {

    Optional<CashShiftEntity> findFirstByTenantIdAndBranchIdAndStatusOrderByOpenedAtDesc(UUID tenantId, UUID branchId, String status);

    Optional<CashShiftEntity> findFirstByTenantIdAndBranchIdAndOpenedByAndStatusOrderByOpenedAtDesc(UUID tenantId, UUID branchId, UUID openedBy, String status);

    Optional<CashShiftEntity> findByTenantIdAndBranchIdAndStatus(UUID tenantId, UUID branchId, String status);

    Optional<CashShiftEntity> findByTenantIdAndBranchIdAndOpenedByAndStatus(UUID tenantId, UUID branchId, UUID openedBy, String status);

    List<CashShiftEntity> findByTenantIdAndBranchIdAndStatusOrderByOpenedAtDesc(UUID tenantId, UUID branchId, String status);

    Optional<CashShiftEntity> findByIdAndTenantId(UUID id, UUID tenantId);

    List<CashShiftEntity> findByTenantIdAndBranchIdOrderByOpenedAtDesc(UUID tenantId, UUID branchId);

    List<CashShiftEntity> findByTenantIdOrderByOpenedAtDesc(UUID tenantId);

    List<CashShiftEntity> findByTenantIdAndBranchIdAndServiceSessionIdInOrderByOpenedAtDesc(
        UUID tenantId,
        UUID branchId,
        Collection<UUID> serviceSessionIds
    );

    List<CashShiftEntity> findByTenantIdAndServiceSessionIdOrderByOpenedAtDesc(UUID tenantId, UUID serviceSessionId);

    boolean existsByTenantIdAndServiceSessionIdAndStatus(UUID tenantId, UUID serviceSessionId, String status);

    boolean existsByTenantIdAndOpenedByAndStatus(UUID tenantId, UUID openedBy, String status);
}
