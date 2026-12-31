package com.restaurant.app.modules.subscriptions.internal.disciplines.infrastructure;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalTime;
import java.util.UUID;

@Entity
@Table(name = "customer_subscription_schedules")
class ContractScheduleEntity {

    @Id
    UUID id = UUID.randomUUID();

    @Column(name = "tenant_id", nullable = false)
    UUID tenantId;

    @Column(name = "subscription_id", nullable = false)
    UUID subscriptionId;

    @Column(name = "discipline_id", nullable = false)
    UUID disciplineId;

    @Column(name = "shift_template_id")
    UUID shiftTemplateId;

    @Column(name = "preferred_start_time")
    LocalTime from;

    @Column(name = "preferred_end_time")
    LocalTime to;

    @Column(name = "days_of_week_mask", nullable = false)
    int daysMask;

    @Column(name = "space_id")
    UUID spaceId;

    @Column(name = "updated_at", nullable = false)
    Instant updatedAt = Instant.now();

    @Column(name = "updated_by")
    UUID updatedBy;
}
