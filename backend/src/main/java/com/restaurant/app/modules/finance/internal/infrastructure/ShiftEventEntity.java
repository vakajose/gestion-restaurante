package com.restaurant.app.modules.finance.internal.infrastructure;

import com.restaurant.app.modules.finance.internal.domain.CashShift;
import com.restaurant.app.modules.finance.internal.domain.ShiftEvent;
import com.restaurant.app.modules.finance.internal.domain.ShiftEventType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "shift_events")
class ShiftEventEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "branch_id", nullable = false)
    private UUID branchId;

    @Column(name = "shift_id", nullable = false)
    private UUID shiftId;

    @Column(name = "event_type", nullable = false, length = 30)
    private String eventType;

    @Column(name = "actor_id")
    private UUID actorId;

    @Column(name = "reason")
    private String reason;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    ShiftEventEntity() {
    }

    ShiftEventEntity(CashShift shift, UUID shiftId, ShiftEvent event) {
        this.tenantId = shift.tenantId();
        this.branchId = shift.branchId();
        this.shiftId = shiftId;
        this.eventType = event.type().name();
        this.actorId = event.actorId();
        this.reason = event.reason();
        this.occurredAt = event.occurredAt();
    }

    ShiftEvent toDomain() {
        return new ShiftEvent(ShiftEventType.valueOf(eventType), actorId, reason, occurredAt);
    }
}
