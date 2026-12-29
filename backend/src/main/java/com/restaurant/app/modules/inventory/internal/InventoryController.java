package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.inventory.api.InitialStockRequest;
import com.restaurant.app.modules.inventory.api.InventoryItemNature;
import com.restaurant.app.modules.inventory.api.KardexMovementDto;
import com.restaurant.app.modules.inventory.api.StockAdjustmentRequest;
import com.restaurant.app.modules.inventory.api.StockBalanceDto;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/inventory")
class InventoryController {

    private final KardexService kardexService;

    InventoryController(KardexService kardexService) {
        this.kardexService = kardexService;
    }

    private UUID resolveTenantId() {
        UUID tenantId = TenantContextHolder.getTenantId();
        if (tenantId == null) {
            throw new IllegalStateException("Contexto de tenant requerido");
        }
        return tenantId;
    }

    private UUID resolveBranchId(UUID paramBranchId) {
        if (paramBranchId != null) {
            return paramBranchId;
        }
        UUID contextBranchId = TenantContextHolder.getBranchId();
        if (contextBranchId != null) {
            return contextBranchId;
        }
        throw new IllegalArgumentException("Se requiere especificar branchId");
    }

    @GetMapping("/stock")
    public ResponseEntity<List<StockBalanceDto>> getStock(
        @RequestParam(value = "branchId", required = false) UUID branchId,
        @RequestParam(value = "categoryId", required = false) UUID categoryId,
        @RequestParam(value = "itemNature", required = false) InventoryItemNature itemNature,
        @RequestParam(value = "search", required = false) String search,
        @RequestParam(value = "lowStockOnly", defaultValue = "false") boolean lowStockOnly,
        @RequestParam(value = "expiringOnly", defaultValue = "false") boolean expiringOnly,
        @RequestParam(value = "expiredOnly", defaultValue = "false") boolean expiredOnly
    ) {
        UUID tenantId = resolveTenantId();
        UUID effectiveBranchId = resolveBranchId(branchId);
        List<StockBalanceDto> stock = kardexService.getStockSummary(
            tenantId, effectiveBranchId, categoryId, itemNature, lowStockOnly, false
        );
        if (search != null && !search.isBlank()) {
            String term = search.trim().toLowerCase(Locale.ROOT);
            stock = stock.stream()
                .filter(s -> (s.itemCode() != null && s.itemCode().toLowerCase(Locale.ROOT).contains(term))
                    || (s.itemName() != null && s.itemName().toLowerCase(Locale.ROOT).contains(term)))
                .toList();
        }
        if (expiringOnly) {
            stock = stock.stream()
                .filter(s -> s.expiringSoonQuantity() != null && s.expiringSoonQuantity().compareTo(BigDecimal.ZERO) > 0)
                .toList();
        }
        if (expiredOnly) {
            stock = stock.stream()
                .filter(s -> s.expiredQuantity() != null && s.expiredQuantity().compareTo(BigDecimal.ZERO) > 0)
                .toList();
        }
        return ResponseEntity.ok(stock);
    }

    @GetMapping("/kardex")
    public ResponseEntity<List<KardexMovementDto>> getKardex(
        @RequestParam(value = "branchId", required = false) UUID branchId,
        @RequestParam(value = "inventoryItemId", required = false) UUID inventoryItemId,
        @RequestParam(value = "from", required = false) Instant from,
        @RequestParam(value = "to", required = false) Instant to,
        @RequestParam(value = "movementType", required = false) String movementType
    ) {
        UUID tenantId = resolveTenantId();
        UUID effectiveBranchId = resolveBranchId(branchId);
        List<KardexMovementDto> movements = kardexService.getKardexMovements(
            tenantId, effectiveBranchId, inventoryItemId, from, to, movementType
        );
        return ResponseEntity.ok(movements);
    }

    @PostMapping("/stock/adjust")
    public ResponseEntity<StockBalanceDto> adjustStock(
        @RequestParam(value = "branchId", required = false) UUID branchId,
        @Valid @RequestBody StockAdjustmentRequest request
    ) {
        UUID tenantId = resolveTenantId();
        UUID effectiveBranchId = resolveBranchId(branchId);
        UUID userId = TenantContextHolder.getUserId();
        StockBalanceDto result = kardexService.adjustStock(tenantId, effectiveBranchId, request, userId);
        return ResponseEntity.ok(result);
    }

    @PostMapping("/stock/initial")
    public ResponseEntity<Void> registerInitialStock(
        @RequestParam(value = "branchId", required = false) UUID branchId,
        @Valid @RequestBody InitialStockRequest request
    ) {
        UUID tenantId = resolveTenantId();
        UUID effectiveBranchId = resolveBranchId(branchId);
        kardexService.registerInitialStock(tenantId, effectiveBranchId, request);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }
}
