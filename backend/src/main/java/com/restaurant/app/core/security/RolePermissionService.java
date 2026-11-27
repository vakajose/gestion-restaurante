package com.restaurant.app.core.security;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.restaurant.app.core.common.CacheConfig;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCache;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class RolePermissionService {

    private final RolePermissionRepository rolePermissionRepository;
    private final Cache<String, Set<String>> permissionCache;

    public RolePermissionService(RolePermissionRepository rolePermissionRepository) {
        this(rolePermissionRepository, null);
    }

    @Autowired
    public RolePermissionService(
        RolePermissionRepository rolePermissionRepository,
        ObjectProvider<CacheManager> cacheManagerProvider
    ) {
        this.rolePermissionRepository = rolePermissionRepository;
        this.permissionCache = resolveCache(cacheManagerProvider);
    }

    @SuppressWarnings("unchecked")
    private static Cache<String, Set<String>> resolveCache(ObjectProvider<CacheManager> provider) {
        CacheManager manager = provider != null ? provider.getIfAvailable() : null;
        org.springframework.cache.Cache resolved = manager != null
            ? manager.getCache(CacheConfig.CACHE_ROLE_PERMISSIONS)
            : null;
        if (resolved instanceof CaffeineCache caffeineCache) {
            return (Cache<String, Set<String>>) (Cache<?, ?>) caffeineCache.getNativeCache();
        }
        return Caffeine.newBuilder()
            .maximumSize(2_000)
            .expireAfterWrite(Duration.ofMinutes(5))
            .recordStats()
            .build();
    }

    @Transactional(readOnly = true)
    public Set<String> getPermissionsForRole(UUID tenantId, String roleCode) {
        if (roleCode == null || roleCode.isBlank()) {
            return Set.of();
        }
        String normalizedRole = roleCode.trim().toUpperCase(Locale.ROOT);
        String cacheKey = buildKey(tenantId, normalizedRole);

        return permissionCache.get(cacheKey, k -> {
            List<String> dbPermissions = rolePermissionRepository.findPermissionsByTenantIdAndRoleCode(tenantId, normalizedRole);
            if (!dbPermissions.isEmpty()) {
                return Set.copyOf(dbPermissions);
            }
            return Set.copyOf(SystemPermissions.getDefaultPermissionsForRole(normalizedRole));
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onRolePermissionsChanged(RolePermissionsChangedEvent event) {
        if (event == null || event.tenantId() == null) {
            return;
        }
        if (event.roleCode() != null && !event.roleCode().isBlank()) {
            permissionCache.invalidate(buildKey(event.tenantId(), event.roleCode().trim().toUpperCase(Locale.ROOT)));
        } else {
            String prefix = event.tenantId() + ":";
            permissionCache.asMap().keySet().removeIf(k -> k.startsWith(prefix));
        }
    }

    private static String buildKey(UUID tenantId, String normalizedRole) {
        return (tenantId != null ? tenantId.toString() : "GLOBAL") + ":" + normalizedRole;
    }
}
