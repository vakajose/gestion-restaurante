package com.restaurant.app.modules.inventory.internal.orderstock.infrastructure;

import com.restaurant.app.modules.inventory.internal.orderstock.domain.StockOperation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

interface OrderStockApplicationRepository extends JpaRepository<OrderStockApplicationEntity, UUID> {

    Optional<OrderStockApplicationEntity> findByTenantIdAndOrderIdAndOperation(
        UUID tenantId, UUID orderId, StockOperation operation);

    @Query("""
        SELECT COUNT(a) > 0 FROM OrderStockApplicationEntity a JOIN a.lines line
        WHERE a.tenantId = :tenantId AND a.branchId = :branchId
          AND a.occurredAt < :moment AND a.appliedAt > :moment
          AND line.outcome = com.restaurant.app.modules.inventory.internal.orderstock.domain.ItemOutcome.APPLIED
          AND line.itemId IN :itemIds
        """)
    boolean existsAppliedLate(
        @Param("tenantId") UUID tenantId,
        @Param("branchId") UUID branchId,
        @Param("itemIds") Set<UUID> itemIds,
        @Param("moment") Instant moment
    );

    @Query("""
        SELECT a.ticketNumber AS ticketNumber, a.occurredAt AS soldAt, item.name AS itemName,
               line.quantity AS quantity, line.countedAt AS countedAt
        FROM OrderStockApplicationEntity a JOIN a.lines line JOIN InventoryItem item ON item.id = line.itemId
        WHERE a.tenantId = :tenantId AND a.branchId = :branchId
          AND a.operation = com.restaurant.app.modules.inventory.internal.orderstock.domain.StockOperation.DEDUCTION
          AND line.outcome = com.restaurant.app.modules.inventory.internal.orderstock.domain.ItemOutcome.COVERED_BY_COUNT
        ORDER BY a.occurredAt DESC, item.name
        """)
    Page<CoveredRow> findCoveredDeductions(
        @Param("tenantId") UUID tenantId,
        @Param("branchId") UUID branchId,
        Pageable pageable
    );

    interface CoveredRow {
        String getTicketNumber();

        Instant getSoldAt();

        String getItemName();

        BigDecimal getQuantity();

        Instant getCountedAt();
    }
}
