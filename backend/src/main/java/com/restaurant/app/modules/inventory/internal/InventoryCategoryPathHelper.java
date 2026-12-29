package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.modules.inventory.api.InventoryItemNature;

import java.util.List;
import java.util.UUID;

final class InventoryCategoryPathHelper {

    static final int MAX_DEPTH = 5;

    private InventoryCategoryPathHelper() {
    }

    record EffectiveCategoryPolicy(
        InventoryItemNature itemNature,
        boolean trackLots,
        boolean trackExpiration,
        int expiryAlertDays,
        String skuPrefix
    ) {
    }

    static String buildPath(String parentPath, UUID nodeId) {
        if (nodeId == null) {
            throw new ValidationException("El identificador de categoría es obligatorio");
        }
        if (parentPath == null || parentPath.isBlank()) {
            return "/" + nodeId + "/";
        }
        String normalizedParent = parentPath.endsWith("/") ? parentPath : parentPath + "/";
        return normalizedParent + nodeId + "/";
    }

    static int computeDepth(String materializedPath) {
        if (materializedPath == null || materializedPath.isBlank()) {
            return 0;
        }
        int segments = 0;
        for (String part : materializedPath.split("/")) {
            if (!part.isBlank()) {
                segments++;
            }
        }
        return Math.max(0, segments - 1);
    }

    static void assertValidDepth(int depth) {
        if (depth < 0 || depth > MAX_DEPTH) {
            throw new ValidationException(
                "La jerarquía de categorías no puede superar la profundidad máxima de " + MAX_DEPTH + " niveles"
            );
        }
    }

    static void assertNoCycle(UUID nodeId, String nodePath, UUID candidateParentId, String candidateParentPath) {
        if (candidateParentId == null) {
            return;
        }
        if (nodeId != null && nodeId.equals(candidateParentId)) {
            throw new ValidationException("Una categoría no puede ser padre de sí misma");
        }
        if (nodePath != null && !nodePath.isBlank() && candidateParentPath != null
            && candidateParentPath.startsWith(nodePath)) {
            throw new BusinessRuleException(
                "No se puede mover una categoría dentro de uno de sus propios descendientes"
            );
        }
    }

    static EffectiveCategoryPolicy resolveEffectivePolicies(
        List<InventoryCategory> ancestorsRootToLeaf,
        int systemDefaultExpiryAlertDays
    ) {
        InventoryItemNature nature = InventoryItemNature.RAW_MATERIAL;
        boolean trackLots = false;
        boolean trackExpiration = false;
        int expiryAlertDays = Math.max(0, systemDefaultExpiryAlertDays);
        String skuPrefix = null;

        if (ancestorsRootToLeaf != null) {
            for (InventoryCategory cat : ancestorsRootToLeaf) {
                if (cat == null) {
                    continue;
                }
                if (cat.getDefaultItemNature() != null) {
                    nature = cat.getDefaultItemNature();
                }
                if (cat.getDefaultTrackLots() != null) {
                    trackLots = cat.getDefaultTrackLots();
                }
                if (cat.getDefaultTrackExpiration() != null) {
                    trackExpiration = cat.getDefaultTrackExpiration();
                }
                if (cat.getDefaultExpiryAlertDays() != null) {
                    expiryAlertDays = Math.max(0, cat.getDefaultExpiryAlertDays());
                }
                if (cat.getSkuPrefix() != null && !cat.getSkuPrefix().isBlank()) {
                    skuPrefix = cat.getSkuPrefix().trim();
                }
            }
        }

        if (!trackLots) {
            trackExpiration = false;
        }

        return new EffectiveCategoryPolicy(nature, trackLots, trackExpiration, expiryAlertDays, skuPrefix);
    }
}
