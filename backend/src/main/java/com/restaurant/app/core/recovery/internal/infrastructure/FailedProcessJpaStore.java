package com.restaurant.app.core.recovery.internal.infrastructure;

import com.restaurant.app.core.recovery.internal.application.RecoverableProcessStore;
import com.restaurant.app.core.recovery.internal.domain.ProcessStatus;
import com.restaurant.app.core.recovery.internal.domain.RecoverableProcess;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
class FailedProcessJpaStore implements RecoverableProcessStore {

    private final FailedProcessRepository repository;

    FailedProcessJpaStore(FailedProcessRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<RecoverableProcess> find(String process, UUID tenantId, UUID referenceId) {
        return repository.findByTenantIdAndReferenceIdAndProcess(tenantId, referenceId, process)
            .map(FailedProcessEntity::toDomain);
    }

    @Override
    public Optional<RecoverableProcess> findById(UUID id) {
        return repository.findById(id).map(FailedProcessEntity::toDomain);
    }

    @Override
    public List<RecoverableProcess> findDue(Instant now) {
        return repository
            .findTop100ByStatusAndNextAttemptAtLessThanEqualOrderByNextAttemptAtAsc(ProcessStatus.RETRYING, now).stream()
            .map(FailedProcessEntity::toDomain)
            .toList();
    }

    @Override
    public RecoverableProcess add(RecoverableProcess process) {
        return repository.saveAndFlush(new FailedProcessEntity(process)).toDomain();
    }

    @Override
    @Transactional
    public boolean replace(RecoverableProcess current, RecoverableProcess next) {
        return repository.replace(
            current.id(), current.status(), current.retries(), current.nextAttemptAt(),
            next.status(), next.retries(), next.attemptStartedAt(), next.nextAttemptAt(),
            FailedProcessEntity.truncate(next.lastError(), 500), next.resolvedAt()
        ) == 1;
    }

    @Override
    @Transactional
    public void resolve(String process, UUID tenantId, UUID referenceId, Instant now) {
        repository.resolve(process, tenantId, referenceId, now);
    }
}
