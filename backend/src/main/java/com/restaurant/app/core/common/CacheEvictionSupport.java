package com.restaurant.app.core.common;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCache;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.util.Collection;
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

    @SuppressWarnings("unchecked")
    public static <K, V> com.github.benmanes.caffeine.cache.Cache<K, V> resolveOrFallback(
        ObjectProvider<CacheManager> cacheManagerProvider,
        String cacheName,
        long fallbackMaxSize,
        Duration fallbackTtl
    ) {
        CacheManager manager = cacheManagerProvider != null ? cacheManagerProvider.getIfAvailable() : null;
        Cache resolved = manager != null ? manager.getCache(cacheName) : null;
        if (resolved instanceof CaffeineCache caffeineCache) {
            return (com.github.benmanes.caffeine.cache.Cache<K, V>) (com.github.benmanes.caffeine.cache.Cache<?, ?>) caffeineCache.getNativeCache();
        }
        return Caffeine.newBuilder()
            .maximumSize(fallbackMaxSize)
            .expireAfterWrite(fallbackTtl)
            .recordStats()
            .build();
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

    public void evictKeys(String cacheName, Collection<?> keys) {
        if (cacheName == null || keys == null || keys.isEmpty()) {
            return;
        }
        Cache cache = cacheManager.getCache(cacheName);
        if (cache != null) {
            for (Object key : keys) {
                if (key != null) {
                    cache.evict(key);
                }
            }
        }
    }

    public void runAfterCommit(Runnable action) {
        if (action == null) {
            return;
        }
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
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
