package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.modules.inventory.internal.replenishment.application.ProductDirectory;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
class LedgerProductDirectory implements ProductDirectory {

    private static final List<String> SALES = List.of("SALE_OUT", "SALE_CONSUMPTION");

    private final InventoryItemRepository itemRepository;
    private final KardexMovementRepository movementRepository;

    LedgerProductDirectory(InventoryItemRepository itemRepository, KardexMovementRepository movementRepository) {
        this.itemRepository = itemRepository;
        this.movementRepository = movementRepository;
    }

    @Override
    public List<Product> allOf(UUID tenantId) {
        return itemRepository.findByTenantIdAndDeletedAtIsNull(tenantId).stream()
            .map(item -> new Product(item.getId(), item.getCode(), item.getName(), item.getUnit()))
            .toList();
    }

    @Override
    public Map<UUID, BigDecimal> soldSince(UUID tenantId, UUID branchId, Instant since) {
        return movementRepository.sumByItemSince(tenantId, branchId, SALES, since).stream()
            .collect(Collectors.toMap(row -> (UUID) row[0], row -> ((BigDecimal) row[1]).abs()));
    }
}
