package com.restaurant.app.modules.finance.internal.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

interface RefundRecordRepository extends JpaRepository<RefundRecordEntity, UUID> {

    List<RefundRecordEntity> findByTenantIdAndShiftIdOrderByCreatedAtDesc(UUID tenantId, UUID shiftId);
}
