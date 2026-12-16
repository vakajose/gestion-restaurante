package com.restaurant.app.modules.subscriptions.internal;

import com.restaurant.app.modules.subscriptions.api.BranchScope;
import com.restaurant.app.modules.subscriptions.api.PlanMode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.time.LocalTime;
import java.util.UUID;

@Entity(name = "MemberSubscriptionPlan")
@Table(name = "membership_plans")
class SubscriptionPlan {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "plan_mode", nullable = false, length = 20)
    private PlanMode planMode;

    @Column(name = "duration_days")
    private Integer durationDays;

    @Column(name = "total_sessions")
    private Integer totalSessions;

    @Enumerated(EnumType.STRING)
    @Column(name = "branch_scope", nullable = false, length = 25)
    private BranchScope branchScope = BranchScope.SINGLE_BRANCH;

    @Column(name = "default_branch_id")
    private UUID defaultBranchId;

    @Column(name = "allowed_days_mask", nullable = false, length = 30)
    private String allowedDaysMask = "MON,TUE,WED,THU,FRI,SAT,SUN";

    @Column(name = "allowed_time_from")
    private LocalTime allowedTimeFrom;

    @Column(name = "allowed_time_to")
    private LocalTime allowedTimeTo;

    @Column(name = "max_checkins_per_day")
    private Integer maxCheckinsPerDay;

    @Column(name = "allow_freeze", nullable = false)
    private boolean allowFreeze = false;

    @Column(name = "max_freeze_days", nullable = false)
    private int maxFreezeDays = 0;

    @Column(name = "selection_priority", nullable = false)
    private int selectionPriority = 100;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    @Column(name = "deleted_by")
    private UUID deletedBy;

    @Version
    @Column(nullable = false)
    private long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected SubscriptionPlan() {
    }

    SubscriptionPlan(UUID tenantId, String name, PlanMode planMode) {
        this.tenantId = tenantId;
        this.name = name;
        this.planMode = planMode;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        if (createdAt == null) createdAt = now;
        updatedAt = now;
        if (branchScope == null) branchScope = BranchScope.SINGLE_BRANCH;
        if (allowedDaysMask == null || allowedDaysMask.isBlank()) allowedDaysMask = "MON,TUE,WED,THU,FRI,SAT,SUN";
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    UUID getId() { return id; }
    UUID getTenantId() { return tenantId; }
    String getName() { return name; }
    void setName(String name) { this.name = name; }
    String getDescription() { return description; }
    void setDescription(String description) { this.description = description; }
    PlanMode getPlanMode() { return planMode; }
    void setPlanMode(PlanMode planMode) { this.planMode = planMode; }
    Integer getDurationDays() { return durationDays; }
    void setDurationDays(Integer durationDays) { this.durationDays = durationDays; }
    Integer getTotalSessions() { return totalSessions; }
    void setTotalSessions(Integer totalSessions) { this.totalSessions = totalSessions; }
    BranchScope getBranchScope() { return branchScope; }
    void setBranchScope(BranchScope branchScope) { this.branchScope = branchScope != null ? branchScope : BranchScope.SINGLE_BRANCH; }
    UUID getDefaultBranchId() { return defaultBranchId; }
    void setDefaultBranchId(UUID defaultBranchId) { this.defaultBranchId = defaultBranchId; }
    String getAllowedDaysMask() { return allowedDaysMask; }
    void setAllowedDaysMask(String allowedDaysMask) { this.allowedDaysMask = allowedDaysMask; }
    LocalTime getAllowedTimeFrom() { return allowedTimeFrom; }
    void setAllowedTimeFrom(LocalTime allowedTimeFrom) { this.allowedTimeFrom = allowedTimeFrom; }
    LocalTime getAllowedTimeTo() { return allowedTimeTo; }
    void setAllowedTimeTo(LocalTime allowedTimeTo) { this.allowedTimeTo = allowedTimeTo; }
    Integer getMaxCheckinsPerDay() { return maxCheckinsPerDay; }
    void setMaxCheckinsPerDay(Integer maxCheckinsPerDay) { this.maxCheckinsPerDay = maxCheckinsPerDay; }
    boolean isAllowFreeze() { return allowFreeze; }
    void setAllowFreeze(boolean allowFreeze) { this.allowFreeze = allowFreeze; }
    int getMaxFreezeDays() { return maxFreezeDays; }
    void setMaxFreezeDays(int maxFreezeDays) { this.maxFreezeDays = Math.max(0, maxFreezeDays); }
    int getSelectionPriority() { return selectionPriority; }
    void setSelectionPriority(int selectionPriority) { this.selectionPriority = selectionPriority; }
    boolean isActive() { return isActive; }
    void setActive(boolean active) { isActive = active; }
    Instant getDeletedAt() { return deletedAt; }
    UUID getDeletedBy() { return deletedBy; }
    boolean isDeleted() { return deletedAt != null; }

    void markDeleted(UUID actorUserId) {
        this.deletedAt = Instant.now();
        this.deletedBy = actorUserId;
        this.isActive = false;
    }

    void restorePaused() {
        this.deletedAt = null;
        this.deletedBy = null;
        this.isActive = false;
    }

    Instant getCreatedAt() { return createdAt; }
    Instant getUpdatedAt() { return updatedAt; }
}
