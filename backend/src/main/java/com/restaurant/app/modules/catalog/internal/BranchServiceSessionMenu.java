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
@Table(name = "branch_service_session_menus")
@IdClass(BranchServiceSessionMenu.IdKey.class)
class BranchServiceSessionMenu {

    @Id
    @Column(name = "session_id", nullable = false)
    private UUID sessionId;

    @Id
    @Column(name = "daily_menu_id", nullable = false)
    private UUID dailyMenuId;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder = 0;

    protected BranchServiceSessionMenu() {}

    BranchServiceSessionMenu(UUID sessionId, UUID dailyMenuId, int sortOrder) {
        this.sessionId = sessionId;
        this.dailyMenuId = dailyMenuId;
        this.sortOrder = sortOrder;
    }

    public UUID getSessionId() {
        return sessionId;
    }

    public UUID getDailyMenuId() {
        return dailyMenuId;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public static class IdKey implements Serializable {
        private UUID sessionId;
        private UUID dailyMenuId;

        public IdKey() {}

        public IdKey(UUID sessionId, UUID dailyMenuId) {
            this.sessionId = sessionId;
            this.dailyMenuId = dailyMenuId;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof IdKey other)) return false;
            return Objects.equals(sessionId, other.sessionId)
                && Objects.equals(dailyMenuId, other.dailyMenuId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(sessionId, dailyMenuId);
        }
    }
}
