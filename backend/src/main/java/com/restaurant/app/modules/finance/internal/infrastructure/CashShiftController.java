package com.restaurant.app.modules.finance.internal.infrastructure;

import com.restaurant.app.modules.finance.api.CashShiftDto;
import com.restaurant.app.modules.finance.api.CashShiftSummaryDto;
import com.restaurant.app.modules.finance.api.CloseShiftRequest;
import com.restaurant.app.modules.finance.api.ConsolidateBalancedRequest;
import com.restaurant.app.modules.finance.api.OpenShiftRequest;
import com.restaurant.app.modules.finance.api.ShiftCounterOptionsDto;
import com.restaurant.app.modules.finance.api.SaveShiftCountRequest;
import com.restaurant.app.modules.finance.api.ShiftAuditDetailDto;
import com.restaurant.app.modules.finance.api.ReturnShiftRequest;
import com.restaurant.app.modules.finance.api.ShiftReasonRequest;
import com.restaurant.app.modules.finance.internal.application.PagedResult;
import com.restaurant.app.modules.finance.internal.application.ShiftLifecycleService;
import com.restaurant.app.modules.finance.internal.application.ShiftQueryService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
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

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/finance")
class CashShiftController {

    private final ShiftLifecycleService lifecycleService;
    private final ShiftQueryService queryService;

    CashShiftController(ShiftLifecycleService lifecycleService, ShiftQueryService queryService) {
        this.lifecycleService = lifecycleService;
        this.queryService = queryService;
    }

    @PostMapping("/shifts/open")
    @PreAuthorize("hasAnyAuthority('finance:shifts', 'finance:shifts_supervisor') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<CashShiftDto> openShift(@Valid @RequestBody OpenShiftRequest request) {
        CashShiftDto shift = lifecycleService.openShift(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(shift);
    }

    @GetMapping("/shifts/counters")
    @PreAuthorize("hasAnyAuthority('finance:shifts', 'finance:shifts_supervisor') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<ShiftCounterOptionsDto> counterOptions(@RequestParam UUID branchId) {
        return ResponseEntity.ok(lifecycleService.counterOptions(branchId));
    }

    @GetMapping("/shifts/current")
    @PreAuthorize("hasAnyAuthority('finance:shifts', 'finance:shifts_supervisor', 'pos:access') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<CashShiftDto> getCurrentShift(@RequestParam(required = false) UUID branchId) {
        return queryService.getCurrentShift(branchId)
            .map(ResponseEntity::ok)
            .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @GetMapping("/shifts/active")
    @PreAuthorize("hasAnyAuthority('finance:shifts', 'finance:shifts_supervisor', 'pos:access') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<List<CashShiftDto>> getActiveShifts(@RequestParam(required = false) UUID branchId) {
        List<CashShiftDto> shifts = queryService.getActiveShifts(branchId);
        return ResponseEntity.ok(shifts);
    }

    @PostMapping("/shifts/{shiftId}/closing")
    @PreAuthorize("hasAnyAuthority('finance:shifts', 'finance:shifts_supervisor') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<CashShiftDto> startClosing(@PathVariable UUID shiftId) {
        return ResponseEntity.ok(lifecycleService.startClosing(shiftId));
    }

    @PutMapping("/shifts/{shiftId}/closing")
    @PreAuthorize("hasAnyAuthority('finance:shifts', 'finance:shifts_supervisor') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<CashShiftDto> saveCount(
        @PathVariable UUID shiftId,
        @Valid @RequestBody SaveShiftCountRequest request
    ) {
        return ResponseEntity.ok(lifecycleService.saveCount(shiftId, request));
    }

    @PostMapping("/shifts/{shiftId}/closing/cancel")
    @PreAuthorize("hasAnyAuthority('finance:shifts', 'finance:shifts_supervisor') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<CashShiftDto> cancelClosing(
        @PathVariable UUID shiftId,
        @Valid @RequestBody(required = false) ShiftReasonRequest request
    ) {
        return ResponseEntity.ok(lifecycleService.cancelClosing(shiftId, reasonOf(request)));
    }

    @PostMapping("/shifts/{shiftId}/close")
    @PreAuthorize("hasAnyAuthority('finance:shifts', 'finance:shifts_supervisor') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<CashShiftDto> closeShift(
        @PathVariable UUID shiftId,
        @Valid @RequestBody CloseShiftRequest request
    ) {
        CashShiftDto shift = lifecycleService.closeShift(shiftId, request);
        return ResponseEntity.ok(shift);
    }

    @PostMapping("/shifts/{shiftId}/return")
    @PreAuthorize("hasAnyAuthority('finance:shifts_supervisor') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<CashShiftDto> returnShift(
        @PathVariable UUID shiftId,
        @Valid @RequestBody(required = false) ReturnShiftRequest request
    ) {
        return ResponseEntity.ok(request == null
            ? lifecycleService.returnShift(shiftId, null)
            : lifecycleService.returnShift(shiftId, request.reason(), request.kind()));
    }

    @PostMapping("/shifts/{shiftId}/consolidate")
    @PreAuthorize("hasAnyAuthority('finance:shifts_supervisor') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<CashShiftDto> consolidateShift(
        @PathVariable UUID shiftId,
        @RequestBody(required = false) Map<String, String> body
    ) {
        String notes = body != null ? body.get("notes") : null;
        CashShiftDto shift = lifecycleService.consolidateShift(shiftId, notes);
        return ResponseEntity.ok(shift);
    }

    @PostMapping("/shifts/consolidate-balanced")
    @PreAuthorize("hasAnyAuthority('finance:shifts_supervisor') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<List<CashShiftDto>> consolidateBalanced(@Valid @RequestBody ConsolidateBalancedRequest request) {
        return ResponseEntity.ok(lifecycleService.consolidateBalanced(request.shiftIds()));
    }

    @PostMapping("/shifts/{shiftId}/reopen")
    @PreAuthorize("hasAnyAuthority('finance:shifts_supervisor') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<CashShiftDto> reopenShift(
        @PathVariable UUID shiftId,
        @Valid @RequestBody(required = false) ShiftReasonRequest request
    ) {
        return ResponseEntity.ok(lifecycleService.reopenShift(shiftId, reasonOf(request)));
    }

    private static String reasonOf(ShiftReasonRequest request) {
        return request == null ? null : request.reason();
    }

    @GetMapping("/shifts")
    @PreAuthorize("hasAnyAuthority('finance:shifts', 'finance:shifts_supervisor', 'finance:reports') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<List<CashShiftDto>> getShifts(@RequestParam(required = false) UUID branchId) {
        List<CashShiftDto> shifts = queryService.getShifts(branchId);
        return ResponseEntity.ok(shifts);
    }

    @GetMapping("/shifts/mine")
    @PreAuthorize("hasAnyAuthority('finance:shifts', 'finance:shifts_supervisor') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<Page<CashShiftDto>> getMyClosedShifts(
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "10") int size
    ) {
        PagedResult<CashShiftDto> found = queryService.getMyClosedShifts(page, size);
        return ResponseEntity.ok(new PageImpl<>(
            found.items(),
            PageRequest.of(found.page(), found.size(), CashShiftJpaStore.LAST_CLOSED_FIRST),
            found.total()
        ));
    }

    @GetMapping("/shifts/{shiftId}")
    @PreAuthorize("hasAnyAuthority('finance:shifts', 'finance:shifts_supervisor', 'finance:reports') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<CashShiftDto> getShiftById(@PathVariable UUID shiftId) {
        CashShiftDto shift = queryService.getShiftById(shiftId);
        return ResponseEntity.ok(shift);
    }

    @GetMapping("/shifts/{shiftId}/summary")
    @PreAuthorize("hasAnyAuthority('finance:shifts', 'finance:shifts_supervisor', 'finance:reports') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<CashShiftSummaryDto> getShiftSummary(@PathVariable UUID shiftId) {
        CashShiftSummaryDto summary = queryService.getShiftSummary(shiftId);
        return ResponseEntity.ok(summary);
    }

    @GetMapping("/shifts/history")
    @PreAuthorize("hasAnyAuthority('finance:shifts', 'finance:shifts_supervisor', 'finance:reports') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<List<CashShiftDto>> getShiftsHistory(
        @RequestParam(required = false) UUID branchId,
        @RequestParam(required = false) String startDate,
        @RequestParam(required = false) String endDate,
        @RequestParam(required = false) UUID cashierId,
        @RequestParam(required = false, defaultValue = "ALL") String status,
        @RequestParam(required = false, defaultValue = "ALL") String discrepancyType,
        @RequestParam(required = false, defaultValue = "50") int limit
    ) {
        List<CashShiftDto> list = queryService.getShiftsHistory(
            branchId, startDate, endDate, cashierId, status, discrepancyType, limit
        );
        return ResponseEntity.ok(list);
    }

    @GetMapping("/shifts/{shiftId}/audit-detail")
    @PreAuthorize("hasAnyAuthority('finance:shifts', 'finance:shifts_supervisor', 'finance:reports') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<ShiftAuditDetailDto> getShiftAuditDetail(@PathVariable UUID shiftId) {
        ShiftAuditDetailDto detail = queryService.getShiftAuditDetail(shiftId);
        return ResponseEntity.ok(detail);
    }
}
