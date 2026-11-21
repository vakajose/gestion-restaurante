package com.restaurant.app.modules.catalog.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "daily_menu_default_days")
@IdClass(DailyMenuDefaultDay.IdKey.class)
class DailyMenuDefaultDay {

    @Id
    @Column(name = "daily_menu_id", nullable = false)
    private UUID dailyMenuId;

    @Id
    @Column(name = "day_of_week", nullable = false, length = 20)
    private String dayOfWeek;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "branch_id")
    private UUID branchId;

    protected DailyMenuDefaultDay() {}

    DailyMenuDefaultDay(UUID dailyMenuId, UUID tenantId, UUID branchId, String dayOfWeek) {
        this.dailyMenuId = dailyMenuId;
        this.tenantId = tenantId;
        this.branchId = branchId;
        this.dayOfWeek = dayOfWeek;
    }

    public UUID getDailyMenuId() {
        return dailyMenuId;
    }

    public String getDayOfWeek() {
        return dayOfWeek;
    }

    public UUID getTenantId() {
        return tenantId;
    }

    public UUID getBranchId() {
        return branchId;
    }

    public static class IdKey implements Serializable {
        private UUID dailyMenuId;
        private String dayOfWeek;

        public IdKey() {}

        public IdKey(UUID dailyMenuId, String dayOfWeek) {
            this.dailyMenuId = dailyMenuId;
            this.dayOfWeek = dayOfWeek;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof IdKey other)) return false;
            return Objects.equals(dailyMenuId, other.dailyMenuId)
                && Objects.equals(dayOfWeek, other.dayOfWeek);
        }

        @Override
        public int hashCode() {
            return Objects.hash(dailyMenuId, dayOfWeek);
        }
    }
}
