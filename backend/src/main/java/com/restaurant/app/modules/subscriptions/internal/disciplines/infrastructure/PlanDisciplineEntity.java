package com.restaurant.app.modules.subscriptions.internal.disciplines.infrastructure;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "membership_plan_disciplines")
class PlanDisciplineEntity {

    @Id
    UUID id = UUID.randomUUID();

    @Column(name = "tenant_id", nullable = false)
    UUID tenantId;

    @Column(name = "plan_id", nullable = false)
    UUID planId;

    @Column(name = "discipline_id", nullable = false)
    UUID disciplineId;

    @Column(name = "space_id")
    UUID spaceId;

    @Column(name = "schedule_enforcement_mode", nullable = false, length = 20)
    String scheduleMode;

    @Column(name = "daily_limit")
    Integer dailyLimit;

    @Column(name = "attribution_priority", nullable = false)
    int priority;

    @Column(name = "revenue_weight_pct", nullable = false, precision = 5, scale = 2)
    BigDecimal weightPct;
}
