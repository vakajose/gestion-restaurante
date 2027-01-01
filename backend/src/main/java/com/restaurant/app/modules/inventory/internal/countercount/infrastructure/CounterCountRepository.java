package com.restaurant.app.modules.inventory.internal.countercount.infrastructure;

import com.restaurant.app.modules.inventory.internal.countercount.domain.CounterCountStatus;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface CounterCountRepository extends JpaRepository<CounterCountEntity, UUID> {

    Optional<CounterCountEntity> findByTenantIdAndShiftId(UUID tenantId, UUID shiftId);

    List<CounterCountEntity> findByTenantIdAndShiftIdIn(UUID tenantId, Collection<UUID> shiftIds);

    Optional<CounterCountEntity> findFirstByTenantIdAndWarehouseIdAndConfirmedAtNotNullOrderByConfirmedAtDesc(
        UUID tenantId, UUID warehouseId);

    @Query("""
        SELECT c FROM CounterCountEntity c
        WHERE c.tenantId = :tenantId AND c.warehouseId = :warehouseId
          AND (c.confirmedAt IS NULL OR c.confirmedAt > :confirmedAt)
        """)
    List<CounterCountEntity> findFollowing(
        @Param("tenantId") UUID tenantId,
        @Param("warehouseId") UUID warehouseId,
        @Param("confirmedAt") Instant confirmedAt);

    List<CounterCountEntity> findByTenantIdAndWarehouseIdAndStatusAndConfirmedAtAfter(
        UUID tenantId, UUID warehouseId, CounterCountStatus status, Instant confirmedAt);
}
