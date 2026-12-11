package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.lifecycle.api.LifecycleAction;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactDto;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.inventory.api.CreateInventoryItemRequest;
import com.restaurant.app.modules.inventory.api.InventoryItemDto;
import com.restaurant.app.modules.inventory.api.InventoryItemType;
import com.restaurant.app.modules.inventory.api.UpdateInventoryItemRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/inventory/items")
class InventoryItemController {

    private final InventoryItemService inventoryItemService;
    private final InventoryLifecycleService inventoryLifecycleService;

    InventoryItemController(
        InventoryItemService inventoryItemService,
        InventoryLifecycleService inventoryLifecycleService
    ) {
        this.inventoryItemService = inventoryItemService;
        this.inventoryLifecycleService = inventoryLifecycleService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('inventory:read') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN', 'BRANCH_MANAGER')")
    public ResponseEntity<List<InventoryItemDto>> getItems(
        @RequestParam(value = "branchId", required = false) UUID branchId,
        @RequestParam(value = "search", required = false) String search,
        @RequestParam(value = "q", required = false) String q,
        @RequestParam(value = "itemType", required = false) InventoryItemType itemType,
        @RequestParam(value = "activeOnly", required = false) Boolean activeOnly
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        UUID effectiveBranchId = branchId != null ? branchId : TenantContextHolder.getBranchId();
        String effectiveSearch = (search != null && !search.isBlank()) ? search : q;

        return ResponseEntity.ok(
            inventoryItemService.searchItems(tenantId, effectiveBranchId, effectiveSearch, itemType, activeOnly)
        );
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('inventory:read') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN', 'BRANCH_MANAGER')")
    public ResponseEntity<InventoryItemDto> getItemById(@PathVariable UUID id) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        return ResponseEntity.ok(inventoryItemService.getItemById(tenantId, id));
    }

    @GetMapping("/{id}/lifecycle-impact")
    @PreAuthorize("hasAuthority('inventory:read') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN', 'BRANCH_MANAGER')")
    public ResponseEntity<LifecycleImpactDto> getItemLifecycleImpact(
        @PathVariable UUID id,
        @RequestParam(defaultValue = "DELETE") LifecycleAction action
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        return ResponseEntity.ok(inventoryLifecycleService.evaluateImpact(tenantId, id, action));
    }

    @PostMapping
    @PreAuthorize("hasAnyAuthority('inventory:adjust', 'inventory:purchase', 'inventory:stock_initial') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN', 'BRANCH_MANAGER')")
    public ResponseEntity<InventoryItemDto> createItem(@Valid @RequestBody CreateInventoryItemRequest request) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        InventoryItemDto created = inventoryItemService.createItem(tenantId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('inventory:adjust', 'inventory:purchase', 'inventory:stock_initial') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN', 'BRANCH_MANAGER')")
    public ResponseEntity<InventoryItemDto> updateItem(
        @PathVariable UUID id,
        @Valid @RequestBody UpdateInventoryItemRequest request
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        return ResponseEntity.ok(inventoryItemService.updateItem(tenantId, id, request));
    }
}
