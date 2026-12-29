package com.restaurant.app.modules.backoffice.internal;

import com.restaurant.app.modules.backoffice.internal.PlatformBrandingService.PlatformBrandingDto;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoint público de branding para ERP y Backoffice (sin requerir sesión).
 */
@RestController
@RequestMapping("/api/v1/public/platform")
class PlatformBrandingController {

    private final PlatformBrandingService brandingService;

    PlatformBrandingController(PlatformBrandingService brandingService) {
        this.brandingService = brandingService;
    }

    @GetMapping("/branding")
    ResponseEntity<PlatformBrandingDto> getBranding() {
        return ResponseEntity.ok()
            .cacheControl(CacheControl.noStore())
            .body(brandingService.getBranding());
    }
}
