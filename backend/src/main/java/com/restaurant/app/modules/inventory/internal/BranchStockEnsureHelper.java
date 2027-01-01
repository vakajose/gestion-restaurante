package com.restaurant.app.modules.inventory.internal;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

@Component
class BranchStockEnsureHelper {

    private final BranchStockRepository branchStockRepository;
    private final TransactionTemplate requiresNewTemplate;

    BranchStockEnsureHelper(
        BranchStockRepository branchStockRepository,
        PlatformTransactionManager transactionManager
    ) {
        this.branchStockRepository = branchStockRepository;
        this.requiresNewTemplate = new TransactionTemplate(transactionManager);
        this.requiresNewTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    void ensureRowsExist(UUID tenantId, UUID branchId, UUID warehouseId, Collection<UUID> itemIds) {
        if (tenantId == null || branchId == null || itemIds == null || itemIds.isEmpty()) {
            return;
        }

        Set<UUID> sortedIds = new TreeSet<>(itemIds);
        Set<UUID> existingIds = branchStockRepository.findStockedItemIds(tenantId, branchId, warehouseId, sortedIds);

        for (UUID itemId : sortedIds) {
            if (existingIds.contains(itemId)) {
                continue;
            }
            ensureSingleRow(tenantId, branchId, warehouseId, itemId);
        }
    }

    private void ensureSingleRow(UUID tenantId, UUID branchId, UUID warehouseId, UUID itemId) {
        try {
            requiresNewTemplate.executeWithoutResult(status -> {
                if (branchStockRepository.findStockedItemIds(tenantId, branchId, warehouseId, Set.of(itemId)).isEmpty()) {
                    BranchStock created = new BranchStock(
                        tenantId,
                        branchId,
                        warehouseId,
                        itemId,
                        BigDecimal.ZERO,
                        BigDecimal.ZERO
                    );
                    branchStockRepository.saveAndFlush(created);
                }
            });
        } catch (DataIntegrityViolationException ex) {
            if (branchStockRepository.findStockedItemIds(tenantId, branchId, warehouseId, Set.of(itemId)).isEmpty()) {
                BranchStock fallback = new BranchStock(
                    tenantId,
                    branchId,
                    warehouseId,
                    itemId,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO
                );
                branchStockRepository.saveAndFlush(fallback);
            }
        }
    }
}
