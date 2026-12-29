package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.modules.inventory.api.InventoryItemNature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InventoryCategoryPathTest {

    @Test
    @DisplayName("Construye materialized_path jerárquico y valida profundidad máxima <= 5")
    void shouldBuildMaterializedPathAndEnforceMaxDepth5() {
        UUID rootId = UUID.randomUUID();
        UUID childId = UUID.randomUUID();

        String rootPath = InventoryCategoryPathHelper.buildPath(null, rootId);
        assertThat(rootPath).isEqualTo("/" + rootId + "/");
        assertThat(InventoryCategoryPathHelper.computeDepth(rootPath)).isEqualTo(0);

        String childPath = InventoryCategoryPathHelper.buildPath(rootPath, childId);
        assertThat(childPath).isEqualTo("/" + rootId + "/" + childId + "/");
        assertThat(InventoryCategoryPathHelper.computeDepth(childPath)).isEqualTo(1);

        InventoryCategoryPathHelper.assertValidDepth(5);
        assertThatThrownBy(() -> InventoryCategoryPathHelper.assertValidDepth(6))
            .isInstanceOf(ValidationException.class)
            .hasMessageContaining("5");
    }

    @Test
    @DisplayName("Detecta auto-referencia y ciclos al mover categoría hacia un descendiente")
    void shouldDetectSelfReferenceAndDescendantCycles() {
        UUID rootId = UUID.randomUUID();
        UUID childId = UUID.randomUUID();
        UUID grandChildId = UUID.randomUUID();

        String rootPath = "/" + rootId + "/";
        String childPath = rootPath + childId + "/";
        String grandChildPath = childPath + grandChildId + "/";

        assertThatThrownBy(() -> InventoryCategoryPathHelper.assertNoCycle(rootId, rootPath, rootId, rootPath))
            .isInstanceOf(ValidationException.class);

        assertThatThrownBy(() -> InventoryCategoryPathHelper.assertNoCycle(rootId, rootPath, grandChildId, grandChildPath))
            .isInstanceOf(BusinessRuleException.class)
            .hasMessageContaining("descendientes");

        // Mover hijo a otra rama válida no lanza excepción
        UUID siblingId = UUID.randomUUID();
        String siblingPath = rootPath + siblingId + "/";
        InventoryCategoryPathHelper.assertNoCycle(childId, childPath, siblingId, siblingPath);
    }

    @Test
    @DisplayName("Resuelve herencia de políticas de raíz a hoja manteniendo overrides locales")
    void shouldResolveEffectivePoliciesFromAncestors() {
        UUID tenantId = UUID.randomUUID();
        InventoryCategory root = new InventoryCategory(tenantId, null, "20", "Insumos", "/r/", 0);
        root.setDefaultItemNature(InventoryItemNature.RAW_MATERIAL);
        root.setDefaultTrackLots(true);
        root.setDefaultTrackExpiration(true);
        root.setDefaultExpiryAlertDays(15);
        root.setSkuPrefix("INS");

        InventoryCategory child = new InventoryCategory(tenantId, root.getId(), "20-01", "Lácteos", "/r/c/", 1);
        child.setDefaultExpiryAlertDays(7); // override local
        // defaultItemNature, defaultTrackLots, defaultTrackExpiration y skuPrefix heredados

        InventoryCategoryPathHelper.EffectiveCategoryPolicy policy =
            InventoryCategoryPathHelper.resolveEffectivePolicies(List.of(root, child), 30);

        assertThat(policy.itemNature()).isEqualTo(InventoryItemNature.RAW_MATERIAL);
        assertThat(policy.trackLots()).isTrue();
        assertThat(policy.trackExpiration()).isTrue();
        assertThat(policy.expiryAlertDays()).isEqualTo(7);
        assertThat(policy.skuPrefix()).isEqualTo("INS");
    }
}
