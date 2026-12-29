package com.restaurant.app.modules.staff.internal;

import com.restaurant.app.core.lifecycle.api.LifecycleAction;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactDto;
import com.restaurant.app.modules.staff.api.CreateStaffMemberRequest;
import com.restaurant.app.modules.staff.api.EngagementType;
import com.restaurant.app.modules.staff.api.StaffCategory;
import com.restaurant.app.modules.staff.api.StaffMemberDto;
import com.restaurant.app.modules.staff.api.StaffStatus;
import com.restaurant.app.modules.staff.api.UpdateStaffMemberRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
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

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/staff")
class StaffController {

    private final StaffServiceImpl staffService;

    StaffController(StaffServiceImpl staffService) {
        this.staffService = staffService;
    }

    record UpdateStaffStatusRequest(@NotNull StaffStatus status) {
    }

    @GetMapping
    @PreAuthorize("hasAnyAuthority('staff:read', 'scheduling:read', 'compensation:read', 'reports:view') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<List<StaffMemberDto>> listStaff(
        @RequestParam(required = false) UUID branchId,
        @RequestParam(required = false) StaffStatus status,
        @RequestParam(required = false) StaffCategory category,
        @RequestParam(required = false) EngagementType engagementType
    ) {
        return ResponseEntity.ok(staffService.listStaff(branchId, status, category, engagementType));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('staff:write') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<StaffMemberDto> createStaffMember(@Valid @RequestBody CreateStaffMemberRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(staffService.createStaffMember(req));
    }

    @PutMapping("/{staffMemberId}")
    @PreAuthorize("hasAuthority('staff:write') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<StaffMemberDto> updateStaffMember(
        @PathVariable UUID staffMemberId,
        @Valid @RequestBody UpdateStaffMemberRequest req
    ) {
        return ResponseEntity.ok(staffService.updateStaffMember(staffMemberId, req));
    }

    @PatchMapping("/{staffMemberId}/status")
    @PreAuthorize("hasAuthority('staff:write') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<StaffMemberDto> updateStatus(
        @PathVariable UUID staffMemberId,
        @Valid @RequestBody UpdateStaffStatusRequest req
    ) {
        return ResponseEntity.ok(staffService.updateStatus(staffMemberId, req.status()));
    }

    @GetMapping("/{staffMemberId}/lifecycle-impact")
    @PreAuthorize("hasAnyAuthority('staff:read', 'staff:write', 'staff:delete') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<LifecycleImpactDto> getLifecycleImpact(
        @PathVariable UUID staffMemberId,
        @RequestParam(defaultValue = "DELETE") LifecycleAction action
    ) {
        return ResponseEntity.ok(staffService.evaluateImpact(staffMemberId, action));
    }

    @DeleteMapping("/{staffMemberId}")
    @PreAuthorize("hasAuthority('staff:delete') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<Void> archiveStaffMember(@PathVariable UUID staffMemberId) {
        staffService.archiveStaffMember(staffMemberId);
        return ResponseEntity.noContent().build();
    }
}
