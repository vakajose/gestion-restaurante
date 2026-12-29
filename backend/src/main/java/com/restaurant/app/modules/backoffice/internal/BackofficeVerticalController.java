package com.restaurant.app.modules.backoffice.internal;

import com.restaurant.app.modules.company.api.CompanyPublicApi;
import com.restaurant.app.modules.company.api.SystemProgramDto;
import com.restaurant.app.modules.company.api.UpdateVerticalProfileRequest;
import com.restaurant.app.modules.company.api.VerticalProfileDto;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/backoffice")
class BackofficeVerticalController {

    private final CompanyPublicApi companyPublicApi;
    private final PlatformAuditService auditService;

    BackofficeVerticalController(CompanyPublicApi companyPublicApi, PlatformAuditService auditService) {
        this.companyPublicApi = companyPublicApi;
        this.auditService = auditService;
    }

    record UpdateVerticalProgramsRequest(List<String> programCodes) {
    }

    @GetMapping("/programs")
    @PreAuthorize("hasAnyRole('SUPERADMIN', 'PLATFORM_OPERATOR')")
    ResponseEntity<List<SystemProgramDto>> listSystemPrograms() {
        return ResponseEntity.ok(companyPublicApi.listSystemPrograms());
    }

    @GetMapping("/verticals")
    @PreAuthorize("hasAnyRole('SUPERADMIN', 'PLATFORM_OPERATOR')")
    ResponseEntity<List<VerticalProfileDto>> listVerticals() {
        return ResponseEntity.ok(companyPublicApi.listVerticalProfiles());
    }

    @GetMapping("/verticals/{code}")
    @PreAuthorize("hasAnyRole('SUPERADMIN', 'PLATFORM_OPERATOR')")
    ResponseEntity<VerticalProfileDto> getVertical(@PathVariable String code) {
        return ResponseEntity.ok(companyPublicApi.getVerticalProfile(code));
    }

    @PutMapping("/verticals/{code}")
    @PreAuthorize("hasRole('SUPERADMIN')")
    ResponseEntity<VerticalProfileDto> updateVertical(
        @PathVariable String code,
        @RequestBody UpdateVerticalProfileRequest request,
        @AuthenticationPrincipal PlatformPrincipal actor,
        HttpServletRequest servletRequest
    ) {
        VerticalProfileDto updated = companyPublicApi.updateVerticalProfile(code, request);
        auditService.record(
            actor,
            "VERTICAL_PROFILE_UPDATED",
            "BUSINESS_VERTICAL",
            updated.code(),
            Map.of(
                "displayName", updated.displayName(),
                "enabled", updated.enabled(),
                "comingSoon", updated.comingSoon(),
                "sectionsCount", updated.menuSections().size()
            ),
            PlatformAuditService.resolveClientIp(servletRequest)
        );
        return ResponseEntity.ok(updated);
    }

    @GetMapping("/verticals/{code}/programs")
    @PreAuthorize("hasAnyRole('SUPERADMIN', 'PLATFORM_OPERATOR')")
    ResponseEntity<List<String>> getVerticalPrograms(@PathVariable String code) {
        return ResponseEntity.ok(companyPublicApi.getVerticalProgramCodes(code));
    }

    @PutMapping("/verticals/{code}/programs")
    @PreAuthorize("hasRole('SUPERADMIN')")
    ResponseEntity<List<String>> updateVerticalPrograms(
        @PathVariable String code,
        @RequestBody UpdateVerticalProgramsRequest request,
        @AuthenticationPrincipal PlatformPrincipal actor,
        HttpServletRequest servletRequest
    ) {
        List<String> codes = request != null ? request.programCodes() : List.of();
        List<String> updated = companyPublicApi.updateVerticalPrograms(code, codes);
        auditService.record(
            actor,
            "VERTICAL_PROGRAMS_UPDATED",
            "BUSINESS_VERTICAL",
            code.toUpperCase(java.util.Locale.ROOT),
            Map.of("programsCount", updated.size()),
            PlatformAuditService.resolveClientIp(servletRequest)
        );
        return ResponseEntity.ok(updated);
    }

    @PostMapping("/verticals/{code}/menu/reset")
    @PreAuthorize("hasRole('SUPERADMIN')")
    ResponseEntity<VerticalProfileDto> resetMenu(
        @PathVariable String code,
        @AuthenticationPrincipal PlatformPrincipal actor,
        HttpServletRequest servletRequest
    ) {
        VerticalProfileDto reset = companyPublicApi.resetVerticalMenu(code);
        auditService.record(
            actor,
            "VERTICAL_MENU_RESET",
            "BUSINESS_VERTICAL",
            reset.code(),
            Map.of("sectionsCount", reset.menuSections().size()),
            PlatformAuditService.resolveClientIp(servletRequest)
        );
        return ResponseEntity.ok(reset);
    }
}
