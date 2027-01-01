package com.restaurant.app.modules.finance.internal.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface CashShiftRepository extends JpaRepository<CashShiftEntity, UUID>, JpaSpecificationExecutor<CashShiftEntity> {

    List<CashShiftEntity> findByTenantIdAndBranchIdAndStatusInOrderByOpenedAtDesc(
        UUID tenantId, UUID branchId, Collection<String> statuses
    );

    Optional<CashShiftEntity> findByIdAndTenantId(UUID id, UUID tenantId);

    List<CashShiftEntity> findByTenantIdAndBranchIdOrderByOpenedAtDesc(UUID tenantId, UUID branchId);

    List<CashShiftEntity> findByTenantIdOrderByOpenedAtDesc(UUID tenantId);

    List<CashShiftEntity> findByTenantIdAndBranchIdAndServiceSessionIdInOrderByOpenedAtDesc(
        UUID tenantId,
        UUID branchId,
        Collection<UUID> serviceSessionIds
    );

    List<CashShiftEntity> findByTenantIdAndServiceSessionIdOrderByOpenedAtDesc(UUID tenantId, UUID serviceSessionId);

    boolean existsByTenantIdAndOpenedByAndStatusIn(UUID tenantId, UUID openedBy, Collection<String> statuses);

    Optional<CashShiftEntity> findFirstByTenantIdAndBranchIdAndOpenedByAndCounterIdIsNotNullOrderByOpenedAtDesc(
        UUID tenantId, UUID branchId, UUID openedBy);
}
