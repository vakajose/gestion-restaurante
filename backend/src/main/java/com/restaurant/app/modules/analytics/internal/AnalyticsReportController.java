package com.restaurant.app.modules.analytics.internal;

import com.restaurant.app.modules.analytics.api.AccessReportDto;
import com.restaurant.app.modules.analytics.api.CoachCommissionsReportDto;
import com.restaurant.app.modules.analytics.api.StockReportDto;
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
        @RequestParam(required = false, defaultValue = "false") boolean lowStockOnly
    ) {
        return ResponseEntity.ok(analyticsReportService.getStockReport(branchId, lowStockOnly));
    }
}
