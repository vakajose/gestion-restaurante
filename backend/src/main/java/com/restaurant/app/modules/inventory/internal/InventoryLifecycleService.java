package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.lifecycle.api.LifecycleAction;
import com.restaurant.app.core.lifecycle.api.LifecycleDependencyContributor;
import com.restaurant.app.core.lifecycle.api.LifecycleEntityType;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactAccumulator;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactDto;
import com.restaurant.app.core.lifecycle.api.LifecycleResolutionOptionDto;
import com.restaurant.app.core.lifecycle.api.LifecycleResolutionStrategy;
import com.restaurant.app.modules.company.api.BranchDto;
import com.restaurant.app.modules.company.api.BranchPublicApi;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
class InventoryLifecycleService {

    private final InventoryItemRepository inventoryItemRepository;
    private final BranchStockRepository branchStockRepository;
    private final ObjectProvider<BranchPublicApi> branchPublicApiProvider;
    private final ObjectProvider<List<LifecycleDependencyContributor>> contributorsProvider;

    InventoryLifecycleService(
        InventoryItemRepository inventoryItemRepository,
        BranchStockRepository branchStockRepository,
        ObjectProvider<BranchPublicApi> branchPublicApiProvider,
        ObjectProvider<List<LifecycleDependencyContributor>> contributorsProvider
    ) {
        this.inventoryItemRepository = inventoryItemRepository;
        this.branchStockRepository = branchStockRepository;
        this.branchPublicApiProvider = branchPublicApiProvider;
        this.contributorsProvider = contributorsProvider;
    }

    LifecycleImpactDto evaluateImpact(UUID tenantId, UUID itemId, LifecycleAction action) {
        InventoryItem item = inventoryItemRepository.findByIdAndTenantId(itemId, tenantId)
            .filter(i -> !i.isDeleted())
            .orElseThrow(() -> new EntityNotFoundException("Ítem de inventario", itemId));

        LifecycleImpactAccumulator acc = new LifecycleImpactAccumulator(
            LifecycleEntityType.INVENTORY_ITEM,
            item.getId(),
            item.getName() + " (" + item.getCode() + ")",
            action
        );
        acc.putAttribute("inventoryCode", item.getCode());

        List<BranchStock> stocks = branchStockRepository.findByTenantIdAndInventoryItemId(tenantId, itemId);
        Map<UUID, String> branchNames = resolveBranchNames(tenantId);
        boolean anyPositiveStock = false;
        for (BranchStock bs : stocks) {
            if (bs.getCurrentQuantity() != null && bs.getCurrentQuantity().compareTo(BigDecimal.ZERO) > 0) {
                anyPositiveStock = true;
                String branchName = branchNames.getOrDefault(bs.getBranchId(), "Sucursal");
                acc.addWarning(
                    "Stock actual en " + branchName + ": " + bs.getCurrentQuantity().stripTrailingZeros().toPlainString() + " " + item.getUnit() + "."
                );
            }
        }
        if (!anyPositiveStock && item.getCurrentStock() != null && item.getCurrentStock().compareTo(BigDecimal.ZERO) > 0) {
            acc.addWarning(
                "Stock maestro registrado: " + item.getCurrentStock().stripTrailingZeros().toPlainString() + " " + item.getUnit() + "."
            );
        }

        List<LifecycleDependencyContributor> contributors = contributorsProvider != null
            ? contributorsProvider.getIfAvailable(List::of)
            : List.of();
        for (LifecycleDependencyContributor contributor : contributors) {
            contributor.contributeImpact(tenantId, LifecycleEntityType.INVENTORY_ITEM, itemId, action, acc);
        }

        if (acc.hasStrictDependents()) {
            acc.addResolution(new LifecycleResolutionOptionDto(
                LifecycleResolutionStrategy.PAUSE_STRICT_DEPENDENTS,
                "Pausar vendibles estrictos dependientes",
                "Deshabilita los vendibles elaborados/directos que dependen estrictamente de este artículo."
            ));
        }
        if (acc.hasCompatibleDependents() || acc.hasStrictDependents()) {
            acc.addResolution(new LifecycleResolutionOptionDto(
                LifecycleResolutionStrategy.DETACH_AND_CONTINUE,
                "Desvincular del catálogo y continuar",
                "Mantiene los vendibles pero desvincula este artículo de las materias primas asociadas."
            ));
        }

        return acc.build();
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
