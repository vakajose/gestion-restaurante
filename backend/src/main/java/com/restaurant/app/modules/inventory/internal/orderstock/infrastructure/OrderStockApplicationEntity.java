package com.restaurant.app.modules.inventory.internal.orderstock.infrastructure;

import com.restaurant.app.modules.inventory.internal.orderstock.domain.OrderRef;
import com.restaurant.app.modules.inventory.internal.orderstock.domain.OrderStockApplication;
import com.restaurant.app.modules.inventory.internal.orderstock.domain.StockOperation;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "order_stock_applications", uniqueConstraints =
    @UniqueConstraint(name = "uq_order_stock_operation", columnNames = {"tenant_id", "order_id", "operation"}))
class OrderStockApplicationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Column(name = "branch_id", nullable = false, updatable = false)
    private UUID branchId;

    @Column(name = "order_id", nullable = false, updatable = false)
    private UUID orderId;

    @Column(name = "ticket_number", updatable = false, length = 50)
    private String ticketNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "operation", nullable = false, updatable = false, length = 20)
    private StockOperation operation;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;

    @Column(name = "applied_at", nullable = false, updatable = false)
    private Instant appliedAt;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "order_stock_application_lines", joinColumns = @JoinColumn(name = "application_id"))
    private List<StockLineRow> lines = new ArrayList<>();

    protected OrderStockApplicationEntity() {
    }

    OrderStockApplicationEntity(OrderStockApplication application) {
        this.tenantId = application.order().tenantId();
        this.branchId = application.order().branchId();
        this.orderId = application.order().orderId();
        this.ticketNumber = application.order().ticketNumber();
        this.operation = application.operation();
        this.occurredAt = application.occurredAt();
        this.appliedAt = application.appliedAt();
        application.lines().forEach(line -> this.lines.add(StockLineRow.of(line)));
    }

    OrderStockApplication toDomain() {
        return new OrderStockApplication(
            new OrderRef(tenantId, branchId, orderId, ticketNumber),
            operation,
            occurredAt,
            appliedAt,
            lines.stream().map(StockLineRow::toDomain).toList()
        );
    }
}
