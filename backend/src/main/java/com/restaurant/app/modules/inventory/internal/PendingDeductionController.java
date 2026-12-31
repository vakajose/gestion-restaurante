package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.common.exception.UnauthorizedOperationException;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.core.recovery.api.FailedProcessDto;
import com.restaurant.app.core.recovery.api.FailedProcessFilter;
import com.restaurant.app.core.recovery.api.FailedProcessQueryApi;
import com.restaurant.app.core.recovery.api.FailedProcessStatus;
import com.restaurant.app.modules.inventory.api.PendingDeductionDto;
import com.restaurant.app.modules.inventory.api.PendingDeductionStatus;
import com.restaurant.app.modules.inventory.internal.orderstock.infrastructure.CoveredSales;
import org.springframework.data.domain.Page;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Set;
import java.util.UUID;

/** Ventas que no descontaron stock, para el encargado de Inventario. Solo lectura. */
@RestController
@RequestMapping("/api/v1/inventory/pending-deductions")
class PendingDeductionController {

    private final FailedProcessQueryApi failedProcesses;
    private final CoveredSales coveredSales;

    PendingDeductionController(FailedProcessQueryApi failedProcesses, CoveredSales coveredSales) {
        this.failedProcesses = failedProcesses;
        this.coveredSales = coveredSales;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('inventory:read') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN', 'BRANCH_MANAGER')")
    Page<PendingDeductionDto> list(
        @RequestParam(required = false) UUID branchId,
        @RequestParam(required = false) PendingDeductionStatus status,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        UUID branch = branchToQuery(branchId);
        return status == PendingDeductionStatus.COVERED_BY_COUNT
            ? coveredSales.list(tenantId, branch, page, size)
            : failedProcesses.list(
                new FailedProcessFilter(tenantId, branch, Set.of(InventoryRecovery.SALE_DEDUCTION), unresolved(status)), page, size
            ).map(PendingDeductionController::toDto);
    }

    private static FailedProcessStatus unresolved(PendingDeductionStatus status) {
        return status == null ? null : FailedProcessStatus.valueOf(status.name());
    }

    private static UUID branchToQuery(UUID requested) {
        UUID own = TenantContextHolder.getBranchId();
        if (requested == null || requested.equals(own)) {
            return TenantContextHolder.getRequiredBranchId();
        }
        if (TenantContextHolder.getContext().filter(context -> context.isBranchAuthorized(requested)).isEmpty()) {
            throw new UnauthorizedOperationException("No tiene acceso a esa sucursal");
        }
        return requested;
    }

    private static PendingDeductionDto toDto(FailedProcessDto process) {
        return new PendingDeductionDto(
            process.label(), process.occurredAt(), process.detail(),
            PendingDeductionStatus.valueOf(process.status().name()), null);
    }
}
