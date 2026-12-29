package com.restaurant.app.modules.backoffice.internal;

import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.core.entitlements.api.SubscriptionStatus;
import com.restaurant.app.core.security.api.UserSummaryDto;
import com.restaurant.app.modules.backoffice.internal.BackofficeTenantService.BackofficeTenantDetailDto;
import com.restaurant.app.modules.backoffice.internal.BackofficeTenantService.BackofficeTenantListItemDto;
import com.restaurant.app.modules.backoffice.internal.BackofficeTenantService.DashboardOverviewDto;
import com.restaurant.app.modules.backoffice.internal.BackofficeTenantService.TenantTelemetryReportDto;
import com.restaurant.app.modules.company.api.CompanyPublicApi;
import com.restaurant.app.modules.company.api.TenantProgramsAndMenuDto;
import com.restaurant.app.modules.company.api.UpdateTenantMenuRequest;
import com.restaurant.app.modules.company.api.UpdateTenantProgramsRequest;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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
@RequestMapping("/api/v1/backoffice")
@PreAuthorize("hasAnyRole('SUPERADMIN', 'PLATFORM_OPERATOR')")
class BackofficeTenantController {

    private final BackofficeTenantService tenantService;
    private final CompanyPublicApi companyPublicApi;
    private final PlatformAuditService auditService;

    BackofficeTenantController(BackofficeTenantService tenantService) {
        this(tenantService, null, null);
    }

    @Autowired
    BackofficeTenantController(
        BackofficeTenantService tenantService,
        ObjectProvider<CompanyPublicApi> companyPublicApiProvider,
        ObjectProvider<PlatformAuditService> auditServiceProvider
    ) {
        this.tenantService = tenantService;
        this.companyPublicApi = companyPublicApiProvider != null ? companyPublicApiProvider.getIfAvailable() : null;
        this.auditService = auditServiceProvider != null ? auditServiceProvider.getIfAvailable() : null;
    }

    @GetMapping("/dashboard/overview")
    ResponseEntity<DashboardOverviewDto> dashboardOverview() {
        return ResponseEntity.ok(tenantService.getDashboardOverview());
    }

    @GetMapping("/tenants")
    ResponseEntity<List<BackofficeTenantListItemDto>> listTenants(
        @RequestParam(required = false) String search,
        @RequestParam(required = false) SubscriptionStatus status,
        @RequestParam(required = false) Boolean hasDebt,
        @RequestParam(required = false) Boolean overQuota
    ) {
        return ResponseEntity.ok(tenantService.listTenants(search, status, hasDebt, overQuota));
    }

    @GetMapping("/tenants/{tenantId}")
    ResponseEntity<BackofficeTenantDetailDto> getTenantDetail(@PathVariable UUID tenantId) {
        return ResponseEntity.ok(tenantService.getTenantDetail(tenantId));
    }

    @GetMapping("/tenants/{tenantId}/telemetry")
    ResponseEntity<TenantTelemetryReportDto> getTenantTelemetry(
        @PathVariable UUID tenantId,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to
    ) {
        return ResponseEntity.ok(tenantService.getTenantTelemetry(tenantId, from, to));
    }

    record ResetTenantUserPasswordRequest(String newPassword) {
    }

    record UpdateTenantUserStatusRequest(Boolean isActive, Boolean active) {
        boolean resolvedActive() {
            if (isActive != null) {
                return isActive;
            }
            if (active != null) {
                return active;
            }
            throw new ValidationException("Debe indicar el campo isActive");
        }
    }

    @GetMapping("/tenants/{tenantId}/users")
    ResponseEntity<List<UserSummaryDto>> listTenantUsers(@PathVariable UUID tenantId) {
        return ResponseEntity.ok(tenantService.listTenantUsers(tenantId));
    }

    @PostMapping("/tenants/{tenantId}/users/{userId}/reset-password")
    @PreAuthorize("hasRole('SUPERADMIN')")
    ResponseEntity<UserSummaryDto> resetTenantUserPassword(
        @PathVariable UUID tenantId,
        @PathVariable UUID userId,
        @RequestBody(required = false) ResetTenantUserPasswordRequest request,
        @AuthenticationPrincipal PlatformPrincipal actor,
        HttpServletRequest servletRequest
    ) {
        String newPassword = request != null ? request.newPassword() : null;
        return ResponseEntity.ok(tenantService.resetTenantUserPassword(
            tenantId,
            userId,
            newPassword,
            actor,
            PlatformAuditService.resolveClientIp(servletRequest)
        ));
    }

    @PatchMapping("/tenants/{tenantId}/users/{userId}/status")
    @PreAuthorize("hasRole('SUPERADMIN')")
    ResponseEntity<UserSummaryDto> toggleTenantUserStatus(
        @PathVariable UUID tenantId,
        @PathVariable UUID userId,
        @RequestBody(required = false) UpdateTenantUserStatusRequest request,
        @AuthenticationPrincipal PlatformPrincipal actor,
        HttpServletRequest servletRequest
    ) {
        if (request == null) {
            throw new ValidationException("Debe indicar el campo isActive");
        }
        return ResponseEntity.ok(tenantService.toggleTenantUserStatus(
            tenantId,
            userId,
            request.resolvedActive(),
            actor,
            PlatformAuditService.resolveClientIp(servletRequest)
        ));
    }

    @GetMapping("/tenants/{tenantId}/programs-and-menu")
    ResponseEntity<TenantProgramsAndMenuDto> getTenantProgramsAndMenu(@PathVariable UUID tenantId) {
        return ResponseEntity.ok(companyPublicApi.getTenantProgramsAndMenu(tenantId));
    }

    @PutMapping("/tenants/{tenantId}/programs")
    @PreAuthorize("hasRole('SUPERADMIN')")
    ResponseEntity<TenantProgramsAndMenuDto> updateTenantPrograms(
        @PathVariable UUID tenantId,
        @RequestBody UpdateTenantProgramsRequest request,
        @AuthenticationPrincipal PlatformPrincipal actor,
        HttpServletRequest servletRequest
    ) {
        UUID actorId = actor != null ? actor.adminId() : null;
        TenantProgramsAndMenuDto updated = companyPublicApi.updateTenantPrograms(tenantId, request, actorId);
        if (auditService != null) {
            auditService.record(
                actor,
                "TENANT_PROGRAMS_UPDATED",
                "TENANT",
                tenantId.toString(),
                java.util.Map.of("overridesCount", updated.overrides().size(), "effectiveCount", updated.effectiveProgramCodes().size()),
                PlatformAuditService.resolveClientIp(servletRequest)
            );
        }
        return ResponseEntity.ok(updated);
    }

    @PutMapping("/tenants/{tenantId}/menu")
    @PreAuthorize("hasRole('SUPERADMIN')")
    ResponseEntity<TenantProgramsAndMenuDto> updateTenantMenu(
        @PathVariable UUID tenantId,
        @RequestBody UpdateTenantMenuRequest request,
        @AuthenticationPrincipal PlatformPrincipal actor,
        HttpServletRequest servletRequest
    ) {
        UUID actorId = actor != null ? actor.adminId() : null;
        TenantProgramsAndMenuDto updated = companyPublicApi.updateTenantMenuOverride(tenantId, request, actorId);
        if (auditService != null) {
            auditService.record(
                actor,
                "TENANT_MENU_OVERRIDDEN",
                "TENANT",
                tenantId.toString(),
                java.util.Map.of("sectionsCount", updated.menuSections().size()),
                PlatformAuditService.resolveClientIp(servletRequest)
            );
        }
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping("/tenants/{tenantId}/menu")
    @PreAuthorize("hasRole('SUPERADMIN')")
    ResponseEntity<TenantProgramsAndMenuDto> resetTenantMenu(
        @PathVariable UUID tenantId,
        @AuthenticationPrincipal PlatformPrincipal actor,
        HttpServletRequest servletRequest
    ) {
        TenantProgramsAndMenuDto updated = companyPublicApi.resetTenantMenuOverride(tenantId);
        if (auditService != null) {
            auditService.record(
                actor,
                "TENANT_MENU_RESET_TO_VERTICAL",
                "TENANT",
                tenantId.toString(),
                java.util.Map.of("businessVertical", updated.businessVertical()),
                PlatformAuditService.resolveClientIp(servletRequest)
            );
        }
        return ResponseEntity.ok(updated);
    }
}
