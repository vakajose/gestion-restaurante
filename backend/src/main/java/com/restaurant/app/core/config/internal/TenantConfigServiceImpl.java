package com.restaurant.app.core.config.internal;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.restaurant.app.core.common.CacheConfig;
import com.restaurant.app.core.config.TenantSetting;
import com.restaurant.app.core.config.TenantSettingRepository;
import com.restaurant.app.core.config.api.TenantConfigService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCache;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.util.UUID;

@Service
class TenantConfigServiceImpl implements TenantConfigService {

    private static final Logger log = LoggerFactory.getLogger(TenantConfigServiceImpl.class);
    private static final String CACHE_MISS_SENTINEL = "\u0000__MISS__";

    private final TenantSettingRepository repository;
    private final Cache<String, String> cache;

    TenantConfigServiceImpl(TenantSettingRepository repository) {
        this(repository, null);
    }

    @Autowired
    TenantConfigServiceImpl(
        TenantSettingRepository repository,
        ObjectProvider<CacheManager> cacheManagerProvider
    ) {
        this.repository = repository;
        this.cache = resolveCache(cacheManagerProvider);
    }

    @SuppressWarnings("unchecked")
    private static Cache<String, String> resolveCache(ObjectProvider<CacheManager> provider) {
        CacheManager manager = provider != null ? provider.getIfAvailable() : null;
        org.springframework.cache.Cache resolved = manager != null
            ? manager.getCache(CacheConfig.CACHE_TENANT_CONFIG)
            : null;
        if (resolved instanceof CaffeineCache caffeineCache) {
            return (Cache<String, String>) (Cache<?, ?>) caffeineCache.getNativeCache();
        }
        return Caffeine.newBuilder()
            .maximumSize(5_000)
            .expireAfterWrite(Duration.ofMinutes(5))
            .recordStats()
            .build();
    }

    @Override
    @Transactional(readOnly = true)
    public String getString(UUID tenantId, String key, String defaultValue) {
        String val = resolveCachedValue(tenantId, key);
        return val != null ? val : defaultValue;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean getBoolean(UUID tenantId, String key, boolean defaultValue) {
        String val = resolveCachedValue(tenantId, key);
        if (val == null) {
            return defaultValue;
        }
        return Boolean.parseBoolean(val.trim());
    }

    @Override
    @Transactional(readOnly = true)
    public int getInt(UUID tenantId, String key, int defaultValue) {
        String val = resolveCachedValue(tenantId, key);
        if (val == null) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(val.trim());
        } catch (NumberFormatException e) {
            log.warn("Invalid integer setting '{}' for tenant '{}': '{}'. Falling back to default: {}",
                key, tenantId, val, defaultValue);
            return defaultValue;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public double getDouble(UUID tenantId, String key, double defaultValue) {
        String val = resolveCachedValue(tenantId, key);
        if (val == null) {
            return defaultValue;
        }
        try {
            return Double.parseDouble(val.trim());
        } catch (NumberFormatException e) {
            log.warn("Invalid double setting '{}' for tenant '{}': '{}'. Falling back to default: {}",
                key, tenantId, val, defaultValue);
            return defaultValue;
        }
    }

    @Override
    @Transactional
    public void setSetting(UUID tenantId, String key, String value, String valueType, String description) {
        TenantSetting setting = repository.findByTenantIdAndSettingKey(tenantId, key)
            .orElseGet(() -> new TenantSetting(tenantId, key, value, valueType, description));
        setting.setSettingValue(value);
        if (valueType != null) {
            setting.setValueType(valueType);
        }
        if (description != null) {
            setting.setDescription(description);
        }
        repository.save(setting);

        String cacheKey = buildKey(tenantId, key);
        cache.invalidate(cacheKey);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    cache.invalidate(cacheKey);
                }
            });
        }
    }

    private String resolveCachedValue(UUID tenantId, String key) {
        if (tenantId == null || key == null) {
            return null;
        }
        String cacheKey = buildKey(tenantId, key);
        String cached = cache.get(cacheKey, k -> repository.findByTenantIdAndSettingKey(tenantId, key)
            .map(TenantSetting::getSettingValue)
            .orElse(CACHE_MISS_SENTINEL));
        return CACHE_MISS_SENTINEL.equals(cached) ? null : cached;
    }

    private static String buildKey(UUID tenantId, String key) {
        return tenantId + ":" + key;
    }
}
