package com.restaurant.app.modules.pos.internal;

import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.catalog.api.CatalogPublicApi;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/pos/catalog-base-costs")
public class PosCatalogBaseCostController {

    private final CatalogPublicApi catalogPublicApi;

    public PosCatalogBaseCostController(CatalogPublicApi catalogPublicApi) {
        this.catalogPublicApi = catalogPublicApi;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('pos:price_override') or hasAuthority('catalog:write') or hasRole('ADMIN_TENANT') or hasRole('SUPERADMIN')")
    public ResponseEntity<Map<UUID, BigDecimal>> getCatalogBaseCosts(
        @RequestParam(name = "branchId", required = false) UUID branchId
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        UUID effectiveBranchId = branchId != null ? branchId : TenantContextHolder.getBranchId();
        Map<UUID, BigDecimal> baseCosts = catalogPublicApi.getCatalogBaseCosts(tenantId, effectiveBranchId);
        return ResponseEntity.ok(baseCosts);
    }
}
