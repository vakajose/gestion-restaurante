package com.restaurant.app.modules.inventory.internal.extraction.infrastructure;

import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.company.api.BranchPublicApi;
import com.restaurant.app.modules.inventory.internal.extraction.application.ExtractionService;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Lo que el cajero puede pedir del almacén: nombres y cantidades, sin costos. */
@RestController
@RequestMapping("/api/v1/inventory/extractions")
class ExtractionController {

    record Product(UUID itemId, String code, String name, String unit, BigDecimal available) {}

    record Source(UUID warehouseId, String name, List<Product> products) {}

    private final ExtractionService extractions;
    private final BranchPublicApi branches;

    ExtractionController(ExtractionService extractions, BranchPublicApi branches) {
        this.extractions = extractions;
        this.branches = branches;
    }

    @GetMapping("/options")
    @PreAuthorize("hasAuthority('inventory:extraction_request') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    List<Source> options(@RequestParam("branchId") UUID branchId) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        if (branches.findBranchById(branchId).filter(b -> tenantId.equals(b.tenantId())).isEmpty()) {
            throw new EntityNotFoundException("Sucursal", branchId);
        }
        return extractions.sources(tenantId, branchId).stream()
            .map(source -> new Source(
                source.warehouseId(),
                source.name(),
                source.products().stream()
                    .map(p -> new Product(p.inventoryItemId(), p.itemCode(), p.itemName(), p.unit(), p.quantity()))
                    .toList()))
            .toList();
    }
}
