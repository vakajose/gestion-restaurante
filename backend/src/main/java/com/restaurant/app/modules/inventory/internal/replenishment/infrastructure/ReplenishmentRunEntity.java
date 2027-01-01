package com.restaurant.app.modules.inventory.internal.replenishment.infrastructure;

import com.restaurant.app.modules.inventory.internal.replenishment.domain.ReplenishmentRun;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "counter_replenishments")
class ReplenishmentRunEntity {

    /** Una sola por jornada. */
    @Id
    @Column(name = "service_session_id")
    private UUID serviceSessionId;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "branch_id", nullable = false)
    private UUID branchId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 10)
    private ReplenishmentRun.Status status;

    @Column(name = "decided_by", nullable = false)
    private UUID decidedBy;

    @Column(name = "decided_at", nullable = false)
    private Instant decidedAt;

    @Column(name = "products", nullable = false)
    private int products;

    @Column(name = "units", nullable = false, precision = 12, scale = 4)
    private BigDecimal units;

    protected ReplenishmentRunEntity() {
    }

    static ReplenishmentRunEntity of(ReplenishmentRun run) {
        ReplenishmentRunEntity entity = new ReplenishmentRunEntity();
        entity.serviceSessionId = run.serviceSessionId();
        entity.tenantId = run.tenantId();
        entity.branchId = run.branchId();
        entity.status = run.status();
        entity.decidedBy = run.decidedBy();
        entity.decidedAt = run.decidedAt();
        entity.products = run.products();
        entity.units = run.units();
        return entity;
    }

    ReplenishmentRun toDomain() {
        return new ReplenishmentRun(
            tenantId, branchId, serviceSessionId, status, decidedBy, decidedAt, products, units);
    }
}
