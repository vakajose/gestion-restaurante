package com.restaurant.app.modules.subscriptions.internal;

import com.restaurant.app.modules.subscriptions.api.AccessCredentialType;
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
@Table(name = "access_credentials")
class AccessCredential {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "customer_id", nullable = false)
    private UUID customerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "credential_type", nullable = false, length = 25)
    private AccessCredentialType credentialType;

    @Column(name = "credential_value", nullable = false, length = 128)
    private String credentialValue;

    @Column(length = 60)
    private String label;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    @Column(name = "issued_at", nullable = false, updatable = false)
    private Instant issuedAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    protected AccessCredential() {
    }

    AccessCredential(
        UUID tenantId,
        UUID customerId,
        AccessCredentialType credentialType,
        String credentialValue,
        String label
    ) {
        this.tenantId = tenantId;
        this.customerId = customerId;
        this.credentialType = credentialType;
        this.credentialValue = credentialValue;
        this.label = label;
        this.isActive = true;
    }

    @PrePersist
    void onCreate() {
        if (issuedAt == null) issuedAt = Instant.now();
    }

    UUID getId() { return id; }
    UUID getTenantId() { return tenantId; }
    UUID getCustomerId() { return customerId; }
    AccessCredentialType getCredentialType() { return credentialType; }
    String getCredentialValue() { return credentialValue; }
    String getLabel() { return label; }
    boolean isActive() { return isActive; }
    void revoke(Instant at) {
        this.isActive = false;
        this.revokedAt = at;
    }
    Instant getIssuedAt() { return issuedAt; }
    Instant getRevokedAt() { return revokedAt; }
}
