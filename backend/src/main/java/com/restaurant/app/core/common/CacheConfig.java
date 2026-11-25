package com.restaurant.app.core.common;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCache;
import org.springframework.cache.support.SimpleCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;
import java.util.List;

/**
 * Configuración centralizada de caché selectivo multi-tenant sobre Caffeine (W-TinyLFU).
 * Todos los cachés tienen tamaño máximo acotado, TTL corto y {@code recordStats()} habilitado.
 * Prohibido cachear stock/Kardex, cupos de turno en vivo, órdenes o caja.
 */
@Configuration
@EnableCaching
public class CacheConfig {

    public static final String CACHE_PLATFORM_SETTINGS = "platformSettings";
    public static final String CACHE_SYSTEM_PARAMETERS = "systemParameters";
    public static final String CACHE_TENANT_ENTITLEMENTS = "tenantEntitlements";
    public static final String CACHE_BRANCH_OWNERSHIP = "branchOwnership";
    public static final String CACHE_TENANT_CONFIG = "tenantConfig";
    public static final String CACHE_BRANCH_CONFIG = "branchConfig";
    public static final String CACHE_ROLE_PERMISSIONS = "rolePermissions";
    public static final String CACHE_CATALOG_ACTIVE_MENU = "catalogActiveMenu";
    public static final String CACHE_CATALOG_ACTIVE_COMBOS = "catalogActiveCombos";
    public static final String CACHE_CATALOG_MODIFIER_GROUPS = "catalogModifierGroups";
    public static final String CACHE_CATALOG_BASE_COSTS = "catalogBaseCosts";

    @Bean
    public CacheManager cacheManager() {
        SimpleCacheManager manager = new SimpleCacheManager();
        manager.setCaches(List.of(
            buildCache(CACHE_PLATFORM_SETTINGS, 200, Duration.ofMinutes(10)),
            buildCache(CACHE_SYSTEM_PARAMETERS, 5_000, Duration.ofMinutes(5)),
            buildCache(CACHE_TENANT_ENTITLEMENTS, 2_000, Duration.ofMinutes(2)),
            buildCache(CACHE_BRANCH_OWNERSHIP, 5_000, Duration.ofMinutes(5)),
            buildCache(CACHE_TENANT_CONFIG, 5_000, Duration.ofMinutes(5)),
            buildCache(CACHE_BRANCH_CONFIG, 5_000, Duration.ofMinutes(5)),
            buildCache(CACHE_ROLE_PERMISSIONS, 2_000, Duration.ofMinutes(5)),
            buildCache(CACHE_CATALOG_ACTIVE_MENU, 2_000, Duration.ofMinutes(3)),
            buildCache(CACHE_CATALOG_ACTIVE_COMBOS, 2_000, Duration.ofMinutes(3)),
            buildCache(CACHE_CATALOG_MODIFIER_GROUPS, 2_000, Duration.ofMinutes(3)),
            buildCache(CACHE_CATALOG_BASE_COSTS, 2_000, Duration.ofMinutes(3))
        ));
        return manager;
    }

    private static CaffeineCache buildCache(String name, long maxSize, Duration ttl) {
        return new CaffeineCache(
            name,
            Caffeine.newBuilder()
                .maximumSize(maxSize)
                .expireAfterWrite(ttl)
                .recordStats()
                .build()
        );
    }
}
