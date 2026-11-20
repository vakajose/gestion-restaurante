package com.restaurant.app.modules.backoffice.internal;

import com.restaurant.app.core.config.api.PlatformSettingsService;
import org.springframework.stereotype.Service;

/**
 * Servicio interno para resolver el branding público de la plataforma desde {@link PlatformSettingsService}.
 */
@Service
class PlatformBrandingService {

    static final String KEY_PLATFORM_BRAND_NAME = "platform.brand_name";
    static final String DEFAULT_BRAND_NAME = "Tecton";
    static final int MAX_BRAND_NAME_LENGTH = 80;

    private final PlatformSettingsService platformSettingsService;

    PlatformBrandingService(PlatformSettingsService platformSettingsService) {
        this.platformSettingsService = platformSettingsService;
    }

    record PlatformBrandingDto(String brandName) {
    }

    PlatformBrandingDto getBranding() {
        String configured = platformSettingsService.getString(KEY_PLATFORM_BRAND_NAME, DEFAULT_BRAND_NAME);
        if (configured == null || configured.isBlank()) {
            return new PlatformBrandingDto(DEFAULT_BRAND_NAME);
        }
        return new PlatformBrandingDto(configured.trim());
    }
}
