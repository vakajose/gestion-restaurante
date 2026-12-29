package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.common.exception.ResourceConflictException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.configuration.api.ConfigurationPublicApi;
import com.restaurant.app.modules.configuration.api.SystemParameter;
import com.restaurant.app.modules.inventory.api.CreateInventoryCategoryRequest;
import com.restaurant.app.modules.inventory.api.InventoryCategoryDto;
import com.restaurant.app.modules.inventory.api.UpdateInventoryCategoryRequest;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional
class InventoryCategoryService {

    private final InventoryCategoryRepository categoryRepository;
    private final InventoryCategorySeeder categorySeeder;
    private final ObjectProvider<ConfigurationPublicApi> configurationPublicApiProvider;

    InventoryCategoryService(
        InventoryCategoryRepository categoryRepository,
        InventoryCategorySeeder categorySeeder,
        ObjectProvider<ConfigurationPublicApi> configurationPublicApiProvider
    ) {
        this.categoryRepository = categoryRepository;
        this.categorySeeder = categorySeeder;
        this.configurationPublicApiProvider = configurationPublicApiProvider;
    }

    public List<InventoryCategoryDto> listCategories(UUID tenantId, Boolean activeOnly) {
        categorySeeder.seedDefaultsIfEmpty(tenantId);
        List<InventoryCategory> all = categoryRepository.findByTenantIdAndDeletedAtIsNullOrderBySortOrderAscNameAsc(tenantId);
        Map<UUID, InventoryCategory> byId = new LinkedHashMap<>();
        for (InventoryCategory cat : all) {
            byId.put(cat.getId(), cat);
        }
        int systemDefaultAlertDays = resolveSystemDefaultExpiryAlertDays(tenantId);

        return all.stream()
            .filter(c -> !Boolean.TRUE.equals(activeOnly) || c.isActive())
            .map(c -> toDto(c, byId, systemDefaultAlertDays))
            .toList();
    }

    @Transactional(readOnly = true)
    public InventoryCategoryDto getCategoryById(UUID tenantId, UUID id) {
        InventoryCategory category = categoryRepository.findByIdAndTenantId(id, tenantId)
            .filter(c -> !c.isDeleted())
            .orElseThrow(() -> new EntityNotFoundException("Categoría de inventario", id));
        return toDtoSingle(tenantId, category);
    }

    public InventoryCategoryDto createCategory(UUID tenantId, CreateInventoryCategoryRequest request) {
        if (request == null) {
            throw new ValidationException("Los datos de la categoría son obligatorios");
        }
        categorySeeder.seedDefaultsIfEmpty(tenantId);

        String code = normalizeCode(request.code());
        if (categoryRepository.existsByTenantIdAndCodeIgnoreCaseAndDeletedAtIsNull(tenantId, code)) {
            throw new ResourceConflictException("Ya existe una categoría de inventario con el código '" + code + "'");
        }

        InventoryCategory parent = null;
        if (request.parentId() != null) {
            parent = categoryRepository.findByIdAndTenantId(request.parentId(), tenantId)
                .filter(c -> !c.isDeleted())
                .orElseThrow(() -> new EntityNotFoundException("Categoría padre", request.parentId()));
        }

        UUID id = UUID.randomUUID();
        String path = InventoryCategoryPathHelper.buildPath(parent != null ? parent.getMaterializedPath() : null, id);
        int depth = InventoryCategoryPathHelper.computeDepth(path);
        InventoryCategoryPathHelper.assertValidDepth(depth);

        InventoryCategory category = new InventoryCategory(
            tenantId,
            parent != null ? parent.getId() : null,
            code,
            truncate(request.name().trim(), 120),
            path,
            depth
        );
        category.setId(id);
        category.setSortOrder(request.sortOrder() != null ? request.sortOrder() : 0);
        category.setDefaultItemNature(request.defaultItemNature());
        category.setDefaultTrackLots(request.defaultTrackLots());
        category.setDefaultTrackExpiration(request.defaultTrackExpiration());
        if (request.defaultExpiryAlertDays() != null && request.defaultExpiryAlertDays() < 0) {
            throw new ValidationException("Los días de alerta de vencimiento no pueden ser negativos");
        }
        category.setDefaultExpiryAlertDays(request.defaultExpiryAlertDays());
        category.setSkuPrefix(trimToNull(request.skuPrefix(), 20));
        category.setAccountAssetCode(trimToNull(request.accountAssetCode(), 40));
        category.setAccountCogsCode(trimToNull(request.accountCogsCode(), 40));
        category.setAccountExpenseCode(trimToNull(request.accountExpenseCode(), 40));
        category.setActive(request.isActive() != null ? request.isActive() : true);

        InventoryCategory saved = categoryRepository.save(category);
        return toDtoSingle(tenantId, saved);
    }

    public InventoryCategoryDto updateCategory(UUID tenantId, UUID id, UpdateInventoryCategoryRequest request) {
        if (request == null) {
            throw new ValidationException("Los datos de actualización son obligatorios");
        }
        InventoryCategory category = categoryRepository.findByIdAndTenantId(id, tenantId)
            .filter(c -> !c.isDeleted())
            .orElseThrow(() -> new EntityNotFoundException("Categoría de inventario", id));

        if (request.code() != null && !request.code().isBlank()) {
            String newCode = normalizeCode(request.code());
            if (categoryRepository.existsByTenantIdAndCodeIgnoreCaseAndDeletedAtIsNullAndIdNot(tenantId, newCode, id)) {
                throw new ResourceConflictException("Ya existe una categoría de inventario con el código '" + newCode + "'");
            }
            category.setCode(newCode);
        }

        if (!Objects.equals(category.getParentId(), request.parentId())) {
            moveSubtree(tenantId, category, request.parentId());
        }

        category.setName(truncate(request.name().trim(), 120));
        if (request.sortOrder() != null) {
            category.setSortOrder(request.sortOrder());
        }
        category.setDefaultItemNature(request.defaultItemNature());
        category.setDefaultTrackLots(request.defaultTrackLots());
        category.setDefaultTrackExpiration(request.defaultTrackExpiration());
        if (request.defaultExpiryAlertDays() != null && request.defaultExpiryAlertDays() < 0) {
            throw new ValidationException("Los días de alerta de vencimiento no pueden ser negativos");
        }
        category.setDefaultExpiryAlertDays(request.defaultExpiryAlertDays());
        category.setSkuPrefix(trimToNull(request.skuPrefix(), 20));
        category.setAccountAssetCode(trimToNull(request.accountAssetCode(), 40));
        category.setAccountCogsCode(trimToNull(request.accountCogsCode(), 40));
        category.setAccountExpenseCode(trimToNull(request.accountExpenseCode(), 40));
        if (request.isActive() != null) {
            category.setActive(request.isActive());
        }

        InventoryCategory saved = categoryRepository.save(category);
        return toDtoSingle(tenantId, saved);
    }

    void moveSubtree(UUID tenantId, InventoryCategory category, UUID newParentId) {
        InventoryCategory newParent = null;
        if (newParentId != null) {
            newParent = categoryRepository.findByIdAndTenantId(newParentId, tenantId)
                .filter(c -> !c.isDeleted())
                .orElseThrow(() -> new EntityNotFoundException("Categoría padre", newParentId));
            InventoryCategoryPathHelper.assertNoCycle(
                category.getId(),
                category.getMaterializedPath(),
                newParent.getId(),
                newParent.getMaterializedPath()
            );
        }

        String oldPath = category.getMaterializedPath();
        int oldDepth = category.getDepth();
        String newPath = InventoryCategoryPathHelper.buildPath(
            newParent != null ? newParent.getMaterializedPath() : null,
            category.getId()
        );
        int newDepth = InventoryCategoryPathHelper.computeDepth(newPath);

        List<InventoryCategory> subtree = categoryRepository
            .findByTenantIdAndMaterializedPathStartingWithAndDeletedAtIsNull(tenantId, oldPath);
        int maxRelativeDepth = subtree.stream()
            .mapToInt(node -> Math.max(0, node.getDepth() - oldDepth))
            .max()
            .orElse(0);
        InventoryCategoryPathHelper.assertValidDepth(newDepth + maxRelativeDepth);

        category.setParentId(newParent != null ? newParent.getId() : null);
        category.setMaterializedPath(newPath);
        category.setDepth(newDepth);

        for (InventoryCategory node : subtree) {
            if (node.getId().equals(category.getId())) {
                continue;
            }
            String suffix = node.getMaterializedPath().substring(oldPath.length());
            String updatedDescPath = newPath + suffix;
            node.setMaterializedPath(updatedDescPath);
            node.setDepth(InventoryCategoryPathHelper.computeDepth(updatedDescPath));
            categoryRepository.save(node);
        }
    }

    @Transactional(readOnly = true)
    InventoryCategoryPathHelper.EffectiveCategoryPolicy resolveEffectivePolicy(UUID tenantId, UUID categoryId) {
        if (categoryId == null) {
            return InventoryCategoryPathHelper.resolveEffectivePolicies(
                List.of(),
                resolveSystemDefaultExpiryAlertDays(tenantId)
            );
        }
        List<InventoryCategory> all = categoryRepository.findByTenantIdAndDeletedAtIsNullOrderBySortOrderAscNameAsc(tenantId);
        Map<UUID, InventoryCategory> byId = new LinkedHashMap<>();
        for (InventoryCategory cat : all) {
            byId.put(cat.getId(), cat);
        }
        InventoryCategory target = byId.get(categoryId);
        if (target == null) {
            throw new EntityNotFoundException("Categoría de inventario", categoryId);
        }
        List<InventoryCategory> chain = buildAncestorChainRootToLeaf(target, byId);
        return InventoryCategoryPathHelper.resolveEffectivePolicies(
            chain,
            resolveSystemDefaultExpiryAlertDays(tenantId)
        );
    }

    @Transactional(readOnly = true)
    Set<UUID> resolveSubtreeCategoryIds(UUID tenantId, UUID categoryId) {
        if (categoryId == null) {
            return Set.of();
        }
        InventoryCategory root = categoryRepository.findByIdAndTenantId(categoryId, tenantId)
            .filter(c -> !c.isDeleted())
            .orElseThrow(() -> new EntityNotFoundException("Categoría de inventario", categoryId));

        List<InventoryCategory> subtree = categoryRepository
            .findByTenantIdAndMaterializedPathStartingWithAndDeletedAtIsNull(tenantId, root.getMaterializedPath());
        Set<UUID> ids = new HashSet<>();
        ids.add(root.getId());
        for (InventoryCategory node : subtree) {
            ids.add(node.getId());
        }
        return ids;
    }

    InventoryCategoryDto toDtoSingle(UUID tenantId, InventoryCategory category) {
        List<InventoryCategory> all = categoryRepository.findByTenantIdAndDeletedAtIsNullOrderBySortOrderAscNameAsc(tenantId);
        Map<UUID, InventoryCategory> byId = new LinkedHashMap<>();
        for (InventoryCategory c : all) {
            byId.put(c.getId(), c);
        }
        byId.putIfAbsent(category.getId(), category);
        return toDto(category, byId, resolveSystemDefaultExpiryAlertDays(tenantId));
    }

    private InventoryCategoryDto toDto(
        InventoryCategory category,
        Map<UUID, InventoryCategory> byId,
        int systemDefaultAlertDays
    ) {
        List<InventoryCategory> chain = buildAncestorChainRootToLeaf(category, byId);
        InventoryCategoryPathHelper.EffectiveCategoryPolicy effective =
            InventoryCategoryPathHelper.resolveEffectivePolicies(chain, systemDefaultAlertDays);

        return new InventoryCategoryDto(
            category.getId(),
            category.getTenantId(),
            category.getParentId(),
            category.getCode(),
            category.getName(),
            category.getMaterializedPath(),
            category.getDepth(),
            category.getSortOrder(),
            category.getDefaultItemNature(),
            category.getDefaultTrackLots(),
            category.getDefaultTrackExpiration(),
            category.getDefaultExpiryAlertDays(),
            category.getSkuPrefix(),
            category.getAccountAssetCode(),
            category.getAccountCogsCode(),
            category.getAccountExpenseCode(),
            category.isActive(),
            effective.itemNature(),
            effective.trackLots(),
            effective.trackExpiration(),
            effective.expiryAlertDays(),
            effective.skuPrefix(),
            category.getCreatedAt(),
            category.getUpdatedAt()
        );
    }

    private List<InventoryCategory> buildAncestorChainRootToLeaf(
        InventoryCategory leaf,
        Map<UUID, InventoryCategory> byId
    ) {
        List<InventoryCategory> chain = new ArrayList<>();
        Set<UUID> visited = new HashSet<>();
        InventoryCategory current = leaf;
        while (current != null && visited.add(current.getId())) {
            chain.add(current);
            current = current.getParentId() != null ? byId.get(current.getParentId()) : null;
        }
        Collections.reverse(chain);
        return chain;
    }

    private int resolveSystemDefaultExpiryAlertDays(UUID tenantId) {
        ConfigurationPublicApi configApi = configurationPublicApiProvider != null
            ? configurationPublicApiProvider.getIfAvailable()
            : null;
        if (configApi == null) {
            return 30;
        }
        try {
            int val = configApi.getInt(
                SystemParameter.INVENTORY_DEFAULT_EXPIRY_ALERT_DAYS,
                TenantContextHolder.getBranchId(),
                tenantId
            );
            return Math.max(0, val);
        } catch (Exception ignored) {
            return 30;
        }
    }

    private String normalizeCode(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new ValidationException("El código de categoría es obligatorio");
        }
        String trimmed = raw.trim().toUpperCase(Locale.ROOT);
        return truncate(trimmed, 40);
    }

    private String trimToNull(String raw, int maxLen) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return truncate(raw.trim(), maxLen);
    }

    private String truncate(String value, int maxLen) {
        return value.length() > maxLen ? value.substring(0, maxLen) : value;
    }
}
