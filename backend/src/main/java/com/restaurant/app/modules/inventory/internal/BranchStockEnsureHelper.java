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
import java.util.stream.Collectors;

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

    void ensureRowsExist(UUID tenantId, UUID branchId, Collection<UUID> itemIds) {
        if (tenantId == null || branchId == null || itemIds == null || itemIds.isEmpty()) {
            return;
        }

        Set<UUID> sortedIds = new TreeSet<>(itemIds);
        Set<UUID> existingIds = branchStockRepository
            .findByTenantIdAndBranchIdAndInventoryItemIdIn(tenantId, branchId, sortedIds)
            .stream()
            .map(BranchStock::getInventoryItemId)
            .collect(Collectors.toSet());

        for (UUID itemId : sortedIds) {
            if (existingIds.contains(itemId)) {
                continue;
            }
            ensureSingleRow(tenantId, branchId, itemId);
        }
    }

    private void ensureSingleRow(UUID tenantId, UUID branchId, UUID itemId) {
        try {
            requiresNewTemplate.executeWithoutResult(status -> {
                if (branchStockRepository
                    .findByTenantIdAndBranchIdAndInventoryItemId(tenantId, branchId, itemId)
                    .isEmpty()) {
                    BranchStock created = new BranchStock(
                        tenantId,
                        branchId,
                        null,
                        null,
                        BigDecimal.ZERO,
                        BigDecimal.ZERO
                    );
                    created.setInventoryItemId(itemId);
                    branchStockRepository.saveAndFlush(created);
                }
            });
        } catch (DataIntegrityViolationException ex) {
            // Dos causas posibles:
            // 1) Otro worker concurrente insertó la fila primero (ya visible tras rollback de REQUIRES_NEW)
            // 2) El Tenant/Branch/InventoryItem fue creado en una transacción externa aún no confirmada (ej. test @Transactional)
            if (branchStockRepository
                .findByTenantIdAndBranchIdAndInventoryItemId(tenantId, branchId, itemId)
                .isEmpty()) {
                BranchStock fallback = new BranchStock(
                    tenantId,
                    branchId,
                    null,
                    null,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO
                );
                fallback.setInventoryItemId(itemId);
                branchStockRepository.saveAndFlush(fallback);
            }
        }
    }
}
