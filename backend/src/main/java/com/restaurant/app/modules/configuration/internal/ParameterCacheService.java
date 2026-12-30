package com.restaurant.app.modules.configuration.internal;

import com.github.benmanes.caffeine.cache.Caffeine;
import com.restaurant.app.core.common.CacheConfig;
import com.restaurant.app.modules.configuration.api.ParameterScope;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCache;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

@Service
class ParameterCacheService {

    private final Cache springCache;
    private final com.github.benmanes.caffeine.cache.Cache<String, String> nativeCache;
    private final AtomicLong generation = new AtomicLong(0);

    ParameterCacheService() {
        this.springCache = null;
        this.nativeCache = Caffeine.newBuilder()
            .maximumSize(5_000)
            .expireAfterWrite(Duration.ofMinutes(5))
            .recordStats()
            .build();
    }

    @Autowired
    ParameterCacheService(ObjectProvider<CacheManager> cacheManagerProvider) {
        CacheManager manager = cacheManagerProvider != null ? cacheManagerProvider.getIfAvailable() : null;
        Cache resolved = manager != null ? manager.getCache(CacheConfig.CACHE_SYSTEM_PARAMETERS) : null;
        if (resolved instanceof CaffeineCache caffeineCache) {
            this.springCache = caffeineCache;
            @SuppressWarnings("unchecked")
            com.github.benmanes.caffeine.cache.Cache<String, String> casted =
                (com.github.benmanes.caffeine.cache.Cache<String, String>) (com.github.benmanes.caffeine.cache.Cache<?, ?>) caffeineCache.getNativeCache();
            this.nativeCache = casted;
        } else {
            this.springCache = resolved;
            this.nativeCache = Caffeine.newBuilder()
                .maximumSize(5_000)
                .expireAfterWrite(Duration.ofMinutes(5))
                .recordStats()
                .build();
        }
    }

    private String buildKey(UUID tenantId, UUID branchId, String key) {
        String t = tenantId != null ? tenantId.toString() : "GLOBAL";
        String b = branchId != null ? branchId.toString() : "NONE";
        return t + ":" + b + ":" + key.toLowerCase();
    }

    public Optional<String> get(UUID tenantId, UUID branchId, String key) {
        if (key == null) {
            return Optional.empty();
        }
        String cacheKey = buildKey(tenantId, branchId, key);
        if (springCache != null && !(springCache instanceof CaffeineCache)) {
            return Optional.ofNullable(springCache.get(cacheKey, String.class));
        }
        return Optional.ofNullable(nativeCache.getIfPresent(cacheKey));
    }

    public long currentGeneration() {
        return generation.get();
    }

    public void put(UUID tenantId, UUID branchId, String key, String value) {
        if (key != null && value != null) {
            String cacheKey = buildKey(tenantId, branchId, key);
            if (springCache != null && !(springCache instanceof CaffeineCache)) {
                springCache.put(cacheKey, value);
            } else {
                nativeCache.put(cacheKey, value);
            }
        }
    }

    public void putIfGenerationMatches(UUID tenantId, UUID branchId, String key, String value, long expectedGeneration) {
        if (generation.get() == expectedGeneration) {
            put(tenantId, branchId, key, value);
        }
    }

    public void evict(UUID tenantId, UUID branchId, String key) {
        generation.incrementAndGet();
        if (key != null) {
            String cacheKey = buildKey(tenantId, branchId, key);
            if (springCache != null && !(springCache instanceof CaffeineCache)) {
                springCache.evict(cacheKey);
            } else {
                nativeCache.invalidate(cacheKey);
            }
        }
    }

    public void evictForParameter(String key, ParameterScope scope, UUID tenantId, UUID branchId) {
        generation.incrementAndGet();
        if (key == null) {
            return;
        }
        String normalizedKey = key.toLowerCase();

        if (scope == ParameterScope.BRANCH && branchId != null) {
            nativeCache.invalidate(buildKey(tenantId, branchId, key));
        } else if (scope == ParameterScope.TENANT && tenantId != null) {
            String tenantPrefix = tenantId.toString() + ":";
            String keySuffix = ":" + normalizedKey;
            nativeCache.asMap().keySet().removeIf(k -> k.startsWith(tenantPrefix) && k.endsWith(keySuffix));
        } else {
            String keySuffix = ":" + normalizedKey;
            nativeCache.asMap().keySet().removeIf(k -> k.endsWith(keySuffix));
        }
    }

    public void clear() {
        generation.incrementAndGet();
        if (springCache != null && !(springCache instanceof CaffeineCache)) {
            springCache.clear();
        }
        nativeCache.invalidateAll();
    }

    public long size() {
        nativeCache.cleanUp();
        return nativeCache.estimatedSize();
    }
}
