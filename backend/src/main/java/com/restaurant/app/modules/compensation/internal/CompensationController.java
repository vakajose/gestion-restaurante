package com.restaurant.app.modules.compensation.internal;

import com.restaurant.app.modules.compensation.api.CreateSettlementBatchRequest;
import com.restaurant.app.modules.compensation.api.SettlementStatus;
import com.restaurant.app.modules.compensation.api.StaffCompensationPolicyDto;
import com.restaurant.app.modules.compensation.api.StaffEvaluationSnapshotDto;
import com.restaurant.app.modules.compensation.api.StaffSettlementBatchDto;
import com.restaurant.app.modules.compensation.api.UpdateSettlementDraftRequest;
import com.restaurant.app.modules.compensation.api.UpsertCompensationPolicyRequest;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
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
@RequestMapping("/api/v1/compensation")
class CompensationController {

    private final CompensationServiceImpl compensationService;

    CompensationController(CompensationServiceImpl compensationService) {
        this.compensationService = compensationService;
    }

    @GetMapping("/policies")
    @PreAuthorize("hasAnyAuthority('compensation:read', 'staff:read') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<List<StaffCompensationPolicyDto>> listPolicies(
        @RequestParam(required = false) UUID staffMemberId
    ) {
        return ResponseEntity.ok(compensationService.listPolicies(staffMemberId));
    }

    @PostMapping("/policies")
    @PreAuthorize("hasAuthority('compensation:write') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<StaffCompensationPolicyDto> upsertPolicy(
        @Valid @RequestBody UpsertCompensationPolicyRequest req
    ) {
        return ResponseEntity.ok(compensationService.upsertPolicy(req));
    }

    @GetMapping("/evaluate")
    @PreAuthorize("hasAnyAuthority('compensation:read', 'staff:read', 'reports:view') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<StaffEvaluationSnapshotDto> evaluateStaff(
        @RequestParam(required = false) UUID branchId,
        @RequestParam UUID staffMemberId,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
        @RequestParam(required = false) UUID disciplineId
    ) {
        return ResponseEntity.ok(compensationService.evaluateStaff(branchId, staffMemberId, from, to, disciplineId));
    }

    @GetMapping("/settlements")
    @PreAuthorize("hasAnyAuthority('compensation:read', 'reports:view') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<List<StaffSettlementBatchDto>> listSettlements(
        @RequestParam(required = false) UUID branchId,
        @RequestParam(required = false) UUID staffMemberId,
        @RequestParam(required = false) SettlementStatus status,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to
    ) {
        return ResponseEntity.ok(compensationService.listSettlements(branchId, staffMemberId, status, from, to));
    }

    @PostMapping("/settlements")
    @PreAuthorize("hasAuthority('compensation:write') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<StaffSettlementBatchDto> createSettlementBatch(
        @Valid @RequestBody CreateSettlementBatchRequest req
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(compensationService.createSettlementBatch(req));
    }

    @PutMapping("/settlements/{batchId}")
    @PreAuthorize("hasAuthority('compensation:write') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<StaffSettlementBatchDto> updateSettlementDraft(
        @PathVariable UUID batchId,
        @Valid @RequestBody UpdateSettlementDraftRequest req
    ) {
        return ResponseEntity.ok(compensationService.updateSettlementDraft(batchId, req));
    }

    @PatchMapping("/settlements/{batchId}/approve")
    @PreAuthorize("hasAuthority('compensation:approve') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<StaffSettlementBatchDto> approveSettlement(@PathVariable UUID batchId) {
        return ResponseEntity.ok(compensationService.approveSettlement(batchId));
    }

    @PatchMapping("/settlements/{batchId}/pay")
    @PreAuthorize("hasAuthority('compensation:approve') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<StaffSettlementBatchDto> paySettlement(@PathVariable UUID batchId) {
        return ResponseEntity.ok(compensationService.paySettlement(batchId));
    }

    @PatchMapping("/settlements/{batchId}/void")
    @PreAuthorize("hasAuthority('compensation:approve') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<StaffSettlementBatchDto> voidSettlement(@PathVariable UUID batchId) {
        return ResponseEntity.ok(compensationService.voidSettlement(batchId));
    }
}
