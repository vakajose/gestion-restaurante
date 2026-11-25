package com.restaurant.app.modules.catalog.internal;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.restaurant.app.core.common.CacheConfig;
import com.restaurant.app.core.inventory.api.InventoryCostChangedEvent;
import com.restaurant.app.modules.catalog.api.ComboDto;
import com.restaurant.app.modules.catalog.api.DishPriceDto;
import com.restaurant.app.modules.catalog.api.ModifierGroupDto;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCache;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Soporte de caché selectivo multi-tenant para lecturas base del catálogo sobre Caffeine.
 * Garantiza:
 * - Solo DTOs/Records y colecciones inmutables.
 * - Claves obligatorias por {@code tenantId} / {@code branchId}.
 * - Invalidación selectiva por prefijo en {@code AFTER_COMMIT} (prohibido {@code allEntries = true}).
 * - Exclusión estricta de cupos de turno en vivo, stock/Kardex, caja u órdenes.
 */
@Service
class CatalogCacheSupport {

    private final Cache<String, List<DishPriceDto>> activeMenuCache;
    private final Cache<String, List<ComboDto>> activeCombosCache;
    private final Cache<String, List<ModifierGroupDto>> modifierGroupsCache;
    private final Cache<String, Map<UUID, BigDecimal>> baseCostsCache;

    CatalogCacheSupport() {
        this(null);
    }

    @Autowired
    CatalogCacheSupport(ObjectProvider<CacheManager> cacheManagerProvider) {
        CacheManager manager = cacheManagerProvider != null ? cacheManagerProvider.getIfAvailable() : null;
        this.activeMenuCache = resolveCache(manager, CacheConfig.CACHE_CATALOG_ACTIVE_MENU, 2_000, Duration.ofMinutes(3));
        this.activeCombosCache = resolveCache(manager, CacheConfig.CACHE_CATALOG_ACTIVE_COMBOS, 2_000, Duration.ofMinutes(3));
        this.modifierGroupsCache = resolveCache(manager, CacheConfig.CACHE_CATALOG_MODIFIER_GROUPS, 2_000, Duration.ofMinutes(3));
        this.baseCostsCache = resolveCache(manager, CacheConfig.CACHE_CATALOG_BASE_COSTS, 2_000, Duration.ofMinutes(3));
    }

    @SuppressWarnings("unchecked")
    private static <V> Cache<String, V> resolveCache(
        CacheManager manager,
        String cacheName,
        long maxSize,
        Duration ttl
    ) {
        org.springframework.cache.Cache springCache = manager != null ? manager.getCache(cacheName) : null;
        if (springCache instanceof CaffeineCache caffeineCache) {
            return (Cache<String, V>) (Cache<?, ?>) caffeineCache.getNativeCache();
        }
        return Caffeine.newBuilder()
            .maximumSize(maxSize)
            .expireAfterWrite(ttl)
            .recordStats()
            .build();
    }

    List<DishPriceDto> getOrLoadCatalogDishes(UUID tenantId, UUID branchId, Supplier<List<DishPriceDto>> loader) {
        String key = tenantId + ":" + branchId;
        return activeMenuCache.get(key, k -> List.copyOf(loader.get()));
    }

    List<ComboDto> getOrLoadActiveCombos(UUID tenantId, UUID branchId, Supplier<List<ComboDto>> loader) {
        String key = tenantId + ":" + branchId;
        return activeCombosCache.get(key, k -> List.copyOf(loader.get()));
    }

    List<ModifierGroupDto> getOrLoadModifierGroups(UUID tenantId, Supplier<List<ModifierGroupDto>> loader) {
        String key = tenantId.toString();
        return modifierGroupsCache.get(key, k -> List.copyOf(loader.get()));
    }

    Map<UUID, BigDecimal> getOrLoadBaseCosts(UUID tenantId, UUID branchId, Supplier<Map<UUID, BigDecimal>> loader) {
        String key = tenantId + ":" + (branchId != null ? branchId.toString() : "ALL");
        return baseCostsCache.get(key, k -> Map.copyOf(loader.get()));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    void onCatalogInvalidated(CatalogCacheInvalidatedEvent event) {
        if (event == null || event.tenantId() == null) {
            return;
        }
        evictTenantOrBranch(event.tenantId(), event.branchId());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    void onInventoryCostChanged(InventoryCostChangedEvent event) {
        if (event == null || event.tenantId() == null) {
            return;
        }
        if (event.branchId() != null) {
            baseCostsCache.invalidate(event.tenantId() + ":" + event.branchId());
            baseCostsCache.invalidate(event.tenantId() + ":ALL");
        } else {
            evictByPrefix(baseCostsCache, event.tenantId() + ":");
        }
    }

    void evictTenantOrBranch(UUID tenantId, UUID branchId) {
        if (tenantId == null) {
            return;
        }
        String tenantPrefix = tenantId + ":";
        if (branchId != null) {
            String exactKey = tenantPrefix + branchId;
            activeMenuCache.invalidate(exactKey);
            activeCombosCache.invalidate(exactKey);
            baseCostsCache.invalidate(exactKey);
            baseCostsCache.invalidate(tenantPrefix + "ALL");
        } else {
            evictByPrefix(activeMenuCache, tenantPrefix);
            evictByPrefix(activeCombosCache, tenantPrefix);
            evictByPrefix(baseCostsCache, tenantPrefix);
        }
        modifierGroupsCache.invalidate(tenantId.toString());
    }

    private static void evictByPrefix(Cache<String, ?> cache, String prefix) {
        cache.asMap().keySet().removeIf(k -> k.startsWith(prefix));
    }
}
