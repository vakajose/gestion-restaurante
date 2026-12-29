package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.inventory.api.StockAdjustmentResponseDto;
import com.restaurant.app.modules.inventory.api.StockAdjustmentTypedRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/inventory/adjustments")
class InventoryAdjustmentController {

    private final InventoryAdjustmentService adjustmentService;

    InventoryAdjustmentController(InventoryAdjustmentService adjustmentService) {
        this.adjustmentService = adjustmentService;
    }

    @PostMapping
    @PreAuthorize("hasAnyAuthority('inventory:adjust', 'inventory:stock_initial') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN', 'BRANCH_MANAGER')")
    public ResponseEntity<StockAdjustmentResponseDto> executeAdjustment(
        @RequestParam(value = "branchId", required = false) UUID branchId,
        @Valid @RequestBody StockAdjustmentTypedRequest request
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        UUID effectiveBranchId = request.branchId() != null
            ? request.branchId()
            : (branchId != null ? branchId : TenantContextHolder.getBranchId());
        UUID userId = TenantContextHolder.getUserId();

        return ResponseEntity.ok(
            adjustmentService.executeTypedAdjustment(tenantId, effectiveBranchId, userId, request)
        );
    }
}
