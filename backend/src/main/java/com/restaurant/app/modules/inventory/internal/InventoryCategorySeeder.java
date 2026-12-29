package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.modules.company.api.TenantOnboardedEvent;
import com.restaurant.app.modules.inventory.api.InventoryItemNature;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@Transactional
class InventoryCategorySeeder {

    private final InventoryCategoryRepository categoryRepository;

    InventoryCategorySeeder(InventoryCategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    @ApplicationModuleListener
    void on(TenantOnboardedEvent event) {
        if (event != null && event.tenantId() != null) {
            seedDefaultsForTenant(event.tenantId());
        }
    }

    void seedDefaultsIfEmpty(UUID tenantId) {
        if (tenantId == null) {
            return;
        }
        if (categoryRepository.count() == 0 || categoryRepository.findByTenantIdAndDeletedAtIsNullOrderBySortOrderAscNameAsc(tenantId).isEmpty()
            && categoryRepository.findByTenantIdAndDeletedAtIsNotNullOrderByDeletedAtDesc(tenantId).isEmpty()) {
            seedDefaultsForTenant(tenantId);
        }
    }

    void seedDefaultsForTenant(UUID tenantId) {
        if (tenantId == null) {
            return;
        }
        seedRootIfMissing(tenantId, "10", "Mercaderías y Productos Terminados", 10, InventoryItemNature.MERCHANDISE);
        seedRootIfMissing(tenantId, "20", "Insumos Directos y Materias Primas", 20, InventoryItemNature.RAW_MATERIAL);
        seedRootIfMissing(tenantId, "30", "Empaques y Suministros Operativos", 30, InventoryItemNature.OPERATIONAL_SUPPLY);
    }

    private void seedRootIfMissing(
        UUID tenantId,
        String code,
        String name,
        int sortOrder,
        InventoryItemNature defaultNature
    ) {
        if (categoryRepository.existsByTenantIdAndCodeIgnoreCaseAndDeletedAtIsNull(tenantId, code)) {
            return;
        }
        UUID id = UUID.randomUUID();
        InventoryCategory category = new InventoryCategory(
            tenantId,
            null,
            code,
            name,
            "/" + id + "/",
            0
        );
        category.setId(id);
        category.setSortOrder(sortOrder);
        category.setDefaultItemNature(defaultNature);
        category.setDefaultTrackLots(false);
        category.setDefaultTrackExpiration(false);
        category.setDefaultExpiryAlertDays(30);
        category.setActive(true);
        categoryRepository.save(category);
    }
}
