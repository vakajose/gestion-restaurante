package com.restaurant.app.modules.compensation.internal;

import com.restaurant.app.modules.compensation.api.SettlementItemType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

interface StaffSettlementItemRepository extends JpaRepository<StaffSettlementItem, UUID> {

    List<StaffSettlementItem> findBySettlementBatchIdInOrderByShiftDateAscCreatedAtAsc(Collection<UUID> batchIds);

    void deleteBySettlementBatchIdAndItemTypeIn(UUID settlementBatchId, Collection<SettlementItemType> itemTypes);
}
