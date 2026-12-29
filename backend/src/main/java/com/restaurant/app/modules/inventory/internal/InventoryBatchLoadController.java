package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.inventory.api.CreateInventoryBatchLoadRequest;
import com.restaurant.app.modules.inventory.api.InventoryBatchLoadDto;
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
@RequestMapping("/api/v1/inventory/batch-loads")
class InventoryBatchLoadController {

    private final InventoryBatchLoadService batchLoadService;

    InventoryBatchLoadController(InventoryBatchLoadService batchLoadService) {
        this.batchLoadService = batchLoadService;
    }

    @PostMapping
    @PreAuthorize("hasAnyAuthority('inventory:purchase', 'inventory:adjust') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN', 'BRANCH_MANAGER')")
    public ResponseEntity<InventoryBatchLoadDto> createBatchLoad(
        @RequestParam(value = "branchId", required = false) UUID branchId,
        @Valid @RequestBody CreateInventoryBatchLoadRequest request
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        UUID effectiveBranchId = request.branchId() != null
            ? request.branchId()
            : (branchId != null ? branchId : TenantContextHolder.getBranchId());
        UUID userId = TenantContextHolder.getUserId();

        InventoryBatchLoadDto created = batchLoadService.createBatchLoad(tenantId, effectiveBranchId, userId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping
    @PreAuthorize("hasAuthority('inventory:read') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN', 'BRANCH_MANAGER')")
    public ResponseEntity<Page<InventoryBatchLoadDto>> getBatchLoads(
        @RequestParam(value = "branchId", required = false) UUID branchId,
        @RequestParam(value = "documentType", required = false) String documentType,
        @RequestParam(value = "search", required = false) String search,
        @RequestParam(value = "page", defaultValue = "0") int page,
        @RequestParam(value = "size", defaultValue = "20") int size
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        UUID effectiveBranchId = branchId != null ? branchId : TenantContextHolder.getBranchId();
        return ResponseEntity.ok(
            batchLoadService.getBatchLoads(tenantId, effectiveBranchId, documentType, search, page, size)
        );
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('inventory:read') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN', 'BRANCH_MANAGER')")
    public ResponseEntity<InventoryBatchLoadDto> getBatchLoadById(@PathVariable UUID id) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        return ResponseEntity.ok(batchLoadService.getBatchLoadById(tenantId, id));
    }
}
