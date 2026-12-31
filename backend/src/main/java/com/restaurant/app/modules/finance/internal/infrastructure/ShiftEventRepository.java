package com.restaurant.app.modules.finance.internal.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

interface ShiftEventRepository extends JpaRepository<ShiftEventEntity, UUID> {

    List<ShiftEventEntity> findByTenantIdAndShiftIdOrderByOccurredAtAsc(UUID tenantId, UUID shiftId);
}
