package com.restaurant.app.core.common;

import com.restaurant.app.core.common.repository.BranchRepository;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.UUID;

/**
 * Caché selectiva para validar pertenencia de sucursal a un tenant en {@code JwtAuthenticationFilter}
 * sin hidratar la entidad {@code Branch} ni impactar en cada petición HTTP.
 */
@Service
public class BranchOwnershipCacheService {

    private final BranchRepository branchRepository;
    private final CacheEvictionSupport cacheEvictionSupport;

    public BranchOwnershipCacheService(
        BranchRepository branchRepository,
        CacheEvictionSupport cacheEvictionSupport
    ) {
        this.branchRepository = branchRepository;
        this.cacheEvictionSupport = cacheEvictionSupport;
    }

    @Cacheable(
        cacheNames = CacheConfig.CACHE_BRANCH_OWNERSHIP,
        key = "#tenantId + ':' + #branchId",
        condition = "#tenantId != null && #branchId != null",
        sync = true
    )
    public boolean existsInTenant(UUID tenantId, UUID branchId) {
        if (tenantId == null || branchId == null) {
            return false;
        }
        return branchRepository.existsByTenantIdAndId(tenantId, branchId);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onBranchChanged(BranchChangedEvent event) {
        if (event == null || event.tenantId() == null) {
            return;
        }
        if (event.branchId() != null) {
            cacheEvictionSupport.evictKey(
                CacheConfig.CACHE_BRANCH_OWNERSHIP,
                event.tenantId() + ":" + event.branchId()
            );
        } else {
            cacheEvictionSupport.evictByPrefix(
                CacheConfig.CACHE_BRANCH_OWNERSHIP,
                event.tenantId() + ":"
            );
        }
    }
}
