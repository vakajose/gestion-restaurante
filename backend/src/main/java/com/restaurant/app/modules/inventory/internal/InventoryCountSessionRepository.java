package com.restaurant.app.modules.inventory.internal;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

interface InventoryCountSessionRepository extends JpaRepository<InventoryCountSession, UUID> {

    Optional<InventoryCountSession> findByIdAndTenantId(UUID id, UUID tenantId);

    Page<InventoryCountSession> findByTenantIdAndBranchIdOrderByCreatedAtDesc(
        UUID tenantId,
        UUID branchId,
        Pageable pageable
    );

    long countByTenantIdAndBranchId(UUID tenantId, UUID branchId);

    boolean existsByTenantIdAndBranchIdAndSessionCode(UUID tenantId, UUID branchId, String sessionCode);
}
