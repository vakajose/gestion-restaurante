package com.restaurant.app.modules.finance.internal.infrastructure;

import com.restaurant.app.modules.finance.internal.application.ShiftAuthorizationStore;
import com.restaurant.app.modules.finance.internal.domain.AuthorizationStatus;
import com.restaurant.app.modules.finance.internal.domain.ShiftAuthorization;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
class ShiftAuthorizationJpaStore implements ShiftAuthorizationStore {

    private final ShiftAuthorizationRepository repository;

    ShiftAuthorizationJpaStore(ShiftAuthorizationRepository repository) {
        this.repository = repository;
    }

    @Override
    public ShiftAuthorization save(ShiftAuthorization authorization) {
        ShiftAuthorizationEntity entity = authorization.id() == null
            ? new ShiftAuthorizationEntity(authorization.request())
            : repository.findById(authorization.id()).orElseThrow();
        entity.copyDecision(authorization.status(), authorization.decision());
        return repository.save(entity).toDomain();
    }

    @Override
    public Optional<ShiftAuthorization> find(UUID tenantId, UUID id) {
        return repository.findByTenantIdAndId(tenantId, id).map(ShiftAuthorizationEntity::toDomain);
    }

    @Override
    public Optional<ShiftAuthorization> findPendingFor(UUID tenantId, String type, UUID referenceId) {
        return repository.findFirstByTenantIdAndRequestTypeAndReferenceIdAndStatus(
            tenantId, type, referenceId, AuthorizationStatus.PENDING.name()
        ).map(ShiftAuthorizationEntity::toDomain);
    }

    @Override
    public List<ShiftAuthorization> listByShift(UUID tenantId, UUID cashShiftId, AuthorizationStatus status) {
        return toDomain(repository.findByTenantIdAndCashShiftIdAndStatus(tenantId, cashShiftId, status.name()));
    }

    @Override
    public List<ShiftAuthorization> listByShiftAndType(UUID tenantId, UUID cashShiftId, String type) {
        return toDomain(repository.findByTenantIdAndCashShiftIdAndRequestTypeOrderByCreatedAtDesc(tenantId, cashShiftId, type));
    }

    @Override
    public List<ShiftAuthorization> list(UUID tenantId, UUID branchId, String status) {
        if (branchId != null) {
            return toDomain(status != null
                ? repository.findByTenantIdAndBranchIdAndStatusOrderByCreatedAtDesc(tenantId, branchId, status)
                : repository.findByTenantIdAndBranchIdOrderByCreatedAtDesc(tenantId, branchId));
        }
        return toDomain(status != null
            ? repository.findByTenantIdAndStatusOrderByCreatedAtDesc(tenantId, status)
            : repository.findByTenantIdOrderByCreatedAtDesc(tenantId));
    }

    private static List<ShiftAuthorization> toDomain(List<ShiftAuthorizationEntity> entities) {
        return entities.stream().map(ShiftAuthorizationEntity::toDomain).toList();
    }
}
