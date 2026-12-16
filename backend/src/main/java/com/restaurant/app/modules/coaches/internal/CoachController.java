package com.restaurant.app.modules.coaches.internal;

import com.restaurant.app.core.lifecycle.api.LifecycleAction;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactDto;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.coaches.api.CoachCommissionEntryDto;
import com.restaurant.app.modules.coaches.api.CoachDto;
import com.restaurant.app.modules.coaches.api.CoachSettlementSummaryDto;
import com.restaurant.app.modules.coaches.api.CoachStatus;
import com.restaurant.app.modules.coaches.api.CommissionSettlementStatus;
import com.restaurant.app.modules.coaches.api.CreateCoachRequest;
import com.restaurant.app.modules.coaches.api.RecordCoachCommissionRequest;
import com.restaurant.app.modules.coaches.api.SettleCommissionsRequest;
import com.restaurant.app.modules.coaches.api.UpdateCoachRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/coaches")
class CoachController {

    private final CoachServiceImpl coachService;

    CoachController(CoachServiceImpl coachService) {
        this.coachService = coachService;
    }

    record UpdateCoachStatusRequest(@NotNull CoachStatus status) {
    }

    @GetMapping
    @PreAuthorize("hasAnyAuthority('coaches:read', 'reports:view') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<List<CoachDto>> listCoaches(
        @RequestParam(required = false) UUID branchId,
        @RequestParam(required = false) CoachStatus status
    ) {
        return ResponseEntity.ok(coachService.listCoaches(branchId, status));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('coaches:write') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<CoachDto> createCoach(@Valid @RequestBody CreateCoachRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(coachService.createCoach(req));
    }

    @PutMapping("/{coachId}")
    @PreAuthorize("hasAuthority('coaches:write') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<CoachDto> updateCoach(
        @PathVariable UUID coachId,
        @Valid @RequestBody UpdateCoachRequest req
    ) {
        return ResponseEntity.ok(coachService.updateCoach(coachId, req));
    }

    @GetMapping("/{coachId}/lifecycle-impact")
    @PreAuthorize("hasAuthority('coaches:read') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<LifecycleImpactDto> getLifecycleImpact(
        @PathVariable UUID coachId,
        @RequestParam(defaultValue = "DELETE") LifecycleAction action
    ) {
        return ResponseEntity.ok(coachService.evaluateImpact(coachId, action));
    }

    @PatchMapping("/{coachId}/status")
    @PreAuthorize("hasAuthority('coaches:write') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<CoachDto> updateStatus(
        @PathVariable UUID coachId,
        @Valid @RequestBody UpdateCoachStatusRequest req
    ) {
        return ResponseEntity.ok(coachService.updateCoachStatus(coachId, req.status()));
    }

    @DeleteMapping("/{coachId}")
    @PreAuthorize("hasAuthority('coaches:delete') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<Void> deleteCoach(@PathVariable UUID coachId) {
        coachService.deleteCoach(coachId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/commissions")
    @PreAuthorize("hasAnyAuthority('coaches:read', 'reports:view') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<List<CoachCommissionEntryDto>> listCommissions(
        @RequestParam(required = false) UUID branchId,
        @RequestParam(required = false) UUID coachId,
        @RequestParam(required = false) CommissionSettlementStatus status,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to
    ) {
        return ResponseEntity.ok(coachService.listCommissions(branchId, coachId, status, from, to));
    }

    @PostMapping("/commissions")
    @PreAuthorize("hasAuthority('coaches:write') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<CoachCommissionEntryDto> recordCommission(@Valid @RequestBody RecordCoachCommissionRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(coachService.recordCommission(req));
    }

    @PostMapping("/commissions/settle")
    @PreAuthorize("hasAuthority('coaches:write') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<List<CoachCommissionEntryDto>> settleCommissions(@Valid @RequestBody SettleCommissionsRequest req) {
        return ResponseEntity.ok(coachService.settleCommissions(req));
    }

    @PatchMapping("/commissions/{entryId}/void")
    @PreAuthorize("hasAuthority('coaches:write') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<CoachCommissionEntryDto> voidCommission(@PathVariable UUID entryId) {
        return ResponseEntity.ok(coachService.voidCommission(entryId));
    }

    @GetMapping("/settlements/summary")
    @PreAuthorize("hasAnyAuthority('coaches:read', 'reports:view') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<List<CoachSettlementSummaryDto>> getSettlementSummary(
        @RequestParam(required = false) UUID branchId,
        @RequestParam(required = false) UUID coachId,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        return ResponseEntity.ok(coachService.getCommissionReport(tenantId, branchId, from, to, coachId).byCoach());
    }
}
