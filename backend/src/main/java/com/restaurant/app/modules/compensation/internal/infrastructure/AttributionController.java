package com.restaurant.app.modules.compensation.internal.infrastructure;

import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.core.security.SystemPermissions;
import com.restaurant.app.core.security.TenantContext;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.compensation.internal.application.Actor;
import com.restaurant.app.modules.compensation.internal.application.AttributionService;
import com.restaurant.app.modules.compensation.internal.application.VisitReview;
import com.restaurant.app.modules.compensation.internal.domain.AttributionRule;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/compensation")
class AttributionController {

    private final AttributionService service;

    AttributionController(AttributionService service) {
        this.service = service;
    }

    record AdjustmentRequest(List<UUID> disciplineIds, String notes) {
    }

    record WeightRequest(UUID disciplineId, BigDecimal revenueWeightPct) {
    }

    record WarningsRequest(UUID branchId, List<WeightRequest> disciplines) {
    }

    @GetMapping("/attribution-rule")
    @PreAuthorize("hasAnyAuthority('compensation:read', 'staff:read') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public AttributionRule rule(@RequestParam UUID branchId) {
        return service.rule(TenantContextHolder.getRequiredTenantId(), branchId);
    }

    @PutMapping("/attribution-rule")
    @PreAuthorize("hasAuthority('compensation:write') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public AttributionRule saveRule(@RequestParam UUID branchId, @RequestBody AttributionRule rule) {
        return service.saveRule(
            TenantContextHolder.getRequiredTenantId(), branchId, rule, TenantContextHolder.getUserId());
    }

    @GetMapping("/attributions")
    @PreAuthorize("hasAnyAuthority('compensation:read', 'compensation:override_attendance') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public List<VisitReview> review(
        @RequestParam UUID branchId,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to
    ) {
        return service.review(TenantContextHolder.getRequiredTenantId(), branchId, from, to, actor());
    }

    @PutMapping("/attributions/{attendanceId}")
    @PreAuthorize("hasAuthority('compensation:override_attendance') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<Void> adjust(@PathVariable UUID attendanceId, @RequestBody AdjustmentRequest request) {
        service.adjust(TenantContextHolder.getRequiredTenantId(), attendanceId, request.disciplineIds(), request.notes(), actor());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/discipline-warnings")
    @PreAuthorize("hasAnyAuthority('subscription_plans:write', 'compensation:read') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public List<String> warnings(@RequestBody WarningsRequest request) {
        if (request.branchId() == null || request.disciplines() == null) {
            throw new ValidationException("Indica la sucursal y las disciplinas.");
        }
        Map<UUID, BigDecimal> weights = new LinkedHashMap<>();
        request.disciplines().forEach(d -> weights.put(
            d.disciplineId(), d.revenueWeightPct() != null ? d.revenueWeightPct() : BigDecimal.ZERO));
        return service.warnings(TenantContextHolder.getRequiredTenantId(), request.branchId(), weights);
    }

    private static Actor actor() {
        TenantContext context = TenantContextHolder.getContext().orElseThrow();
        boolean admin = "ADMIN_TENANT".equalsIgnoreCase(context.role()) || "SUPERADMIN".equalsIgnoreCase(context.role());
        return new Actor(context.userId(), admin, context.hasPermission(SystemPermissions.COMPENSATION_OVERRIDE_ATTENDANCE));
    }
}
