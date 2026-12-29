package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.audit.api.AuditCategory;
import com.restaurant.app.core.audit.api.AuditSeverity;
import com.restaurant.app.core.audit.api.TenantAuditEvent;
import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.common.exception.ResourceConflictException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.core.lifecycle.api.ArchivedEntityDto;
import com.restaurant.app.core.lifecycle.api.LifecycleAction;
import com.restaurant.app.core.lifecycle.api.LifecycleEntityType;
import com.restaurant.app.core.lifecycle.api.LifecycleExecutionRequest;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactAccumulator;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactDto;
import com.restaurant.app.core.lifecycle.api.LifecycleResolutionOptionDto;
import com.restaurant.app.core.lifecycle.api.LifecycleResolutionStrategy;
import com.restaurant.app.modules.inventory.api.InventoryCategoryDto;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
@Transactional
class InventoryCategoryLifecycleService {

    private final InventoryCategoryRepository categoryRepository;
    private final InventoryItemRepository itemRepository;
    private final InventoryCategoryService categoryService;
    private final ObjectProvider<ApplicationEventPublisher> eventPublisherProvider;

    InventoryCategoryLifecycleService(
        InventoryCategoryRepository categoryRepository,
        InventoryItemRepository itemRepository,
        InventoryCategoryService categoryService,
        ObjectProvider<ApplicationEventPublisher> eventPublisherProvider
    ) {
        this.categoryRepository = categoryRepository;
        this.itemRepository = itemRepository;
        this.categoryService = categoryService;
        this.eventPublisherProvider = eventPublisherProvider;
    }

    @Transactional(readOnly = true)
    LifecycleImpactDto evaluateImpact(UUID tenantId, UUID categoryId, LifecycleAction action) {
        InventoryCategory category = categoryRepository.findByIdAndTenantId(categoryId, tenantId)
            .filter(c -> !c.isDeleted())
            .orElseThrow(() -> new EntityNotFoundException("Categoría de inventario", categoryId));

        LifecycleImpactAccumulator acc = new LifecycleImpactAccumulator(
            LifecycleEntityType.INVENTORY_CATEGORY,
            category.getId(),
            category.getName() + " (" + category.getCode() + ")",
            action
        );

        List<InventoryCategory> children = categoryRepository.findByTenantIdAndParentIdAndDeletedAtIsNull(tenantId, categoryId);
        for (InventoryCategory child : children) {
            acc.addStrictDependent(
                LifecycleEntityType.INVENTORY_CATEGORY.name(),
                child.getId(),
                child.getName() + " (" + child.getCode() + ")",
                "Subcategoría hija perteneciente a esta categoría.",
                "Reasignar a otra categoría padre antes de continuar."
            );
        }

        List<InventoryItem> items = itemRepository.findByTenantIdAndCategoryIdAndDeletedAtIsNull(tenantId, categoryId);
        for (InventoryItem item : items) {
            acc.addStrictDependent(
                LifecycleEntityType.INVENTORY_ITEM.name(),
                item.getId(),
                item.getName() + " (" + item.getCode() + ")",
                "Artículo clasificado bajo esta categoría.",
                "Reasignar a otra categoría antes de continuar."
            );
        }

        if (acc.hasStrictDependents()) {
            acc.addResolution(new LifecycleResolutionOptionDto(
                LifecycleResolutionStrategy.REASSIGN_TO,
                "Reasignar subcategorías y artículos",
                "Mueve las subcategorías y artículos directos hacia otra categoría activa seleccionada."
            ));
            if (action == LifecycleAction.DISABLE) {
                acc.addResolution(new LifecycleResolutionOptionDto(
                    LifecycleResolutionStrategy.PAUSE_STRICT_DEPENDENTS,
                    "Pausar subcategorías y artículos dependientes",
                    "Desactiva las subcategorías y artículos asociados en cascada."
                ));
            }
        }

        return acc.build();
    }

    void executeDelete(
        UUID tenantId,
        UUID actorId,
        String actorUsername,
        UUID categoryId,
        LifecycleExecutionRequest rawRequest
    ) {
        LifecycleExecutionRequest request = rawRequest != null ? rawRequest : LifecycleExecutionRequest.empty();
        LifecycleImpactDto impact = evaluateImpact(tenantId, categoryId, LifecycleAction.DELETE);
        if (!impact.canProceed()) {
            throw new BusinessRuleException(impact.blockers().getFirst().message());
        }

        InventoryCategory category = categoryRepository.findByIdAndTenantId(categoryId, tenantId)
            .filter(c -> !c.isDeleted())
            .orElseThrow(() -> new EntityNotFoundException("Categoría de inventario", categoryId));

        if (!impact.strictDependents().isEmpty()) {
            if (request.resolution() != LifecycleResolutionStrategy.REASSIGN_TO) {
                throw new BusinessRuleException(
                    "Existen subcategorías o artículos vinculados. Selecciona REASSIGN_TO con una categoría destino."
                );
            }
            reassignDependents(tenantId, category, request.targetCategoryId());
        }

        category.markDeleted(actorId);
        categoryRepository.save(category);
        publishAudit(tenantId, actorId, actorUsername, "INVENTORY_CATEGORY_DELETED", AuditSeverity.WARN, categoryId);
    }

    InventoryCategoryDto updateStatus(
        UUID tenantId,
        UUID actorId,
        String actorUsername,
        UUID categoryId,
        boolean isActive,
        LifecycleExecutionRequest rawRequest
    ) {
        InventoryCategory category = categoryRepository.findByIdAndTenantId(categoryId, tenantId)
            .filter(c -> !c.isDeleted())
            .orElseThrow(() -> new EntityNotFoundException("Categoría de inventario", categoryId));

        if (!isActive) {
            LifecycleExecutionRequest request = rawRequest != null ? rawRequest : LifecycleExecutionRequest.empty();
            LifecycleImpactDto impact = evaluateImpact(tenantId, categoryId, LifecycleAction.DISABLE);
            if (!impact.canProceed()) {
                throw new BusinessRuleException(impact.blockers().getFirst().message());
            }
            if (!impact.strictDependents().isEmpty()) {
                if (request.resolution() == LifecycleResolutionStrategy.REASSIGN_TO) {
                    reassignDependents(tenantId, category, request.targetCategoryId());
                } else if (request.resolution() == LifecycleResolutionStrategy.PAUSE_STRICT_DEPENDENTS) {
                    pauseDescendantsAndItems(tenantId, category);
                } else if (request.resolution() != LifecycleResolutionStrategy.KEEP_DEPENDENTS) {
                    throw new BusinessRuleException(
                        "Existen subcategorías o artículos vinculados. Elige una resolución antes de pausar."
                    );
                }
            }
        }

        category.setActive(isActive);
        InventoryCategory saved = categoryRepository.save(category);
        publishAudit(
            tenantId,
            actorId,
            actorUsername,
            isActive ? "INVENTORY_CATEGORY_ENABLED" : "INVENTORY_CATEGORY_DISABLED",
            AuditSeverity.INFO,
            categoryId
        );
        return categoryService.toDtoSingle(tenantId, saved);
    }

    @Transactional(readOnly = true)
    List<ArchivedEntityDto> listArchived(UUID tenantId, String query) {
        String normalizedQ = query != null ? query.trim().toLowerCase(Locale.ROOT) : "";
        return categoryRepository.findByTenantIdAndDeletedAtIsNotNullOrderByDeletedAtDesc(tenantId).stream()
            .filter(c -> normalizedQ.isEmpty()
                || c.getName().toLowerCase(Locale.ROOT).contains(normalizedQ)
                || c.getCode().toLowerCase(Locale.ROOT).contains(normalizedQ))
            .map(c -> new ArchivedEntityDto(
                LifecycleEntityType.INVENTORY_CATEGORY,
                c.getId(),
                c.getCode(),
                c.getName(),
                null,
                c.getDeletedAt(),
                c.getDeletedBy()
            ))
            .toList();
    }

    InventoryCategoryDto restore(UUID tenantId, UUID actorId, String actorUsername, UUID categoryId) {
        InventoryCategory category = categoryRepository.findByIdAndTenantId(categoryId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Categoría de inventario", categoryId));
        if (!category.isDeleted()) {
            throw new BusinessRuleException("La categoría de inventario no se encuentra archivada.");
        }
        if (categoryRepository.existsByTenantIdAndCodeIgnoreCaseAndDeletedAtIsNullAndIdNot(
            tenantId, category.getCode(), categoryId)) {
            throw new ResourceConflictException(
                "Ya existe otra categoría activa con el código '" + category.getCode() + "'."
            );
        }
        if (category.getParentId() != null) {
            InventoryCategory parent = categoryRepository.findByIdAndTenantId(category.getParentId(), tenantId)
                .filter(p -> !p.isDeleted())
                .orElseThrow(() -> new ResourceConflictException(
                    "Debe restaurar primero la categoría padre antes de restaurar esta subcategoría."
                ));
            String rebuiltPath = InventoryCategoryPathHelper.buildPath(parent.getMaterializedPath(), category.getId());
            int rebuiltDepth = InventoryCategoryPathHelper.computeDepth(rebuiltPath);
            InventoryCategoryPathHelper.assertValidDepth(rebuiltDepth);
            category.setMaterializedPath(rebuiltPath);
            category.setDepth(rebuiltDepth);
        } else {
            category.setMaterializedPath("/" + category.getId() + "/");
            category.setDepth(0);
        }

        category.restorePaused();
        InventoryCategory saved = categoryRepository.save(category);
        publishAudit(tenantId, actorId, actorUsername, "INVENTORY_CATEGORY_RESTORED", AuditSeverity.INFO, categoryId);
        return categoryService.toDtoSingle(tenantId, saved);
    }

    private void reassignDependents(UUID tenantId, InventoryCategory sourceCategory, UUID targetCategoryId) {
        if (targetCategoryId == null) {
            throw new ValidationException("Debe indicar la categoría destino (targetCategoryId) para reasignar");
        }
        if (sourceCategory.getId().equals(targetCategoryId)) {
            throw new ValidationException("La categoría destino no puede ser la misma categoría a eliminar");
        }
        InventoryCategory target = categoryRepository.findByIdAndTenantId(targetCategoryId, tenantId)
            .filter(c -> !c.isDeleted())
            .orElseThrow(() -> new EntityNotFoundException("Categoría destino", targetCategoryId));
        if (target.getMaterializedPath().startsWith(sourceCategory.getMaterializedPath())) {
            throw new BusinessRuleException("La categoría destino no puede ser descendiente de la categoría origen");
        }

        List<InventoryCategory> children = categoryRepository
            .findByTenantIdAndParentIdAndDeletedAtIsNull(tenantId, sourceCategory.getId());
        for (InventoryCategory child : children) {
            categoryService.moveSubtree(tenantId, child, target.getId());
            categoryRepository.save(child);
        }

        List<InventoryItem> items = itemRepository
            .findByTenantIdAndCategoryIdAndDeletedAtIsNull(tenantId, sourceCategory.getId());
        for (InventoryItem item : items) {
            item.setCategoryId(target.getId());
            itemRepository.save(item);
        }
    }

    private void pauseDescendantsAndItems(UUID tenantId, InventoryCategory root) {
        List<InventoryCategory> subtree = categoryRepository
            .findByTenantIdAndMaterializedPathStartingWithAndDeletedAtIsNull(tenantId, root.getMaterializedPath());
        for (InventoryCategory node : subtree) {
            if (!node.getId().equals(root.getId())) {
                node.setActive(false);
                categoryRepository.save(node);
            }
            List<InventoryItem> items = itemRepository
                .findByTenantIdAndCategoryIdAndDeletedAtIsNull(tenantId, node.getId());
            for (InventoryItem item : items) {
                item.setActive(false);
                itemRepository.save(item);
            }
        }
    }

    private void publishAudit(
        UUID tenantId,
        UUID actorId,
        String actorUsername,
        String action,
        AuditSeverity severity,
        UUID categoryId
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
            LifecycleEntityType.INVENTORY_CATEGORY.name(),
            categoryId != null ? categoryId.toString() : null,
            Map.of(),
            null,
            null
        ));
    }
}
