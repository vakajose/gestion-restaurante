package com.restaurant.app.core.config.api;

import java.util.List;
import java.util.UUID;

/**
 * Contrato público para consultar y mutar configuraciones globales de plataforma (tabla platform_settings).
 */
public interface PlatformSettingsService {

    String KEY_STORAGE_PROVIDER = "storage.active_provider";
    String KEY_STORAGE_MAX_FILE_SIZE_BYTES = "storage.max_file_size_bytes";
    String KEY_STORAGE_PUBLIC_URL_PREFIX = "storage.public_url_prefix";
    String KEY_PLATFORM_PASSWORD_MIN_LENGTH = "security.platform_password_min_length";
    String KEY_PLATFORM_PASSWORD_REQUIRE_COMPLEXITY = "security.platform_password_require_complexity";
    String KEY_RATE_LIMIT_ENABLED = "security.rate_limit.enabled";
    String KEY_RATE_LIMIT_LOGIN_PER_ACCOUNT = "security.rate_limit.login_per_account_per_minute";
    String KEY_RATE_LIMIT_LOGIN_PER_IP = "security.rate_limit.login_per_ip_per_minute";
    String KEY_RATE_LIMIT_REFRESH_PER_IP = "security.rate_limit.refresh_per_ip_per_minute";
    String KEY_RATE_LIMIT_ONBOARDING_PER_IP = "security.rate_limit.onboarding_per_ip_per_hour";
    String KEY_RATE_LIMIT_CHECK_SLUG_PER_IP = "security.rate_limit.check_slug_per_ip_per_minute";
    String KEY_HOUSEKEEPING_EVENT_PUBLICATION_DAYS = "housekeeping.event_publication_retention_days";
    String KEY_HOUSEKEEPING_REFRESH_TOKENS_DAYS = "housekeeping.refresh_tokens_retention_days";
    String KEY_HOUSEKEEPING_MAIL_MESSAGES_DAYS = "housekeeping.mail_messages_retention_days";
    String KEY_HOUSEKEEPING_PASSWORD_RESET_TOKENS_DAYS = "housekeeping.password_reset_tokens_retention_days";

    List<PlatformSettingDto> findAll();

    String getString(String key, String defaultValue);

    long getLong(String key, long defaultValue);

    boolean getBoolean(String key, boolean defaultValue);

    PlatformSettingDto updateSetting(String key, String value, UUID platformAdminId);

    void invalidateCache();
}
