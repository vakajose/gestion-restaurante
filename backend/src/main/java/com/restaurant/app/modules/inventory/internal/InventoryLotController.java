package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.configuration.api.ConfigurationPublicApi;
import com.restaurant.app.modules.configuration.api.SystemParameter;
import com.restaurant.app.modules.inventory.api.InventoryLotDto;
import com.restaurant.app.modules.inventory.api.InventoryLotStatus;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/inventory/lots")
@Transactional(readOnly = true)
class InventoryLotController {

    private final InventoryLotRepository lotRepository;
    private final InventoryItemRepository itemRepository;
    private final StockLedgerEngine stockLedgerEngine;
    private final ObjectProvider<ConfigurationPublicApi> configurationPublicApiProvider;

    InventoryLotController(
        InventoryLotRepository lotRepository,
        InventoryItemRepository itemRepository,
        StockLedgerEngine stockLedgerEngine,
        ObjectProvider<ConfigurationPublicApi> configurationPublicApiProvider
    ) {
        this.lotRepository = lotRepository;
        this.itemRepository = itemRepository;
        this.stockLedgerEngine = stockLedgerEngine;
        this.configurationPublicApiProvider = configurationPublicApiProvider;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('inventory:read') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN', 'BRANCH_MANAGER')")
    public ResponseEntity<List<InventoryLotDto>> listLots(
        @RequestParam(value = "branchId", required = false) UUID branchId,
        @RequestParam(value = "inventoryItemId", required = false) UUID inventoryItemId,
        @RequestParam(value = "status", required = false) InventoryLotStatus status,
        @RequestParam(value = "expiringWithinDays", required = false) Integer expiringWithinDays,
        @RequestParam(value = "expiredOnly", defaultValue = "false") boolean expiredOnly
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        UUID effectiveBranchId = branchId != null ? branchId : TenantContextHolder.getBranchId();
        if (effectiveBranchId == null) {
            throw new ValidationException("Debe especificar una sucursal (branchId)");
        }

        List<InventoryLot> lots = lotRepository.findByTenantIdAndBranchIdOrderByExpirationDateAscCreatedAtAsc(
            tenantId, effectiveBranchId
        );
        Set<UUID> itemIds = lots.stream().map(InventoryLot::getInventoryItemId).collect(Collectors.toSet());
        Map<UUID, InventoryItem> itemsById = itemIds.isEmpty()
            ? Map.of()
            : itemRepository.findByTenantIdAndIdIn(tenantId, itemIds).stream()
                .collect(Collectors.toMap(InventoryItem::getId, i -> i, (a, b) -> a));

        LocalDate branchToday = stockLedgerEngine.resolveBranchToday(effectiveBranchId);
        int defaultAlertDays = resolveDefaultAlertDays(tenantId, effectiveBranchId);

        List<InventoryLotDto> dtos = lots.stream()
            .filter(l -> inventoryItemId == null || inventoryItemId.equals(l.getInventoryItemId()))
            .filter(l -> status == null || status == l.getStatus())
            .filter(l -> {
                if (expiredOnly) {
                    return l.getCurrentQuantity() != null
                        && l.getCurrentQuantity().compareTo(BigDecimal.ZERO) > 0
                        && l.getExpirationDate() != null
                        && l.getExpirationDate().isBefore(branchToday);
                }
                return true;
            })
            .filter(l -> {
                if (expiringWithinDays == null) {
                    return true;
                }
                if (l.getCurrentQuantity() == null || l.getCurrentQuantity().compareTo(BigDecimal.ZERO) <= 0
                    || l.getExpirationDate() == null) {
                    return false;
                }
                long days = ChronoUnit.DAYS.between(branchToday, l.getExpirationDate());
                return days >= 0 && days <= expiringWithinDays;
            })
            .map(l -> toDto(l, itemsById.get(l.getInventoryItemId()), branchToday, defaultAlertDays))
            .toList();

        return ResponseEntity.ok(dtos);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('inventory:read') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN', 'BRANCH_MANAGER')")
    public ResponseEntity<InventoryLotDto> getLotById(@PathVariable UUID id) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        InventoryLot lot = lotRepository.findByIdAndTenantId(id, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Lote de inventario", id));
        InventoryItem item = itemRepository.findByIdAndTenantId(lot.getInventoryItemId(), tenantId).orElse(null);
        LocalDate branchToday = stockLedgerEngine.resolveBranchToday(lot.getBranchId());
        int defaultAlertDays = resolveDefaultAlertDays(tenantId, lot.getBranchId());
        return ResponseEntity.ok(toDto(lot, item, branchToday, defaultAlertDays));
    }

    private InventoryLotDto toDto(InventoryLot lot, InventoryItem item, LocalDate branchToday, int defaultAlertDays) {
        int alertDays = item != null && item.getExpiryAlertDays() != null
            ? Math.max(0, item.getExpiryAlertDays())
            : defaultAlertDays;

        Long daysToExp = lot.getExpirationDate() != null
            ? ChronoUnit.DAYS.between(branchToday, lot.getExpirationDate())
            : null;
        String semaphore;
        if (daysToExp == null) {
            semaphore = "NO_EXPIRY";
        } else if (daysToExp < 0) {
            semaphore = "EXPIRED";
        } else if (daysToExp <= alertDays) {
            semaphore = "WARNING";
        } else {
            semaphore = "OK";
        }

        return new InventoryLotDto(
            lot.getId(),
            lot.getTenantId(),
            lot.getBranchId(),
            lot.getInventoryItemId(),
            item != null ? item.getCode() : "",
            item != null ? item.getName() : "Artículo",
            item != null ? item.getUnit() : "UND",
            lot.getLotCode(),
            lot.getReceivedDate(),
            lot.getExpirationDate(),
            daysToExp,
            semaphore,
            lot.getUnitCost(),
            lot.getInitialQuantity(),
            lot.getCurrentQuantity(),
            lot.getStatus(),
            lot.getBatchLoadId(),
            lot.getCreatedAt()
        );
    }

    private int resolveDefaultAlertDays(UUID tenantId, UUID branchId) {
        ConfigurationPublicApi configApi = configurationPublicApiProvider != null
            ? configurationPublicApiProvider.getIfAvailable()
            : null;
        if (configApi == null) {
            return 30;
        }
        try {
            return Math.max(0, configApi.getInt(SystemParameter.INVENTORY_DEFAULT_EXPIRY_ALERT_DAYS, branchId, tenantId));
        } catch (Exception ignored) {
            return 30;
        }
    }
}
