package com.restaurant.app.modules.subscriptions.internal;

import com.restaurant.app.modules.subscriptions.api.AccessDecision;
import com.restaurant.app.modules.subscriptions.api.CheckInCredentialType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "attendance_logs")
class AttendanceLog {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "branch_id", nullable = false)
    private UUID branchId;

    @Column(name = "customer_id")
    private UUID customerId;

    @Column(name = "subscription_id")
    private UUID subscriptionId;

    @Enumerated(EnumType.STRING)
    @Column(name = "credential_type", nullable = false, length = 25)
    private CheckInCredentialType credentialType;

    @Column(name = "credential_value_masked", length = 64)
    private String credentialValueMasked;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 25)
    private AccessDecision decision;

    @Column(name = "denial_reason", length = 40)
    private String denialReason;

    @Column(name = "client_event_id", unique = true)
    private UUID clientEventId;

    @Column(name = "checked_in_at", nullable = false)
    private Instant checkedInAt;

    @Column(name = "registered_by")
    private UUID registeredBy;

    protected AttendanceLog() {
    }

    AttendanceLog(
        UUID tenantId,
        UUID branchId,
        UUID customerId,
        UUID subscriptionId,
        CheckInCredentialType credentialType,
        String credentialValueMasked,
        AccessDecision decision,
        String denialReason,
        UUID clientEventId,
        Instant checkedInAt,
        UUID registeredBy
    ) {
        this.tenantId = tenantId;
        this.branchId = branchId;
        this.customerId = customerId;
        this.subscriptionId = subscriptionId;
        this.credentialType = credentialType;
        this.credentialValueMasked = credentialValueMasked;
        this.decision = decision;
        this.denialReason = denialReason;
        this.clientEventId = clientEventId;
        this.checkedInAt = checkedInAt != null ? checkedInAt : Instant.now();
        this.registeredBy = registeredBy;
    }

    @PrePersist
    void onCreate() {
        if (checkedInAt == null) checkedInAt = Instant.now();
    }

    UUID getId() { return id; }
    UUID getTenantId() { return tenantId; }
    UUID getBranchId() { return branchId; }
    UUID getCustomerId() { return customerId; }
    UUID getSubscriptionId() { return subscriptionId; }
    CheckInCredentialType getCredentialType() { return credentialType; }
    String getCredentialValueMasked() { return credentialValueMasked; }
    AccessDecision getDecision() { return decision; }
    String getDenialReason() { return denialReason; }
    UUID getClientEventId() { return clientEventId; }
    Instant getCheckedInAt() { return checkedInAt; }
    UUID getRegisteredBy() { return registeredBy; }
}
