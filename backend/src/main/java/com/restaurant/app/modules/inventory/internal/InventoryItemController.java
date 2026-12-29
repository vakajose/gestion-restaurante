package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.lifecycle.api.ArchivedEntityDto;
import com.restaurant.app.core.lifecycle.api.LifecycleAction;
import com.restaurant.app.core.lifecycle.api.LifecycleExecutionRequest;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactDto;
import com.restaurant.app.core.lifecycle.api.LifecycleStatusUpdateRequest;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.inventory.api.CreateInventoryItemRequest;
import com.restaurant.app.modules.inventory.api.CreateInventoryPackagingRequest;
import com.restaurant.app.modules.inventory.api.InventoryItemDto;
import com.restaurant.app.modules.inventory.api.InventoryItemNature;
import com.restaurant.app.modules.inventory.api.InventoryItemPackagingDto;
import com.restaurant.app.modules.inventory.api.InventoryItemType;
import com.restaurant.app.modules.inventory.api.UpdateInventoryItemRequest;
import com.restaurant.app.modules.inventory.api.UpdateInventoryPackagingRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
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
    private final InventoryItemPackagingService packagingService;

    InventoryItemController(
        InventoryItemService inventoryItemService,
        InventoryLifecycleService inventoryLifecycleService,
        InventoryItemPackagingService packagingService
    ) {
        this.inventoryItemService = inventoryItemService;
        this.inventoryLifecycleService = inventoryLifecycleService;
        this.packagingService = packagingService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('inventory:read') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN', 'BRANCH_MANAGER')")
    public ResponseEntity<List<InventoryItemDto>> getItems(
        @RequestParam(value = "branchId", required = false) UUID branchId,
        @RequestParam(value = "categoryId", required = false) UUID categoryId,
        @RequestParam(value = "itemNature", required = false) InventoryItemNature itemNature,
        @RequestParam(value = "search", required = false) String search,
        @RequestParam(value = "q", required = false) String q,
        @RequestParam(value = "itemType", required = false) InventoryItemType itemType,
        @RequestParam(value = "activeOnly", required = false) Boolean activeOnly
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        UUID effectiveBranchId = branchId != null ? branchId : TenantContextHolder.getBranchId();
        String effectiveSearch = (search != null && !search.isBlank()) ? search : q;

        return ResponseEntity.ok(
            inventoryItemService.searchItems(
                tenantId, effectiveBranchId, categoryId, itemNature, effectiveSearch, itemType, activeOnly
            )
        );
    }

    @GetMapping("/archived")
    @PreAuthorize("hasAnyAuthority('company:recycle_bin', 'ROLE_ADMIN_TENANT', 'ROLE_SUPERADMIN')")
    public ResponseEntity<List<ArchivedEntityDto>> listArchived(
        @RequestParam(value = "q", required = false) String q
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        return ResponseEntity.ok(inventoryLifecycleService.listArchived(tenantId, q));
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

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('inventory:delete', 'ROLE_ADMIN_TENANT', 'ROLE_SUPERADMIN')")
    public ResponseEntity<Void> deleteItem(
        @PathVariable UUID id,
        @RequestBody(required = false) LifecycleExecutionRequest request
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        inventoryLifecycleService.executeDelete(
            tenantId,
            TenantContextHolder.getUserId(),
            TenantContextHolder.getUsername(),
            id,
            request
        );
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAnyAuthority('inventory:adjust', 'inventory:purchase', 'inventory:stock_initial') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN', 'BRANCH_MANAGER')")
    public ResponseEntity<InventoryItemDto> updateItemStatus(
        @PathVariable UUID id,
        @Valid @RequestBody LifecycleStatusUpdateRequest request
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        return ResponseEntity.ok(inventoryLifecycleService.updateStatus(
            tenantId,
            TenantContextHolder.getUserId(),
            TenantContextHolder.getUsername(),
            id,
            Boolean.TRUE.equals(request.isActive()),
            request.execution()
        ));
    }

    @PostMapping("/{id}/restore")
    @PreAuthorize("hasAnyAuthority('company:recycle_bin', 'ROLE_ADMIN_TENANT', 'ROLE_SUPERADMIN')")
    public ResponseEntity<InventoryItemDto> restoreItem(@PathVariable UUID id) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        return ResponseEntity.ok(inventoryLifecycleService.restore(
            tenantId,
            TenantContextHolder.getUserId(),
            TenantContextHolder.getUsername(),
            id
        ));
    }

    @GetMapping("/{id}/packagings")
    @PreAuthorize("hasAuthority('inventory:read') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN', 'BRANCH_MANAGER')")
    public ResponseEntity<List<InventoryItemPackagingDto>> listPackagings(@PathVariable UUID id) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        return ResponseEntity.ok(packagingService.listPackagings(tenantId, id));
    }

    @PostMapping("/{id}/packagings")
    @PreAuthorize("hasAnyAuthority('inventory:adjust', 'inventory:purchase', 'inventory:stock_initial') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN', 'BRANCH_MANAGER')")
    public ResponseEntity<InventoryItemPackagingDto> createPackaging(
        @PathVariable UUID id,
        @Valid @RequestBody CreateInventoryPackagingRequest request
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(packagingService.createPackaging(tenantId, id, request));
    }

    @PutMapping("/{id}/packagings/{packagingId}")
    @PreAuthorize("hasAnyAuthority('inventory:adjust', 'inventory:purchase', 'inventory:stock_initial') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN', 'BRANCH_MANAGER')")
    public ResponseEntity<InventoryItemPackagingDto> updatePackaging(
        @PathVariable UUID id,
        @PathVariable UUID packagingId,
        @Valid @RequestBody UpdateInventoryPackagingRequest request
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        return ResponseEntity.ok(packagingService.updatePackaging(tenantId, id, packagingId, request));
    }

    @DeleteMapping("/{id}/packagings/{packagingId}")
    @PreAuthorize("hasAnyAuthority('inventory:adjust', 'inventory:purchase', 'inventory:stock_initial', 'inventory:delete') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN', 'BRANCH_MANAGER')")
    public ResponseEntity<Void> deletePackaging(
        @PathVariable UUID id,
        @PathVariable UUID packagingId
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        packagingService.deletePackaging(tenantId, id, packagingId);
        return ResponseEntity.noContent().build();
    }
}
