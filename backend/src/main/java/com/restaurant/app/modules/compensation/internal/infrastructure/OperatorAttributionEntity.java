package com.restaurant.app.modules.compensation.internal.infrastructure;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "attendance_discipline_attributions",
    uniqueConstraints = @UniqueConstraint(columnNames = {"attendance_log_id", "discipline_id"}))
class OperatorAttributionEntity {

    @Id
    UUID id = UUID.randomUUID();

    @Column(name = "tenant_id", nullable = false)
    UUID tenantId;

    @Column(name = "attendance_log_id", nullable = false)
    UUID attendanceId;

    @Column(name = "discipline_id", nullable = false)
    UUID disciplineId;

    @Column(name = "attributed_by")
    UUID attributedBy;

    @Column(name = "attributed_at", nullable = false)
    Instant attributedAt = Instant.now();

    @Column(name = "notes")
    String notes;
}
