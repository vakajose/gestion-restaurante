package com.restaurant.app.core.recovery.internal.infrastructure;

import com.restaurant.app.core.recovery.api.FailedProcessDto;
import com.restaurant.app.core.recovery.api.FailedProcessFilter;
import com.restaurant.app.core.recovery.api.FailedProcessQueryApi;
import com.restaurant.app.core.recovery.internal.application.RecoveryService;
import com.restaurant.app.core.recovery.internal.domain.ProcessStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Component
class FailedProcessQueries implements FailedProcessQueryApi {

    private static final Set<ProcessStatus> UNRESOLVED = Set.of(ProcessStatus.RETRYING, ProcessStatus.NEEDS_ATTENTION);

    private final FailedProcessRepository repository;
    private final RecoveryService recoveryService;

    FailedProcessQueries(FailedProcessRepository repository, RecoveryService recoveryService) {
        this.repository = repository;
        this.recoveryService = recoveryService;
    }

    @Override
    public Page<FailedProcessDto> list(FailedProcessFilter filter, int page, int size) {
        PageRequest request = PageRequest.of(
            Math.max(0, page), Math.clamp(size, 1, 100), Sort.by(Sort.Direction.DESC, "occurredAt", "id"));
        return repository.search(
            filter.status() != null ? Set.of(ProcessStatus.valueOf(filter.status().name())) : UNRESOLVED,
            filter.tenantId() == null, filter.tenantId(),
            filter.branchId() == null, filter.branchId(),
            filter.processes().isEmpty(), filter.processes(),
            request
        ).map(FailedProcessEntity::toDto);
    }

    @Override
    public List<FailedProcessDto> unresolvedOf(UUID tenantId, Set<String> processes, Collection<UUID> referenceIds) {
        return referenceIds.isEmpty()
            ? List.of()
            : repository
                .findByTenantIdAndProcessInAndReferenceIdInAndStatusInOrderByOccurredAtDesc(
                    tenantId, processes, referenceIds, UNRESOLVED)
                .stream()
                .map(FailedProcessEntity::toDto)
                .toList();
    }

    @Override
    public FailedProcessDto retry(UUID id) {
        recoveryService.retryNow(id, Instant.now());
        return repository.findById(id).orElseThrow().toDto();
    }
}
