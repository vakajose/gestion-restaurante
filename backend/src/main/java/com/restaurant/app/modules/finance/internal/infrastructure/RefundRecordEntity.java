package com.restaurant.app.modules.finance.internal.infrastructure;

import com.restaurant.app.modules.finance.internal.domain.Refund;
import com.restaurant.app.modules.finance.internal.domain.RefundMethod;
import com.restaurant.app.modules.finance.internal.domain.RefundSource;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "refund_records", uniqueConstraints = @UniqueConstraint(name = "uq_refund_records_order", columnNames = "order_id"))
class RefundRecordEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "branch_id", nullable = false)
    private UUID branchId;

    @Column(name = "order_id", nullable = false)
    private UUID orderId;

    @Column(name = "ticket_number", nullable = false, length = 30)
    private String ticketNumber;

    @Column(name = "shift_id", nullable = false)
    private UUID shiftId;

    @Column(name = "sale_shift_id")
    private UUID saleShiftId;

    @Column(name = "method", nullable = false, length = 10)
    private String method;

    @Column(name = "source", nullable = false, length = 20)
    private String source;

    @Column(name = "amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(name = "reason", length = 30)
    private String reason;

    @Column(name = "authorization_id")
    private UUID authorizationId;

    @Column(name = "requested_by")
    private UUID requestedBy;

    @Column(name = "authorized_by")
    private UUID authorizedBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    RefundRecordEntity() {
    }

    RefundRecordEntity(Refund refund) {
        tenantId = refund.tenantId();
        branchId = refund.branchId();
        orderId = refund.orderId();
        ticketNumber = refund.ticketNumber();
        shiftId = refund.shiftId();
        saleShiftId = refund.saleShiftId();
        method = refund.method().name();
        source = refund.source().name();
        amount = refund.amount();
        reason = refund.reason();
        authorizationId = refund.authorizationId();
        requestedBy = refund.requestedBy();
        authorizedBy = refund.authorizedBy();
        createdAt = refund.createdAt();
    }

    Refund toDomain() {
        return new Refund(
            id, tenantId, branchId, orderId, ticketNumber, shiftId, saleShiftId, RefundMethod.valueOf(method),
            RefundSource.valueOf(source), amount, reason, authorizationId, requestedBy, authorizedBy, createdAt
        );
    }
}
