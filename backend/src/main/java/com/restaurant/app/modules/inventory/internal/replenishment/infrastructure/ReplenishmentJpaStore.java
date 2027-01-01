package com.restaurant.app.modules.inventory.internal.replenishment.infrastructure;

import com.restaurant.app.modules.inventory.internal.replenishment.application.ReplenishmentStore;
import com.restaurant.app.modules.inventory.internal.replenishment.domain.ReplenishmentRun;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
class ReplenishmentJpaStore implements ReplenishmentStore {

    private final ReplenishmentItemRepository items;
    private final ReplenishmentRunRepository runs;

    ReplenishmentJpaStore(ReplenishmentItemRepository items, ReplenishmentRunRepository runs) {
        this.items = items;
        this.runs = runs;
    }

    @Override
    public Map<UUID, BigDecimal> targetsOf(UUID tenantId, UUID counterId) {
        Map<UUID, BigDecimal> targets = new LinkedHashMap<>();
        items.findByTenantIdAndWarehouseId(tenantId, counterId)
            .forEach(item -> targets.put(item.getInventoryItemId(), item.getTargetQuantity()));
        return targets;
    }

    @Override
    public void replaceTargets(UUID tenantId, UUID branchId, UUID counterId, Map<UUID, BigDecimal> targets) {
        Map<UUID, ReplenishmentItemEntity> existing = new HashMap<>();
        items.findByTenantIdAndWarehouseId(tenantId, counterId)
            .forEach(item -> existing.put(item.getInventoryItemId(), item));
        targets.forEach((itemId, quantity) -> {
            ReplenishmentItemEntity item = existing.remove(itemId);
            if (item == null) {
                item = new ReplenishmentItemEntity(tenantId, branchId, counterId, itemId);
            }
            item.completeUpTo(quantity);
            items.save(item);
        });
        items.deleteAll(existing.values());
    }

    @Override
    public Optional<ReplenishmentRun> runOf(UUID tenantId, UUID serviceSessionId) {
        return runs.findByServiceSessionIdAndTenantId(serviceSessionId, tenantId)
            .map(ReplenishmentRunEntity::toDomain);
    }

    @Override
    public void save(ReplenishmentRun run) {
        runs.save(ReplenishmentRunEntity.of(run));
    }
}
