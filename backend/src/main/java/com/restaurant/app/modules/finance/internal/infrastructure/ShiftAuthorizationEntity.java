package com.restaurant.app.modules.finance.internal.infrastructure;

import com.restaurant.app.modules.finance.internal.domain.AuthorizationStatus;
import com.restaurant.app.modules.finance.internal.domain.Decision;
import com.restaurant.app.modules.finance.internal.domain.ShiftAuthorization;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "shift_authorizations")
class ShiftAuthorizationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "branch_id", nullable = false)
    private UUID branchId;

    @Column(name = "cash_shift_id")
    private UUID cashShiftId;

    @Column(name = "request_type", nullable = false, length = 30)
    private String requestType;

    @Column(name = "reference_id")
    private UUID referenceId;

    @Column(name = "requested_by", nullable = false)
    private UUID requestedBy;

    @Column(name = "amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal amount = BigDecimal.ZERO;

    @Column(name = "status", nullable = false, length = 20)
    private String status = "PENDING";

    @Column(name = "justification", columnDefinition = "TEXT")
    private String justification;

    @Column(name = "decided_by")
    private UUID decidedBy;

    @Column(name = "decision_notes", columnDefinition = "TEXT")
    private String decisionNotes;

    @Column(name = "decision_channel", length = 30)
    private String decisionChannel;

    @Column(name = "refund_source", length = 20)
    private String refundSource;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "payload_json")
    private Map<String, Object> payload;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "decided_at")
    private Instant decidedAt;

    ShiftAuthorizationEntity() {}

    ShiftAuthorizationEntity(ShiftAuthorization.Request request) {
        tenantId = request.tenantId();
        branchId = request.branchId();
        cashShiftId = request.cashShiftId();
        requestType = request.type();
        referenceId = request.referenceId();
        requestedBy = request.requestedBy();
        amount = request.amount();
        justification = request.justification();
        payload = request.payload() == null ? null : new HashMap<>(request.payload());
        createdAt = request.createdAt();
    }

    void copyDecision(AuthorizationStatus newStatus, Decision decision) {
        status = newStatus.name();
        decidedBy = decision.by();
        decisionNotes = decision.notes();
        decisionChannel = decision.channel();
        refundSource = decision.refundSource();
        decidedAt = decision.at();
    }

    ShiftAuthorization toDomain() {
        return ShiftAuthorization.restore(
            id,
            new ShiftAuthorization.Request(
                tenantId, branchId, cashShiftId, requestType, referenceId, requestedBy, amount, justification, payload,
                createdAt
            ),
            AuthorizationStatus.valueOf(status),
            new Decision(decidedBy, decisionNotes, decisionChannel, decidedAt, refundSource)
        );
    }
}
