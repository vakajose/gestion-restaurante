package com.restaurant.app.core.config.internal;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.restaurant.app.core.common.CacheConfig;
import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.config.PlatformSetting;
import com.restaurant.app.core.config.PlatformSettingRepository;
import com.restaurant.app.core.config.api.PlatformSettingDto;
import com.restaurant.app.core.config.api.PlatformSettingsService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCache;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
class PlatformSettingsServiceImpl implements PlatformSettingsService {

    private static final long MIN_UPLOAD_BYTES = 102_400L;     // 100 KB
    private static final long MAX_UPLOAD_BYTES = 10_485_760L;  // 10 MB (techo servlet Tomcat)
    private static final long MIN_PLATFORM_PASSWORD_LEN = 6L;
    private static final long MAX_PLATFORM_PASSWORD_LEN = 64L;

    private final PlatformSettingRepository repository;
    private final Cache<String, PlatformSettingDto> cache;

    PlatformSettingsServiceImpl(PlatformSettingRepository repository) {
        this(repository, null);
    }

    @Autowired
    PlatformSettingsServiceImpl(
        PlatformSettingRepository repository,
        ObjectProvider<CacheManager> cacheManagerProvider
    ) {
        this.repository = repository;
        this.cache = resolveCache(cacheManagerProvider);
    }

    @SuppressWarnings("unchecked")
    private static Cache<String, PlatformSettingDto> resolveCache(ObjectProvider<CacheManager> provider) {
        CacheManager manager = provider != null ? provider.getIfAvailable() : null;
        org.springframework.cache.Cache resolved = manager != null
            ? manager.getCache(CacheConfig.CACHE_PLATFORM_SETTINGS)
            : null;
        if (resolved instanceof CaffeineCache caffeineCache) {
            return (Cache<String, PlatformSettingDto>) (Cache<?, ?>) caffeineCache.getNativeCache();
        }
        return Caffeine.newBuilder()
            .maximumSize(200)
            .expireAfterWrite(Duration.ofMinutes(10))
            .recordStats()
            .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PlatformSettingDto> findAll() {
        return repository.findAll().stream()
            .map(this::toDto)
            .sorted(Comparator.comparing(PlatformSettingDto::key))
            .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public String getString(String key, String defaultValue) {
        Optional<PlatformSettingDto> resolved = resolve(key);
        if (resolved.isEmpty() || resolved.get().value() == null || resolved.get().value().isBlank()) {
            return defaultValue;
        }
        return resolved.get().value().trim();
    }

    @Override
    @Transactional(readOnly = true)
    public long getLong(String key, long defaultValue) {
        Optional<PlatformSettingDto> resolved = resolve(key);
        if (resolved.isEmpty() || resolved.get().value() == null || resolved.get().value().isBlank()) {
            return defaultValue;
        }
        try {
            return Long.parseLong(resolved.get().value().trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public boolean getBoolean(String key, boolean defaultValue) {
        Optional<PlatformSettingDto> resolved = resolve(key);
        if (resolved.isEmpty() || resolved.get().value() == null || resolved.get().value().isBlank()) {
            return defaultValue;
        }
        String normalized = resolved.get().value().trim().toLowerCase();
        if ("true".equals(normalized)) {
            return true;
        }
        if ("false".equals(normalized)) {
            return false;
        }
        return defaultValue;
    }

    @Override
    @Transactional
    public PlatformSettingDto updateSetting(String key, String rawValue, UUID platformAdminId) {
        if (key == null || key.isBlank()) {
            throw new BusinessRuleException("La clave de configuración no puede estar vacía");
        }
        String normalizedKey = key.trim();
        String value = rawValue != null ? rawValue.trim() : "";

        PlatformSetting entity = repository.findById(normalizedKey)
            .orElseGet(() -> createDefaultEntityIfKnown(normalizedKey, platformAdminId));

        validateValue(normalizedKey, entity.getValueType(), value);

        entity.setSettingValue(value);
        entity.setUpdatedBy(platformAdminId);
        PlatformSetting saved = repository.save(entity);

        PlatformSettingDto dto = toDto(saved);
        cache.invalidate(normalizedKey);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    cache.put(normalizedKey, dto);
                }

                @Override
                public void afterCompletion(int status) {
                    if (status != STATUS_COMMITTED) {
                        cache.invalidate(normalizedKey);
                    }
                }
            });
        } else {
            cache.put(normalizedKey, dto);
        }
        return dto;
    }

    @Override
    public void invalidateCache() {
        cache.invalidateAll();
    }

    private Optional<PlatformSettingDto> resolve(String key) {
        if (key == null || key.isBlank()) {
            return Optional.empty();
        }
        String normalizedKey = key.trim();
        PlatformSettingDto cached = cache.getIfPresent(normalizedKey);
        if (cached != null) {
            return Optional.of(cached);
        }

        Optional<PlatformSettingDto> fromDb = repository.findById(normalizedKey).map(this::toDto);
        fromDb.ifPresent(dto -> cache.put(normalizedKey, dto));
        return fromDb;
    }

    private PlatformSetting createDefaultEntityIfKnown(String key, UUID adminId) {
        return switch (key) {
            case KEY_STORAGE_PROVIDER -> new PlatformSetting(key, "LOCAL", "STRING", "Proveedor activo de almacenamiento de medios (LOCAL o S3)", adminId);
            case KEY_STORAGE_MAX_FILE_SIZE_BYTES -> new PlatformSetting(key, "1048576", "NUMBER", "Tamaño máximo permitido por imagen subida (bytes)", adminId);
            case KEY_STORAGE_PUBLIC_URL_PREFIX -> new PlatformSetting(key, "/uploads/dishes/", "STRING", "Prefijo público base para construir las URLs de imágenes", adminId);
            case KEY_PLATFORM_PASSWORD_MIN_LENGTH -> new PlatformSetting(key, "12", "NUMBER", "Longitud mínima de contraseña para administradores de plataforma (entre 6 y 64 caracteres)", adminId);
            case KEY_PLATFORM_PASSWORD_REQUIRE_COMPLEXITY -> new PlatformSetting(key, "false", "BOOLEAN", "Exigir al menos una letra mayúscula, un dígito y un símbolo en contraseñas de plataforma", adminId);
            case KEY_RATE_LIMIT_ENABLED -> new PlatformSetting(key, "true", "BOOLEAN", "Activa o desactiva el Rate Limiting adaptativo en autenticación y onboarding", adminId);
            case KEY_RATE_LIMIT_LOGIN_PER_ACCOUNT -> new PlatformSetting(key, "10", "NUMBER", "Máximo de intentos de login por minuto por clave compuesta (IP + tenant/cuenta)", adminId);
            case KEY_RATE_LIMIT_LOGIN_PER_IP -> new PlatformSetting(key, "60", "NUMBER", "Techo amplio de intentos de login por minuto por dirección IP", adminId);
            case KEY_RATE_LIMIT_REFRESH_PER_IP -> new PlatformSetting(key, "120", "NUMBER", "Máximo de renovaciones de sesión (/refresh) por minuto por IP", adminId);
            case KEY_RATE_LIMIT_ONBOARDING_PER_IP -> new PlatformSetting(key, "10", "NUMBER", "Máximo de registros (/onboarding) por hora por IP", adminId);
            case KEY_RATE_LIMIT_CHECK_SLUG_PER_IP -> new PlatformSetting(key, "60", "NUMBER", "Máximo de consultas /check-slug por minuto por IP", adminId);
            case KEY_HOUSEKEEPING_EVENT_PUBLICATION_DAYS -> new PlatformSetting(key, "30", "NUMBER", "Días de retención para eventos completados en event_publication (7 a 365)", adminId);
            case KEY_HOUSEKEEPING_REFRESH_TOKENS_DAYS -> new PlatformSetting(key, "7", "NUMBER", "Días de retención para refresh_tokens y platform_refresh_tokens expirados o revocados (1 a 90)", adminId);
            case KEY_HOUSEKEEPING_MAIL_MESSAGES_DAYS -> new PlatformSetting(key, "90", "NUMBER", "Días de retención para historial terminal de mail_messages e intentos (7 a 365)", adminId);
            case KEY_HOUSEKEEPING_PASSWORD_RESET_TOKENS_DAYS -> new PlatformSetting(key, "7", "NUMBER", "Días de retención para tokens de recuperación de contraseña expirados o usados (1 a 90)", adminId);
            default -> throw new BusinessRuleException("Parámetro de plataforma desconocido: " + key);
        };
    }

    private void validateValue(String key, String valueType, String value) {
        if (value.isBlank()) {
            throw new BusinessRuleException("El valor del parámetro '" + key + "' no puede estar vacío");
        }
        if ("NUMBER".equalsIgnoreCase(valueType)) {
            long parsed;
            try {
                parsed = Long.parseLong(value);
            } catch (NumberFormatException e) {
                throw new BusinessRuleException("El parámetro '" + key + "' requiere un valor numérico entero válido");
            }
            if (KEY_STORAGE_MAX_FILE_SIZE_BYTES.equals(key) && (parsed < MIN_UPLOAD_BYTES || parsed > MAX_UPLOAD_BYTES)) {
                throw new BusinessRuleException(
                    "storage.max_file_size_bytes debe estar entre " + MIN_UPLOAD_BYTES + " bytes (100 KB) y " + MAX_UPLOAD_BYTES + " bytes (10 MB)"
                );
            }
            if (KEY_PLATFORM_PASSWORD_MIN_LENGTH.equals(key)
                && (parsed < MIN_PLATFORM_PASSWORD_LEN || parsed > MAX_PLATFORM_PASSWORD_LEN)) {
                throw new BusinessRuleException(
                    "security.platform_password_min_length debe estar entre "
                        + MIN_PLATFORM_PASSWORD_LEN + " y " + MAX_PLATFORM_PASSWORD_LEN + " caracteres"
                );
            }
            validateRateLimitBounds(key, parsed);
        }
        if ("BOOLEAN".equalsIgnoreCase(valueType)
            && !"true".equalsIgnoreCase(value)
            && !"false".equalsIgnoreCase(value)) {
            throw new BusinessRuleException("El parámetro '" + key + "' requiere 'true' o 'false'");
        }
        if (KEY_STORAGE_PROVIDER.equals(key) && !"LOCAL".equalsIgnoreCase(value) && !"S3".equalsIgnoreCase(value)) {
            throw new BusinessRuleException("storage.active_provider debe ser 'LOCAL' o 'S3'");
        }
    }

    private void validateRateLimitBounds(String key, long parsed) {
        switch (key) {
            case KEY_RATE_LIMIT_LOGIN_PER_ACCOUNT -> assertRange(key, parsed, 1L, 200L);
            case KEY_RATE_LIMIT_LOGIN_PER_IP -> assertRange(key, parsed, 5L, 5000L);
            case KEY_RATE_LIMIT_REFRESH_PER_IP -> assertRange(key, parsed, 10L, 5000L);
            case KEY_RATE_LIMIT_ONBOARDING_PER_IP -> assertRange(key, parsed, 1L, 500L);
            case KEY_RATE_LIMIT_CHECK_SLUG_PER_IP -> assertRange(key, parsed, 5L, 2000L);
            case KEY_HOUSEKEEPING_EVENT_PUBLICATION_DAYS -> assertRange(key, parsed, 7L, 365L);
            case KEY_HOUSEKEEPING_REFRESH_TOKENS_DAYS -> assertRange(key, parsed, 1L, 90L);
            case KEY_HOUSEKEEPING_MAIL_MESSAGES_DAYS -> assertRange(key, parsed, 7L, 365L);
            case KEY_HOUSEKEEPING_PASSWORD_RESET_TOKENS_DAYS -> assertRange(key, parsed, 1L, 90L);
            default -> {
                // Otras claves numéricas ya validadas
            }
        }
    }

    private static void assertRange(String key, long value, long min, long max) {
        if (value < min || value > max) {
            throw new BusinessRuleException(
                "El parámetro '" + key + "' debe estar entre " + min + " y " + max
            );
        }
    }

    private PlatformSettingDto toDto(PlatformSetting entity) {
        return new PlatformSettingDto(
            entity.getSettingKey(),
            entity.getSettingValue(),
            entity.getValueType(),
            entity.getDescription(),
            entity.getUpdatedAt(),
            entity.getUpdatedBy()
        );
    }
}
