package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.entitlements.api.EntitlementBlockedException;
import com.restaurant.app.core.entitlements.api.QuotaResource;
import com.restaurant.app.core.entitlements.api.TenantEntitlementService;
import com.restaurant.app.modules.inventory.api.CreateInventoryItemRequest;
import com.restaurant.app.modules.inventory.api.InventoryItemType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InventoryItemQuotaUnitTest {

    @Mock
    private InventoryItemRepository inventoryItemRepository;

    @Mock
    private BranchStockRepository branchStockRepository;

    @Mock
    private TenantEntitlementService tenantEntitlementService;

    @Mock
    private ObjectProvider<TenantEntitlementService> entitlementProvider;

    @Test
    @DisplayName("createItem valida cuota QuotaResource.INVENTORY_ITEMS y bloquea antes de persistir")
    void shouldEnforceInventoryItemsQuotaOnCreate() {
        UUID tenantId = UUID.randomUUID();
        when(entitlementProvider.getIfAvailable()).thenReturn(tenantEntitlementService);
        when(inventoryItemRepository.countByTenantIdAndDeletedAtIsNull(tenantId)).thenReturn(5L);
        doThrow(EntitlementBlockedException.quotaExceeded(QuotaResource.INVENTORY_ITEMS, 5L, 5))
            .when(tenantEntitlementService)
            .assertQuotaAvailable(tenantId, QuotaResource.INVENTORY_ITEMS, 6L);

        InventoryItemService service = new InventoryItemService(
            inventoryItemRepository,
            branchStockRepository,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            entitlementProvider
        );

        CreateInventoryItemRequest req = new CreateInventoryItemRequest(
            null, "SKU-6", "Item Extra", "UND", InventoryItemType.RAW,
            BigDecimal.TEN, BigDecimal.ZERO, BigDecimal.ONE, true
        );

        assertThatThrownBy(() -> service.createItem(tenantId, req))
            .isInstanceOf(EntitlementBlockedException.class);

        verify(tenantEntitlementService).assertQuotaAvailable(tenantId, QuotaResource.INVENTORY_ITEMS, 6L);
        verify(inventoryItemRepository, never()).save(any());
    }
}
