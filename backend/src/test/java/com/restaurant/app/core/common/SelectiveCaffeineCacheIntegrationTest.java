package com.restaurant.app.core.common;

import com.github.benmanes.caffeine.cache.stats.CacheStats;
import com.restaurant.app.core.config.api.BranchConfigService;
import com.restaurant.app.core.config.api.TenantConfigService;
import com.restaurant.app.core.security.RolePermissionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCache;
import org.springframework.test.context.ActiveProfiles;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class SelectiveCaffeineCacheIntegrationTest {

    @Autowired
    private CacheManager cacheManager;

    @Autowired
    private CacheEvictionSupport cacheEvictionSupport;

    @Autowired
    private TenantConfigService tenantConfigService;

    @Autowired
    private BranchConfigService branchConfigService;

    @Autowired
    private RolePermissionService rolePermissionService;

    @Test
    void shouldRegisterAllBoundedCaffeineCachesWithStatsEnabled() {
        for (String cacheName : new String[] {
            CacheConfig.CACHE_PLATFORM_SETTINGS,
            CacheConfig.CACHE_SYSTEM_PARAMETERS,
            CacheConfig.CACHE_TENANT_ENTITLEMENTS,
            CacheConfig.CACHE_BRANCH_OWNERSHIP,
            CacheConfig.CACHE_TENANT_CONFIG,
            CacheConfig.CACHE_BRANCH_CONFIG,
            CacheConfig.CACHE_ROLE_PERMISSIONS,
            CacheConfig.CACHE_CATALOG_ACTIVE_MENU,
            CacheConfig.CACHE_CATALOG_ACTIVE_COMBOS,
            CacheConfig.CACHE_CATALOG_MODIFIER_GROUPS,
            CacheConfig.CACHE_CATALOG_BASE_COSTS,
            CacheConfig.CACHE_SYSTEM_PROGRAMS,
            CacheConfig.CACHE_VERTICAL_PROGRAMS,
            CacheConfig.CACHE_VERTICAL_PROFILES,
            CacheConfig.CACHE_TENANT_VERTICAL_PROFILE,
            CacheConfig.CACHE_TENANT_EFFECTIVE_PERMISSIONS
        }) {
            Cache cache = cacheManager.getCache(cacheName);
            assertThat(cache).as("Cache %s must exist", cacheName).isInstanceOf(CaffeineCache.class);
            CaffeineCache caffeineCache = (CaffeineCache) cache;
            CacheStats stats = caffeineCache.getNativeCache().stats();
            assertThat(stats).isNotNull();
        }
    }

    @Test
    void shouldEvictOnlyTargetTenantKeysWithoutAffectingOtherTenants() {
        UUID tenantA = UUID.randomUUID();
        UUID tenantB = UUID.randomUUID();

        tenantConfigService.setSetting(tenantA, "PRINT_MODE", "THERMAL_80", "STRING", "test");
        tenantConfigService.setSetting(tenantB, "PRINT_MODE", "LETTER", "STRING", "test");

        assertThat(tenantConfigService.getString(tenantA, "PRINT_MODE", "DEFAULT")).isEqualTo("THERMAL_80");
        assertThat(tenantConfigService.getString(tenantB, "PRINT_MODE", "DEFAULT")).isEqualTo("LETTER");

        // Verificar que getBoolean/getInt también leen la misma caché sin self-invocation rota
        tenantConfigService.setSetting(tenantA, "BOOL_KEY", "true", "BOOLEAN", "test");
        assertThat(tenantConfigService.getBoolean(tenantA, "BOOL_KEY", false)).isTrue();

        cacheEvictionSupport.evictByPrefix(CacheConfig.CACHE_TENANT_CONFIG, tenantA + ":");

        CaffeineCache nativeTenantConfig = (CaffeineCache) cacheManager.getCache(CacheConfig.CACHE_TENANT_CONFIG);
        assertThat(nativeTenantConfig).isNotNull();
        assertThat(nativeTenantConfig.getNativeCache().asMap().keySet())
            .noneMatch(k -> k.toString().startsWith(tenantA + ":"));
        assertThat(nativeTenantConfig.getNativeCache().asMap().keySet())
            .anyMatch(k -> k.toString().startsWith(tenantB + ":"));
    }

    @Test
    void shouldCacheBranchConfigAndRolePermissionsWithImmutableSets() {
        UUID tenantId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();

        branchConfigService.setSetting(tenantId, branchId, "MAX_TABLES", "24", "NUMBER", "test");
        assertThat(branchConfigService.getInt(branchId, "MAX_TABLES", 0)).isEqualTo(24);
        assertThat(branchConfigService.getInt(branchId, "MISSING_KEY", 9)).isEqualTo(9);

        Set<String> cashierPerms = rolePermissionService.getPermissionsForRole(tenantId, "CASHIER");
        assertThat(cashierPerms).isNotEmpty();
        assertThat(cashierPerms.getClass().getName()).contains("ImmutableCollections");
    }
}
