package com.restaurant.app.modules.finance.internal.infrastructure;

import com.restaurant.app.modules.finance.internal.application.RefundStore;
import com.restaurant.app.modules.finance.internal.domain.Refund;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
class RefundJpaStore implements RefundStore {

    private final RefundRecordRepository repository;

    RefundJpaStore(RefundRecordRepository repository) {
        this.repository = repository;
    }

    @Override
    public void save(Refund refund) {
        repository.save(new RefundRecordEntity(refund));
    }

    @Override
    public List<Refund> listByShift(UUID tenantId, UUID shiftId) {
        return repository.findByTenantIdAndShiftIdOrderByCreatedAtDesc(tenantId, shiftId).stream()
            .map(RefundRecordEntity::toDomain)
            .toList();
    }
}
