package com.restaurant.app.modules.company.internal;

import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.modules.company.api.CompanyPublicApi;
import com.restaurant.app.modules.company.api.PublicTenantMetadataDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/public/tenants")
class PublicTenantController {

    private final CompanyPublicApi companyPublicApi;

    PublicTenantController(CompanyPublicApi companyPublicApi) {
        this.companyPublicApi = companyPublicApi;
    }

    @GetMapping("/{slug}")
    public ResponseEntity<PublicTenantMetadataDto> getPublicTenantBySlug(@PathVariable String slug) {
        PublicTenantMetadataDto metadata = companyPublicApi.findPublicTenantBySlug(slug)
            .orElseThrow(() -> new EntityNotFoundException("Empresa", "slug", slug));
        return ResponseEntity.ok(metadata);
    }
}
