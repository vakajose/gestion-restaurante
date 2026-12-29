package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.audit.api.AuditCategory;
import com.restaurant.app.core.audit.api.AuditSeverity;
import com.restaurant.app.core.audit.api.TenantAuditEvent;
import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.lifecycle.api.ArchivedEntityDto;
import com.restaurant.app.core.lifecycle.api.LifecycleAction;
import com.restaurant.app.core.lifecycle.api.LifecycleDependencyContributor;
import com.restaurant.app.core.lifecycle.api.LifecycleEntityType;
import com.restaurant.app.core.lifecycle.api.LifecycleExecutionRequest;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactAccumulator;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactDto;
import com.restaurant.app.core.lifecycle.api.LifecycleResolutionOptionDto;
import com.restaurant.app.core.lifecycle.api.LifecycleResolutionStrategy;
import com.restaurant.app.modules.company.api.BranchDto;
import com.restaurant.app.modules.company.api.BranchPublicApi;
import com.restaurant.app.modules.inventory.api.InventoryItemDto;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional
class InventoryLifecycleService {

    private final InventoryItemRepository inventoryItemRepository;
    private final BranchStockRepository branchStockRepository;
    private final InventoryItemService inventoryItemService;
    private final ObjectProvider<BranchPublicApi> branchPublicApiProvider;
    private final ObjectProvider<List<LifecycleDependencyContributor>> contributorsProvider;
    private final ObjectProvider<ApplicationEventPublisher> eventPublisherProvider;

    InventoryLifecycleService(
        InventoryItemRepository inventoryItemRepository,
        BranchStockRepository branchStockRepository,
        InventoryItemService inventoryItemService,
        ObjectProvider<BranchPublicApi> branchPublicApiProvider,
        ObjectProvider<List<LifecycleDependencyContributor>> contributorsProvider,
        ObjectProvider<ApplicationEventPublisher> eventPublisherProvider
    ) {
        this.inventoryItemRepository = inventoryItemRepository;
        this.branchStockRepository = branchStockRepository;
        this.inventoryItemService = inventoryItemService;
        this.branchPublicApiProvider = branchPublicApiProvider;
        this.contributorsProvider = contributorsProvider;
        this.eventPublisherProvider = eventPublisherProvider;
    }

    @Transactional(readOnly = true)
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

    void executeDelete(
        UUID tenantId,
        UUID actorId,
        String actorUsername,
        UUID itemId,
        LifecycleExecutionRequest rawRequest
    ) {
        LifecycleExecutionRequest request = rawRequest != null ? rawRequest : LifecycleExecutionRequest.empty();
        LifecycleImpactDto impact = evaluateImpact(tenantId, itemId, LifecycleAction.DELETE);
        if (!impact.canProceed()) {
            throw new BusinessRuleException(impact.blockers().getFirst().message());
        }

        LifecycleResolutionStrategy resolution = request.resolution();
        if (resolution == null) {
            if (impact.strictDependents().isEmpty()) {
                resolution = LifecycleResolutionStrategy.DETACH_AND_CONTINUE;
            } else {
                throw new BusinessRuleException("Existen vendibles en Catálogo vinculados estrictamente. Elige una resolución antes de eliminar.");
            }
        }

        LifecycleExecutionRequest effectiveRequest = new LifecycleExecutionRequest(
            resolution, request.targetCategoryId(), request.targetIngredientId(), request.applyToLinkedInventory()
        );
        applyContributorResolutions(tenantId, itemId, LifecycleAction.DELETE, effectiveRequest);

        InventoryItem item = inventoryItemRepository.findByIdAndTenantId(itemId, tenantId)
            .filter(i -> !i.isDeleted())
            .orElseThrow(() -> new EntityNotFoundException("Ítem de inventario", itemId));
        item.markDeleted(actorId);
        inventoryItemRepository.save(item);
        publishAudit(tenantId, actorId, actorUsername, "INVENTORY_ITEM_DELETED", AuditSeverity.WARN, itemId);
    }

    InventoryItemDto updateStatus(
        UUID tenantId,
        UUID actorId,
        String actorUsername,
        UUID itemId,
        boolean isActive,
        LifecycleExecutionRequest rawRequest
    ) {
        if (!isActive) {
            LifecycleExecutionRequest request = rawRequest != null ? rawRequest : LifecycleExecutionRequest.empty();
            LifecycleImpactDto impact = evaluateImpact(tenantId, itemId, LifecycleAction.DISABLE);
            if (!impact.canProceed()) {
                throw new BusinessRuleException(impact.blockers().getFirst().message());
            }
            LifecycleResolutionStrategy resolution = request.resolution();
            if (resolution == null) {
                if (impact.strictDependents().isEmpty()) {
                    resolution = LifecycleResolutionStrategy.KEEP_DEPENDENTS;
                } else {
                    throw new BusinessRuleException("Existen vendibles en Catálogo vinculados estrictamente. Elige una resolución antes de pausar.");
                }
            }
            LifecycleExecutionRequest effectiveRequest = new LifecycleExecutionRequest(
                resolution, request.targetCategoryId(), request.targetIngredientId(), request.applyToLinkedInventory()
            );
            applyContributorResolutions(tenantId, itemId, LifecycleAction.DISABLE, effectiveRequest);
        }

        InventoryItem item = inventoryItemRepository.findByIdAndTenantId(itemId, tenantId)
            .filter(i -> !i.isDeleted())
            .orElseThrow(() -> new EntityNotFoundException("Ítem de inventario", itemId));
        item.setActive(isActive);
        InventoryItem saved = inventoryItemRepository.save(item);
        publishAudit(
            tenantId,
            actorId,
            actorUsername,
            isActive ? "INVENTORY_ITEM_ENABLED" : "INVENTORY_ITEM_DISABLED",
            AuditSeverity.INFO,
            itemId
        );
        return inventoryItemService.toDto(saved);
    }

    @Transactional(readOnly = true)
    List<ArchivedEntityDto> listArchived(UUID tenantId, String query) {
        String normalizedQ = query != null ? query.trim().toLowerCase(Locale.ROOT) : "";
        return inventoryItemRepository.findByTenantIdAndDeletedAtIsNotNullOrderByDeletedAtDesc(tenantId).stream()
            .filter(i -> normalizedQ.isEmpty()
                || i.getName().toLowerCase(Locale.ROOT).contains(normalizedQ)
                || i.getCode().toLowerCase(Locale.ROOT).contains(normalizedQ))
            .map(i -> new ArchivedEntityDto(
                LifecycleEntityType.INVENTORY_ITEM,
                i.getId(),
                i.getCode(),
                i.getName(),
                i.getItemType().name(),
                i.getDeletedAt(),
                i.getDeletedBy()
            ))
            .toList();
    }

    InventoryItemDto restore(UUID tenantId, UUID actorId, String actorUsername, UUID itemId) {
        InventoryItem item = inventoryItemRepository.findByIdAndTenantId(itemId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Ítem de inventario", itemId));
        if (!item.isDeleted()) {
            throw new BusinessRuleException("El artículo de inventario no se encuentra archivado.");
        }
        item.restorePaused();
        InventoryItem saved = inventoryItemRepository.save(item);
        publishAudit(tenantId, actorId, actorUsername, "INVENTORY_ITEM_RESTORED", AuditSeverity.INFO, itemId);
        return inventoryItemService.toDto(saved);
    }

    private void applyContributorResolutions(
        UUID tenantId,
        UUID itemId,
        LifecycleAction action,
        LifecycleExecutionRequest request
    ) {
        List<LifecycleDependencyContributor> contributors = contributorsProvider != null
            ? contributorsProvider.getIfAvailable(List::of)
            : List.of();
        for (LifecycleDependencyContributor contributor : contributors) {
            contributor.applyResolution(tenantId, LifecycleEntityType.INVENTORY_ITEM, itemId, action, request);
        }
    }

    private void publishAudit(
        UUID tenantId,
        UUID actorId,
        String actorUsername,
        String action,
        AuditSeverity severity,
        UUID itemId
    ) {
        ApplicationEventPublisher publisher = eventPublisherProvider != null ? eventPublisherProvider.getIfAvailable() : null;
        if (publisher == null) {
            return;
        }
        publisher.publishEvent(TenantAuditEvent.normal(
            tenantId,
            null,
            actorId,
            actorUsername,
            action,
            AuditCategory.INVENTORY,
            severity,
            LifecycleEntityType.INVENTORY_ITEM.name(),
            itemId != null ? itemId.toString() : null,
            Map.of(),
            null,
            null
        ));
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
