package com.restaurant.app.core.security.ratelimit;

import com.restaurant.app.core.config.api.PlatformSettingsService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Resuelve los parámetros vigentes de Rate Limiting leyendo en caliente desde {@code platform_settings}
 * (cacheado en Caffeine) con respaldo en {@code application.yml}.
 */
@Service
public class RateLimitSettingsResolver {

    private final PlatformSettingsService platformSettingsService;
    private final boolean defaultEnabled;
    private final int defaultLoginPerAccountPerMinute;
    private final int defaultLoginPerIpPerMinute;
    private final int defaultRefreshPerIpPerMinute;
    private final int defaultOnboardingPerIpPerHour;
    private final int defaultCheckSlugPerIpPerMinute;

    public RateLimitSettingsResolver(
        PlatformSettingsService platformSettingsService,
        @Value("${app.security.rate-limit.enabled:true}") boolean defaultEnabled,
        @Value("${app.security.rate-limit.login-per-account-per-minute:10}") int defaultLoginPerAccountPerMinute,
        @Value("${app.security.rate-limit.login-per-ip-per-minute:60}") int defaultLoginPerIpPerMinute,
        @Value("${app.security.rate-limit.refresh-per-ip-per-minute:120}") int defaultRefreshPerIpPerMinute,
        @Value("${app.security.rate-limit.onboarding-per-ip-per-hour:10}") int defaultOnboardingPerIpPerHour,
        @Value("${app.security.rate-limit.check-slug-per-ip-per-minute:60}") int defaultCheckSlugPerIpPerMinute
    ) {
        this.platformSettingsService = platformSettingsService;
        this.defaultEnabled = defaultEnabled;
        this.defaultLoginPerAccountPerMinute = defaultLoginPerAccountPerMinute;
        this.defaultLoginPerIpPerMinute = defaultLoginPerIpPerMinute;
        this.defaultRefreshPerIpPerMinute = defaultRefreshPerIpPerMinute;
        this.defaultOnboardingPerIpPerHour = defaultOnboardingPerIpPerHour;
        this.defaultCheckSlugPerIpPerMinute = defaultCheckSlugPerIpPerMinute;
    }

    public boolean isEnabled() {
        if (!defaultEnabled) {
            // Permite que perfiles de prueba (application-test.yml) mantengan desactivado salvo override explícito en platform_settings
            return platformSettingsService.getBoolean(PlatformSettingsService.KEY_RATE_LIMIT_ENABLED, false);
        }
        return platformSettingsService.getBoolean(PlatformSettingsService.KEY_RATE_LIMIT_ENABLED, true);
    }

    public int loginPerAccountPerMinute() {
        return clamp(
            platformSettingsService.getLong(PlatformSettingsService.KEY_RATE_LIMIT_LOGIN_PER_ACCOUNT, defaultLoginPerAccountPerMinute),
            1, 200
        );
    }

    public int loginPerIpPerMinute() {
        return clamp(
            platformSettingsService.getLong(PlatformSettingsService.KEY_RATE_LIMIT_LOGIN_PER_IP, defaultLoginPerIpPerMinute),
            5, 5000
        );
    }

    public int refreshPerIpPerMinute() {
        return clamp(
            platformSettingsService.getLong(PlatformSettingsService.KEY_RATE_LIMIT_REFRESH_PER_IP, defaultRefreshPerIpPerMinute),
            10, 5000
        );
    }

    public int onboardingPerIpPerHour() {
        return clamp(
            platformSettingsService.getLong(PlatformSettingsService.KEY_RATE_LIMIT_ONBOARDING_PER_IP, defaultOnboardingPerIpPerHour),
            1, 500
        );
    }

    public int checkSlugPerIpPerMinute() {
        return clamp(
            platformSettingsService.getLong(PlatformSettingsService.KEY_RATE_LIMIT_CHECK_SLUG_PER_IP, defaultCheckSlugPerIpPerMinute),
            5, 2000
        );
    }

    private static int clamp(long val, int min, int max) {
        if (val < min) {
            return min;
        }
        if (val > max) {
            return max;
        }
        return (int) val;
    }
}
