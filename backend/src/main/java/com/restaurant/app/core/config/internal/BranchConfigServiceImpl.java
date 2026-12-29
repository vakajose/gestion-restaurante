package com.restaurant.app.core.config.internal;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.restaurant.app.core.common.CacheConfig;
import com.restaurant.app.core.config.BranchSetting;
import com.restaurant.app.core.config.BranchSettingRepository;
import com.restaurant.app.core.config.api.BranchConfigService;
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
class BranchConfigServiceImpl implements BranchConfigService {

    private static final Logger log = LoggerFactory.getLogger(BranchConfigServiceImpl.class);
    private static final String CACHE_MISS_SENTINEL = "\u0000__MISS__";

    private final BranchSettingRepository repository;
    private final Cache<String, String> cache;

    BranchConfigServiceImpl(BranchSettingRepository repository) {
        this(repository, null);
    }

    @Autowired
    BranchConfigServiceImpl(
        BranchSettingRepository repository,
        ObjectProvider<CacheManager> cacheManagerProvider
    ) {
        this.repository = repository;
        this.cache = resolveCache(cacheManagerProvider);
    }

    @SuppressWarnings("unchecked")
    private static Cache<String, String> resolveCache(ObjectProvider<CacheManager> provider) {
        CacheManager manager = provider != null ? provider.getIfAvailable() : null;
        org.springframework.cache.Cache resolved = manager != null
            ? manager.getCache(CacheConfig.CACHE_BRANCH_CONFIG)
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
    public String getString(UUID branchId, String key, String defaultValue) {
        String val = resolveCachedValue(branchId, key);
        return val != null ? val : defaultValue;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean getBoolean(UUID branchId, String key, boolean defaultValue) {
        String val = resolveCachedValue(branchId, key);
        if (val == null) {
            return defaultValue;
        }
        return Boolean.parseBoolean(val.trim());
    }

    @Override
    @Transactional(readOnly = true)
    public int getInt(UUID branchId, String key, int defaultValue) {
        String val = resolveCachedValue(branchId, key);
        if (val == null) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(val.trim());
        } catch (NumberFormatException e) {
            log.warn("Invalid integer setting '{}' for branch '{}': '{}'. Falling back to default: {}",
                key, branchId, val, defaultValue);
            return defaultValue;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public double getDouble(UUID branchId, String key, double defaultValue) {
        String val = resolveCachedValue(branchId, key);
        if (val == null) {
            return defaultValue;
        }
        try {
            return Double.parseDouble(val.trim());
        } catch (NumberFormatException e) {
            log.warn("Invalid double setting '{}' for branch '{}': '{}'. Falling back to default: {}",
                key, branchId, val, defaultValue);
            return defaultValue;
        }
    }

    @Override
    @Transactional
    public void setSetting(UUID tenantId, UUID branchId, String key, String value, String valueType, String description) {
        BranchSetting setting = repository.findByBranchIdAndSettingKey(branchId, key)
            .orElseGet(() -> new BranchSetting(tenantId, branchId, key, value, valueType, description));
        setting.setSettingValue(value);
        if (valueType != null) {
            setting.setValueType(valueType);
        }
        if (description != null) {
            setting.setDescription(description);
        }
        repository.save(setting);

        String cacheKey = buildKey(branchId, key);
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

    private String resolveCachedValue(UUID branchId, String key) {
        if (branchId == null || key == null) {
            return null;
        }
        String cacheKey = buildKey(branchId, key);
        String cached = cache.get(cacheKey, k -> repository.findByBranchIdAndSettingKey(branchId, key)
            .map(BranchSetting::getSettingValue)
            .orElse(CACHE_MISS_SENTINEL));
        return CACHE_MISS_SENTINEL.equals(cached) ? null : cached;
    }

    private static String buildKey(UUID branchId, String key) {
        return branchId + ":" + key;
    }
}
