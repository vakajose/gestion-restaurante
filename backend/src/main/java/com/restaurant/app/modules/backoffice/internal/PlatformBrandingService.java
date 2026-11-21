package com.restaurant.app.modules.backoffice.internal;

import com.restaurant.app.core.config.api.PlatformSettingsService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * Servicio interno para resolver el branding público de la plataforma desde {@link PlatformSettingsService}.
 */
@Service
class PlatformBrandingService {

    static final String KEY_PLATFORM_BRAND_NAME = "platform.brand_name";
    static final String KEY_PLATFORM_SUPPORT_EMAIL = "platform.support_email";
    static final String KEY_PLATFORM_SUPPORT_PHONE = "platform.support_phone";
    static final String DEFAULT_BRAND_NAME = "Tecton";
    static final int MAX_BRAND_NAME_LENGTH = 80;

    private final PlatformSettingsService platformSettingsService;
    private final ObjectProvider<PlatformAdminRepository> adminRepositoryProvider;

    PlatformBrandingService(PlatformSettingsService platformSettingsService) {
        this(platformSettingsService, null);
    }

    @Autowired
    PlatformBrandingService(
        PlatformSettingsService platformSettingsService,
        ObjectProvider<PlatformAdminRepository> adminRepositoryProvider
    ) {
        this.platformSettingsService = platformSettingsService;
        this.adminRepositoryProvider = adminRepositoryProvider;
    }

    record PlatformBrandingDto(String brandName, String supportEmail, String supportPhone) {
        PlatformBrandingDto(String brandName) {
            this(brandName, null, null);
        }
    }

    PlatformBrandingDto getBranding() {
        String configured = platformSettingsService.getString(KEY_PLATFORM_BRAND_NAME, DEFAULT_BRAND_NAME);
        String resolvedBrand = (configured == null || configured.isBlank()) ? DEFAULT_BRAND_NAME : configured.trim();
        String supportEmail = normalizeOptional(platformSettingsService.getString(KEY_PLATFORM_SUPPORT_EMAIL, ""));
        if (supportEmail == null && adminRepositoryProvider != null) {
            PlatformAdminRepository repo = adminRepositoryProvider.getIfAvailable();
            if (repo != null) {
                supportEmail = repo.findAllByOrderByCreatedAtAsc().stream()
                    .filter(a -> a.isActive() && a.getRole() == PlatformRole.SUPERADMIN)
                    .map(PlatformAdmin::getEmail)
                    .filter(e -> e != null && !e.isBlank())
                    .map(String::trim)
                    .findFirst()
                    .orElse(null);
            }
        }
        String supportPhone = normalizeOptional(platformSettingsService.getString(KEY_PLATFORM_SUPPORT_PHONE, ""));
        return new PlatformBrandingDto(resolvedBrand, supportEmail, supportPhone);
    }

    private String normalizeOptional(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}
