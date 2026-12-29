package com.restaurant.app.modules.finance.internal;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface CashShiftRepository extends JpaRepository<CashShift, UUID>, JpaSpecificationExecutor<CashShift> {

    Optional<CashShift> findFirstByTenantIdAndBranchIdAndStatusOrderByOpenedAtDesc(UUID tenantId, UUID branchId, String status);

    Optional<CashShift> findFirstByTenantIdAndBranchIdAndOpenedByAndStatusOrderByOpenedAtDesc(UUID tenantId, UUID branchId, UUID openedBy, String status);

    Optional<CashShift> findByTenantIdAndBranchIdAndStatus(UUID tenantId, UUID branchId, String status);

    Optional<CashShift> findByTenantIdAndBranchIdAndOpenedByAndStatus(UUID tenantId, UUID branchId, UUID openedBy, String status);

    List<CashShift> findByTenantIdAndBranchIdAndStatusOrderByOpenedAtDesc(UUID tenantId, UUID branchId, String status);

    Optional<CashShift> findByIdAndTenantId(UUID id, UUID tenantId);

    List<CashShift> findByTenantIdAndBranchIdOrderByOpenedAtDesc(UUID tenantId, UUID branchId);

    List<CashShift> findByTenantIdOrderByOpenedAtDesc(UUID tenantId);

    List<CashShift> findByTenantIdAndBranchIdAndServiceSessionIdInOrderByOpenedAtDesc(
        UUID tenantId,
        UUID branchId,
        Collection<UUID> serviceSessionIds
    );

    List<CashShift> findByTenantIdAndServiceSessionIdOrderByOpenedAtDesc(UUID tenantId, UUID serviceSessionId);

    boolean existsByTenantIdAndServiceSessionIdAndStatus(UUID tenantId, UUID serviceSessionId, String status);

    boolean existsByTenantIdAndOpenedByAndStatus(UUID tenantId, UUID openedBy, String status);
}
