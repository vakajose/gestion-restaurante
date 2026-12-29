package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.lifecycle.api.ArchivedEntityDto;
import com.restaurant.app.core.lifecycle.api.LifecycleAction;
import com.restaurant.app.core.lifecycle.api.LifecycleExecutionRequest;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactDto;
import com.restaurant.app.core.lifecycle.api.LifecycleStatusUpdateRequest;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.inventory.api.CreateInventoryCategoryRequest;
import com.restaurant.app.modules.inventory.api.InventoryCategoryDto;
import com.restaurant.app.modules.inventory.api.UpdateInventoryCategoryRequest;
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
@RequestMapping("/api/v1/inventory/categories")
class InventoryCategoryController {

    private final InventoryCategoryService categoryService;
    private final InventoryCategoryLifecycleService lifecycleService;

    InventoryCategoryController(
        InventoryCategoryService categoryService,
        InventoryCategoryLifecycleService lifecycleService
    ) {
        this.categoryService = categoryService;
        this.lifecycleService = lifecycleService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('inventory:read') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN', 'BRANCH_MANAGER')")
    public ResponseEntity<List<InventoryCategoryDto>> listCategories(
        @RequestParam(value = "activeOnly", required = false) Boolean activeOnly
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        return ResponseEntity.ok(categoryService.listCategories(tenantId, activeOnly));
    }

    @GetMapping("/archived")
    @PreAuthorize("hasAnyAuthority('company:recycle_bin', 'ROLE_ADMIN_TENANT', 'ROLE_SUPERADMIN')")
    public ResponseEntity<List<ArchivedEntityDto>> listArchived(
        @RequestParam(value = "q", required = false) String q
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        return ResponseEntity.ok(lifecycleService.listArchived(tenantId, q));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('inventory:read') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN', 'BRANCH_MANAGER')")
    public ResponseEntity<InventoryCategoryDto> getCategoryById(@PathVariable UUID id) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        return ResponseEntity.ok(categoryService.getCategoryById(tenantId, id));
    }

    @GetMapping("/{id}/lifecycle-impact")
    @PreAuthorize("hasAuthority('inventory:read') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN', 'BRANCH_MANAGER')")
    public ResponseEntity<LifecycleImpactDto> getLifecycleImpact(
        @PathVariable UUID id,
        @RequestParam(defaultValue = "DELETE") LifecycleAction action
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        return ResponseEntity.ok(lifecycleService.evaluateImpact(tenantId, id, action));
    }

    @PostMapping
    @PreAuthorize("hasAnyAuthority('inventory:adjust', 'inventory:purchase', 'inventory:stock_initial') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN', 'BRANCH_MANAGER')")
    public ResponseEntity<InventoryCategoryDto> createCategory(@Valid @RequestBody CreateInventoryCategoryRequest request) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        return ResponseEntity.status(HttpStatus.CREATED).body(categoryService.createCategory(tenantId, request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('inventory:adjust', 'inventory:purchase', 'inventory:stock_initial') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN', 'BRANCH_MANAGER')")
    public ResponseEntity<InventoryCategoryDto> updateCategory(
        @PathVariable UUID id,
        @Valid @RequestBody UpdateInventoryCategoryRequest request
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        return ResponseEntity.ok(categoryService.updateCategory(tenantId, id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('inventory:delete', 'ROLE_ADMIN_TENANT', 'ROLE_SUPERADMIN')")
    public ResponseEntity<Void> deleteCategory(
        @PathVariable UUID id,
        @RequestBody(required = false) LifecycleExecutionRequest request
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        lifecycleService.executeDelete(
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
    public ResponseEntity<InventoryCategoryDto> updateStatus(
        @PathVariable UUID id,
        @Valid @RequestBody LifecycleStatusUpdateRequest request
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        return ResponseEntity.ok(lifecycleService.updateStatus(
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
    public ResponseEntity<InventoryCategoryDto> restoreCategory(@PathVariable UUID id) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        return ResponseEntity.ok(lifecycleService.restore(
            tenantId,
            TenantContextHolder.getUserId(),
            TenantContextHolder.getUsername(),
            id
        ));
    }
}
