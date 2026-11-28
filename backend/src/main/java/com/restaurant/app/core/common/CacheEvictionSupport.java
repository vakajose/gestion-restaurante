package com.restaurant.app.core.common;

import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCache;
import org.springframework.stereotype.Component;

import java.util.function.Predicate;

/**
 * Utilidad centralizada para desalojo selectivo de claves o prefijos por tenant/branch en Caffeine.
 * Evita explícitamente el uso de {@code allEntries = true} en cachés multi-tenant.
 */
@Component
public class CacheEvictionSupport {

    private final CacheManager cacheManager;

    public CacheEvictionSupport(CacheManager cacheManager) {
        this.cacheManager = cacheManager;
    }

    public void evictKey(String cacheName, Object key) {
        if (cacheName == null || key == null) {
            return;
        }
        Cache cache = cacheManager.getCache(cacheName);
        if (cache != null) {
            cache.evict(key);
        }
    }

    public void evictByPrefix(String cacheName, String prefix) {
        if (cacheName == null || prefix == null || prefix.isEmpty()) {
            return;
        }
        evictMatching(cacheName, key -> key.startsWith(prefix));
    }

    public void evictMatching(String cacheName, Predicate<String> keyPredicate) {
        if (cacheName == null || keyPredicate == null) {
            return;
        }
        Cache cache = cacheManager.getCache(cacheName);
        if (cache instanceof CaffeineCache caffeineCache) {
            caffeineCache.getNativeCache().asMap().keySet()
                .removeIf(k -> k != null && keyPredicate.test(k.toString()));
        }
    }
}
