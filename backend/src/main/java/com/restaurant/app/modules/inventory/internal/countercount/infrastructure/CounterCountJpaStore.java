package com.restaurant.app.modules.inventory.internal.countercount.infrastructure;

import com.restaurant.app.modules.inventory.internal.countercount.application.CounterCountStore;
import com.restaurant.app.modules.inventory.internal.countercount.domain.CounterCount;
import com.restaurant.app.modules.inventory.internal.countercount.domain.CounterCountStatus;
import com.restaurant.app.modules.inventory.internal.countercount.domain.CounterLine;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
class CounterCountJpaStore implements CounterCountStore {

    private final CounterCountRepository repository;

    CounterCountJpaStore(CounterCountRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<CounterCount> findByShift(UUID tenantId, UUID shiftId) {
        return repository.findByTenantIdAndShiftId(tenantId, shiftId).map(CounterCountEntity::toDomain);
    }

    @Override
    public List<CounterCount> findByShifts(UUID tenantId, Collection<UUID> shiftIds) {
        return toDomain(repository.findByTenantIdAndShiftIdIn(tenantId, shiftIds));
    }

    @Override
    public Optional<CounterCount> latestConfirmed(UUID tenantId, UUID warehouseId) {
        return repository
            .findFirstByTenantIdAndWarehouseIdAndConfirmedAtNotNullOrderByConfirmedAtDesc(tenantId, warehouseId)
            .map(CounterCountEntity::toDomain);
    }

    @Override
    public List<CounterCount> followingOf(UUID tenantId, UUID warehouseId, Instant confirmedAt) {
        return toDomain(repository.findFollowing(tenantId, warehouseId, confirmedAt));
    }

    @Override
    public Set<UUID> settledAfter(UUID tenantId, UUID warehouseId, Instant confirmedAt) {
        return repository
            .findByTenantIdAndWarehouseIdAndStatusAndConfirmedAtAfter(
                tenantId, warehouseId, CounterCountStatus.SETTLED, confirmedAt)
            .stream()
            .flatMap(count -> count.toDomain().lines().stream())
            .map(CounterLine::itemId)
            .collect(Collectors.toSet());
    }

    @Override
    public CounterCount save(CounterCount count) {
        CounterCountEntity entity = count.id() == null
            ? new CounterCountEntity()
            : repository.findById(count.id()).orElseThrow();
        entity.copyFrom(count.snapshot());
        return repository.save(entity).toDomain();
    }

    private static List<CounterCount> toDomain(List<CounterCountEntity> entities) {
        return entities.stream().map(CounterCountEntity::toDomain).toList();
    }
}
