package com.restaurant.app.modules.inventory.internal.countercount.infrastructure;

import com.restaurant.app.modules.inventory.internal.countercount.domain.CounterCount;
import com.restaurant.app.modules.inventory.internal.countercount.domain.CounterCountStatus;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.BatchSize;

@Entity
@Table(name = "counter_counts", uniqueConstraints = {
    @UniqueConstraint(name = "uq_counter_counts_shift", columnNames = {"tenant_id", "shift_id"})
})
class CounterCountEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Column(name = "branch_id", nullable = false, updatable = false)
    private UUID branchId;

    @Column(name = "warehouse_id", nullable = false, updatable = false)
    private UUID warehouseId;

    @Column(name = "shift_id", nullable = false, updatable = false)
    private UUID shiftId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 15)
    private CounterCountStatus status;

    @Column(name = "opened_at", nullable = false, updatable = false)
    private Instant openedAt;

    @Column(name = "verified_at")
    private Instant verifiedAt;

    @Column(name = "verified_by")
    private UUID verifiedBy;

    @Column(name = "confirmed_at")
    private Instant confirmedAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    @ElementCollection
    @BatchSize(size = 100)
    @CollectionTable(name = "counter_count_lines", joinColumns = @JoinColumn(name = "count_id"))
    private List<CounterCountLineRow> lines = new ArrayList<>();

    CounterCountEntity() {
    }

    void copyFrom(CounterCount.Snapshot state) {
        tenantId = state.tenantId();
        branchId = state.branchId();
        warehouseId = state.warehouseId();
        shiftId = state.shiftId();
        status = state.status();
        openedAt = state.openedAt();
        verifiedAt = state.verifiedAt();
        verifiedBy = state.verifiedBy();
        confirmedAt = state.confirmedAt();
        List<CounterCountLineRow> rows = state.lines().stream().map(CounterCountLineRow::of).toList();
        if (!rows.equals(lines)) {
            lines.clear();
            lines.addAll(rows);
        }
    }

    CounterCount toDomain() {
        return CounterCount.restore(new CounterCount.Snapshot(
            id, tenantId, branchId, warehouseId, shiftId, status, openedAt, verifiedAt, verifiedBy, confirmedAt,
            lines.stream().map(CounterCountLineRow::toDomain).toList()));
    }
}
