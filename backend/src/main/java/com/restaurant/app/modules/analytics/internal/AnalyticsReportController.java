package com.restaurant.app.modules.analytics.internal;

import com.restaurant.app.modules.analytics.api.AccessReportDto;
import com.restaurant.app.modules.analytics.api.CoachCommissionsReportDto;
import com.restaurant.app.modules.analytics.api.StockReportDto;
import com.restaurant.app.modules.inventory.api.InventoryItemNature;
import com.restaurant.app.modules.inventory.api.InventoryLotReportDto;
import com.restaurant.app.modules.inventory.api.InventoryLotStatus;
import com.restaurant.app.modules.inventory.api.InventoryMovementReportDto;
import com.restaurant.app.modules.inventory.api.MovementReason;
import com.restaurant.app.modules.subscriptions.api.AccessDecision;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/reports")
class AnalyticsReportController {

    private final AnalyticsReportService analyticsReportService;

    AnalyticsReportController(AnalyticsReportService analyticsReportService) {
        this.analyticsReportService = analyticsReportService;
    }

    @GetMapping("/access")
    @PreAuthorize("hasAnyAuthority('reports:view', 'access:logs_read') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<AccessReportDto> getAccessReport(
        @RequestParam(required = false) UUID branchId,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
        @RequestParam(required = false) UUID customerId,
        @RequestParam(required = false) Integer fromHour,
        @RequestParam(required = false) Integer toHour,
        @RequestParam(required = false) AccessDecision decision
    ) {
        return ResponseEntity.ok(
            analyticsReportService.getAccessReport(branchId, from, to, customerId, fromHour, toHour, decision)
        );
    }

    @GetMapping("/coach-commissions")
    @PreAuthorize("hasAnyAuthority('reports:view', 'compensation:read', 'staff:read') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<CoachCommissionsReportDto> getCoachCommissionsReport(
        @RequestParam(required = false) UUID branchId,
        @RequestParam(required = false) UUID coachId,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to
    ) {
        return ResponseEntity.ok(analyticsReportService.getCoachCommissionsReport(branchId, coachId, from, to));
    }

    @GetMapping("/stock")
    @PreAuthorize("hasAnyAuthority('reports:view', 'inventory:read') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<StockReportDto> getStockReport(
        @RequestParam(required = false) UUID branchId,
        @RequestParam(required = false) UUID categoryId,
        @RequestParam(required = false) InventoryItemNature itemNature,
        @RequestParam(required = false, defaultValue = "false") boolean lowStockOnly,
        @RequestParam(required = false, defaultValue = "false") boolean consolidated
    ) {
        return ResponseEntity.ok(analyticsReportService.getStockReport(branchId, categoryId, itemNature, lowStockOnly, consolidated));
    }

    @GetMapping("/inventory-lots")
    @PreAuthorize("hasAnyAuthority('reports:view', 'inventory:read') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<InventoryLotReportDto> getInventoryLotsReport(
        @RequestParam(required = false) UUID branchId,
        @RequestParam(required = false) UUID categoryId,
        @RequestParam(required = false) InventoryItemNature itemNature,
        @RequestParam(required = false) InventoryLotStatus status,
        @RequestParam(required = false) Integer expiringWithinDays,
        @RequestParam(required = false, defaultValue = "false") boolean expiredOnly
    ) {
        return ResponseEntity.ok(analyticsReportService.getInventoryLotsReport(
            branchId, categoryId, itemNature, status, expiringWithinDays, expiredOnly
        ));
    }

    @GetMapping("/inventory-movements")
    @PreAuthorize("hasAnyAuthority('reports:view', 'inventory:read') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<InventoryMovementReportDto> getInventoryMovementsReport(
        @RequestParam(required = false) UUID branchId,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
        @RequestParam(required = false) UUID categoryId,
        @RequestParam(required = false) InventoryItemNature itemNature,
        @RequestParam(required = false) String movementType,
        @RequestParam(required = false) MovementReason movementReason
    ) {
        return ResponseEntity.ok(analyticsReportService.getInventoryMovementsReport(
            branchId, from, to, categoryId, itemNature, movementType, movementReason
        ));
    }
}
