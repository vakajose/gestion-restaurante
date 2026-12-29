package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.inventory.api.CountApplyRequest;
import com.restaurant.app.modules.inventory.api.CountPreviewRequest;
import com.restaurant.app.modules.inventory.api.InventoryCountSessionDto;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/inventory/counts")
class InventoryCountController {

    private final InventoryCountService countService;

    InventoryCountController(InventoryCountService countService) {
        this.countService = countService;
    }

    @PostMapping("/preview")
    @PreAuthorize("hasAnyAuthority('inventory:adjust', 'inventory:stock_initial') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN', 'BRANCH_MANAGER')")
    public ResponseEntity<InventoryCountSessionDto> preview(
        @RequestParam(value = "branchId", required = false) UUID branchId,
        @Valid @RequestBody CountPreviewRequest request
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        UUID effectiveBranchId = request.branchId() != null
            ? request.branchId()
            : (branchId != null ? branchId : TenantContextHolder.getBranchId());
        UUID userId = TenantContextHolder.getUserId();

        return ResponseEntity.status(HttpStatus.CREATED)
            .body(countService.preview(tenantId, effectiveBranchId, userId, request));
    }

    @PostMapping("/apply")
    @PreAuthorize("hasAnyAuthority('inventory:adjust', 'inventory:stock_initial') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN', 'BRANCH_MANAGER')")
    public ResponseEntity<InventoryCountSessionDto> apply(
        @RequestParam(value = "branchId", required = false) UUID branchId,
        @Valid @RequestBody CountApplyRequest request
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        UUID effectiveBranchId = request.branchId() != null
            ? request.branchId()
            : (branchId != null ? branchId : TenantContextHolder.getBranchId());
        UUID userId = TenantContextHolder.getUserId();

        return ResponseEntity.ok(countService.apply(tenantId, effectiveBranchId, userId, request));
    }

    @GetMapping
    @PreAuthorize("hasAuthority('inventory:read') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN', 'BRANCH_MANAGER')")
    public ResponseEntity<Page<InventoryCountSessionDto>> listSessions(
        @RequestParam(value = "branchId", required = false) UUID branchId,
        @RequestParam(value = "page", defaultValue = "0") int page,
        @RequestParam(value = "size", defaultValue = "20") int size
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        UUID effectiveBranchId = branchId != null ? branchId : TenantContextHolder.getBranchId();
        return ResponseEntity.ok(countService.listSessions(tenantId, effectiveBranchId, page, size));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('inventory:read') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN', 'BRANCH_MANAGER')")
    public ResponseEntity<InventoryCountSessionDto> getSessionById(@PathVariable UUID id) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        return ResponseEntity.ok(countService.getSessionById(tenantId, id));
    }
}
