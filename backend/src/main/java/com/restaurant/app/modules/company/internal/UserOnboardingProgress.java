package com.restaurant.app.modules.company.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
    name = "user_onboarding_progress",
    uniqueConstraints = {
        @UniqueConstraint(name = "uq_user_onboarding_progress_tenant_user", columnNames = {"tenant_id", "user_id"})
    }
)
class UserOnboardingProgress {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "completed_steps_json", nullable = false, columnDefinition = "TEXT")
    private String completedStepsJson = "[]";

    @Column(name = "dismissed", nullable = false)
    private boolean dismissed = false;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    UserOnboardingProgress() {
    }

    UserOnboardingProgress(UUID tenantId, UUID userId) {
        this.tenantId = tenantId;
        this.userId = userId;
        this.completedStepsJson = "[]";
        this.dismissed = false;
    }

    UUID getId() {
        return id;
    }

    UUID getTenantId() {
        return tenantId;
    }

    UUID getUserId() {
        return userId;
    }

    String getCompletedStepsJson() {
        return completedStepsJson;
    }

    void setCompletedStepsJson(String completedStepsJson) {
        this.completedStepsJson = completedStepsJson;
    }

    boolean isDismissed() {
        return dismissed;
    }

    void setDismissed(boolean dismissed) {
        this.dismissed = dismissed;
    }

    Instant getUpdatedAt() {
        return updatedAt;
    }
}
