package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.inventory.api.ConsumptionResolverPort;
import com.restaurant.app.core.lifecycle.api.LifecycleAction;
import com.restaurant.app.core.lifecycle.api.LifecycleDependencyContributor;
import com.restaurant.app.core.lifecycle.api.LifecycleEntityType;
import com.restaurant.app.core.lifecycle.api.LifecycleExecutionRequest;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactAccumulator;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.company.api.BranchDto;
import com.restaurant.app.modules.company.api.BranchPublicApi;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
class InventoryLifecycleContributor implements LifecycleDependencyContributor {

    private final BranchStockRepository branchStockRepository;
    private final InventoryItemRepository inventoryItemRepository;
    private final ObjectProvider<BranchPublicApi> branchPublicApiProvider;
    private final ObjectProvider<ConsumptionResolverPort> consumptionResolverProvider;

    InventoryLifecycleContributor(
        BranchStockRepository branchStockRepository,
        InventoryItemRepository inventoryItemRepository,
        ObjectProvider<BranchPublicApi> branchPublicApiProvider,
        ObjectProvider<ConsumptionResolverPort> consumptionResolverProvider
    ) {
        this.branchStockRepository = branchStockRepository;
        this.inventoryItemRepository = inventoryItemRepository;
        this.branchPublicApiProvider = branchPublicApiProvider;
        this.consumptionResolverProvider = consumptionResolverProvider;
    }

    @Override
    public void contributeImpact(
        UUID tenantId,
        LifecycleEntityType entityType,
        UUID entityId,
        LifecycleAction action,
        LifecycleImpactAccumulator accumulator
    ) {
        if (tenantId == null || entityId == null) {
            return;
        }
        if (entityType == LifecycleEntityType.DISH) {
            contributeForDish(tenantId, entityId, accumulator);
        } else if (entityType == LifecycleEntityType.BRANCH && action == LifecycleAction.DISABLE) {
            contributeForBranch(tenantId, entityId, accumulator);
        }
    }

    private void contributeForBranch(UUID tenantId, UUID branchId, LifecycleImpactAccumulator accumulator) {
        List<BranchStock> stocks = branchStockRepository.findByTenantIdAndBranchId(tenantId, branchId).stream()
            .filter(bs -> bs.getCurrentQuantity() != null && bs.getCurrentQuantity().compareTo(BigDecimal.ZERO) > 0)
            .toList();
        long products = stocks.stream().map(BranchStock::getInventoryItemId).distinct().count();
        if (products > 0) {
            accumulator.addWarning(
                "La sucursal mantiene stock físico remanente en " + products + " registro(s) de inventario."
            );
        }
    }

    private void contributeForDish(UUID tenantId, UUID dishId, LifecycleImpactAccumulator accumulator) {
        UUID invItemId = accumulator.getAttribute("inventoryItemId", UUID.class);
        Optional<InventoryItem> itemOpt = Optional.empty();
        if (invItemId != null) {
            itemOpt = inventoryItemRepository.findByIdAndTenantId(invItemId, tenantId).filter(i -> !i.isDeleted());
        }
        if (itemOpt.isEmpty()) {
            String dishCode = accumulator.getAttribute("dishCode", String.class);
            if (dishCode != null && !dishCode.isBlank()) {
                itemOpt = inventoryItemRepository.findByTenantIdAndCodeIgnoreCase(tenantId, dishCode.trim())
                    .filter(i -> !i.isDeleted());
            }
        }
        itemOpt.ifPresent(item -> {
            accumulator.markLinkedInventory(item.getName() + " (" + item.getCode() + ")");
            List<BranchStock> invStocks = branchStockRepository.findByTenantIdAndInventoryItemId(tenantId, item.getId());
            appendPositiveStockWarnings(tenantId, invStocks, accumulator);
        });
    }

    @Override
    public void applyResolution(
        UUID tenantId,
        LifecycleEntityType entityType,
        UUID entityId,
        LifecycleAction action,
        LifecycleExecutionRequest request
    ) {
        if (tenantId == null || entityId == null || request == null || !Boolean.TRUE.equals(request.applyToLinkedInventory())) {
            return;
        }
        if (entityType != LifecycleEntityType.DISH) {
            return;
        }
        ConsumptionResolverPort resolver = consumptionResolverProvider != null
            ? consumptionResolverProvider.getIfAvailable()
            : null;
        if (resolver == null) {
            return;
        }

        Optional<InventoryItem> targetOpt = resolver.findLinkedInventoryItemId(tenantId, entityId)
            .flatMap(invId -> inventoryItemRepository.findByIdAndTenantId(invId, tenantId));
        if (targetOpt.isEmpty()) {
            targetOpt = resolver.findSellableCode(entityId)
                .flatMap(code -> inventoryItemRepository.findByTenantIdAndCodeIgnoreCase(tenantId, code.trim()));
        }

        targetOpt.filter(i -> !i.isDeleted()).ifPresent(item -> {
            if (action == LifecycleAction.DELETE) {
                item.markDeleted(TenantContextHolder.getUserId());
            } else {
                item.setActive(false);
            }
            inventoryItemRepository.save(item);
        });
    }

    private void appendPositiveStockWarnings(
        UUID tenantId,
        List<BranchStock> stocks,
        LifecycleImpactAccumulator accumulator
    ) {
        if (stocks == null || stocks.isEmpty()) {
            return;
        }
        List<BranchStock> positive = stocks.stream()
            .filter(s -> s.getCurrentQuantity() != null && s.getCurrentQuantity().compareTo(BigDecimal.ZERO) > 0)
            .toList();
        if (positive.isEmpty()) {
            return;
        }
        Map<UUID, String> branchNames = resolveBranchNames(tenantId);
        for (BranchStock bs : positive) {
            String branchName = branchNames.getOrDefault(bs.getBranchId(), "Sucursal");
            accumulator.addWarning(
                "Stock actual en almacén de " + branchName + ": " + bs.getCurrentQuantity().stripTrailingZeros().toPlainString() + " unidades."
            );
        }
    }

    private Map<UUID, String> resolveBranchNames(UUID tenantId) {
        BranchPublicApi branchApi = branchPublicApiProvider != null ? branchPublicApiProvider.getIfAvailable() : null;
        if (branchApi == null) {
            return Map.of();
        }
        return branchApi.getBranchesByTenant(tenantId).stream()
            .collect(Collectors.toMap(BranchDto::id, BranchDto::name, (a, b) -> a));
    }
}
