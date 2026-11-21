package com.restaurant.app.modules.company.internal;

import com.restaurant.app.core.entitlements.api.TenantEntitlementService;
import com.restaurant.app.core.entitlements.api.TenantEntitlementView;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.company.api.CompanyPublicApi;
import com.restaurant.app.modules.company.api.OnboardingGuideProgressDto;
import com.restaurant.app.modules.company.api.TenantDto;
import com.restaurant.app.modules.company.api.UpdateCompanyRequest;
import com.restaurant.app.modules.company.api.UpdateOnboardingGuideRequest;
import com.restaurant.app.modules.company.api.VerticalProfileDto;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/company")
class CompanyController {

    private final CompanyPublicApi companyPublicApi;
    private final TenantEntitlementService tenantEntitlementService;

    CompanyController(CompanyPublicApi companyPublicApi, TenantEntitlementService tenantEntitlementService) {
        this.companyPublicApi = companyPublicApi;
        this.tenantEntitlementService = tenantEntitlementService;
    }

    @GetMapping
    @PreAuthorize("hasAnyAuthority('company:read', 'ROLE_ADMIN_TENANT', 'ROLE_SUPERADMIN')")
    public ResponseEntity<TenantDto> getCompany() {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        return ResponseEntity.ok(companyPublicApi.getCompany(tenantId));
    }

    @GetMapping("/entitlements")
    public ResponseEntity<TenantEntitlementView> getEntitlements() {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        return ResponseEntity.ok(tenantEntitlementService.getEntitlementView(tenantId));
    }

    @GetMapping("/vertical-profile")
    public ResponseEntity<VerticalProfileDto> getVerticalProfile() {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        return ResponseEntity.ok(companyPublicApi.getVerticalProfileForTenant(tenantId));
    }

    @GetMapping("/onboarding-guide")
    public ResponseEntity<OnboardingGuideProgressDto> getOnboardingGuideProgress() {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        UUID userId = requireUserId();
        return ResponseEntity.ok(companyPublicApi.getOnboardingGuideProgress(tenantId, userId));
    }

    @PutMapping("/onboarding-guide")
    public ResponseEntity<OnboardingGuideProgressDto> updateOnboardingGuideProgress(
        @Valid @RequestBody UpdateOnboardingGuideRequest request
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        UUID userId = requireUserId();
        return ResponseEntity.ok(companyPublicApi.updateOnboardingGuideProgress(tenantId, userId, request));
    }

    private UUID requireUserId() {
        UUID userId = TenantContextHolder.getUserId();
        if (userId == null) {
            throw new BadCredentialsException("Identidad de usuario no disponible en el token");
        }
        return userId;
    }

    @PutMapping
    @PreAuthorize("hasAnyAuthority('company:write', 'ROLE_ADMIN_TENANT', 'ROLE_SUPERADMIN')")
    public ResponseEntity<TenantDto> updateCompany(@Valid @RequestBody UpdateCompanyRequest request) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        return ResponseEntity.ok(companyPublicApi.updateCompany(tenantId, request));
    }
}
