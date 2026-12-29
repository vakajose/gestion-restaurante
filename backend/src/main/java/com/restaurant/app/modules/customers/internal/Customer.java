package com.restaurant.app.modules.customers.internal;

import com.restaurant.app.modules.customers.api.CustomerDocumentType;
import com.restaurant.app.modules.customers.api.CustomerStatus;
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
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "customers")
class Customer {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "home_branch_id")
    private UUID homeBranchId;

    @Enumerated(EnumType.STRING)
    @Column(name = "document_type", nullable = false, length = 20)
    private CustomerDocumentType documentType = CustomerDocumentType.CI;

    @Column(name = "document_number", length = 40)
    private String documentNumber;

    @Column(name = "full_name", nullable = false, length = 150)
    private String fullName;

    @Column(length = 30)
    private String phone;

    @Column(length = 150)
    private String email;

    @Column(length = 255)
    private String address;

    @Column(name = "birth_date")
    private LocalDate birthDate;

    @Column(name = "photo_url", length = 500)
    private String photoUrl;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CustomerStatus status = CustomerStatus.ACTIVE;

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

    protected Customer() {
    }

    Customer(UUID tenantId, UUID homeBranchId, CustomerDocumentType documentType, String documentNumber, String fullName) {
        this.tenantId = tenantId;
        this.homeBranchId = homeBranchId;
        this.documentType = documentType != null ? documentType : CustomerDocumentType.CI;
        this.documentNumber = documentNumber;
        this.fullName = fullName;
        this.status = CustomerStatus.ACTIVE;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        this.updatedAt = now;
        if (this.documentType == null) {
            this.documentType = CustomerDocumentType.CI;
        }
        if (this.status == null) {
            this.status = CustomerStatus.ACTIVE;
        }
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    UUID getId() {
        return id;
    }

    UUID getTenantId() {
        return tenantId;
    }

    UUID getHomeBranchId() {
        return homeBranchId;
    }

    void setHomeBranchId(UUID homeBranchId) {
        this.homeBranchId = homeBranchId;
    }

    CustomerDocumentType getDocumentType() {
        return documentType;
    }

    void setDocumentType(CustomerDocumentType documentType) {
        this.documentType = documentType != null ? documentType : CustomerDocumentType.CI;
    }

    String getDocumentNumber() {
        return documentNumber;
    }

    void setDocumentNumber(String documentNumber) {
        this.documentNumber = documentNumber;
    }

    String getFullName() {
        return fullName;
    }

    void setFullName(String fullName) {
        this.fullName = fullName;
    }

    String getPhone() {
        return phone;
    }

    void setPhone(String phone) {
        this.phone = phone;
    }

    String getEmail() {
        return email;
    }

    void setEmail(String email) {
        this.email = email;
    }

    String getAddress() {
        return address;
    }

    void setAddress(String address) {
        this.address = address;
    }

    LocalDate getBirthDate() {
        return birthDate;
    }

    void setBirthDate(LocalDate birthDate) {
        this.birthDate = birthDate;
    }

    String getPhotoUrl() {
        return photoUrl;
    }

    void setPhotoUrl(String photoUrl) {
        this.photoUrl = photoUrl;
    }

    String getNotes() {
        return notes;
    }

    void setNotes(String notes) {
        this.notes = notes;
    }

    CustomerStatus getStatus() {
        return status;
    }

    void setStatus(CustomerStatus status) {
        this.status = status != null ? status : CustomerStatus.ACTIVE;
    }

    Instant getDeletedAt() {
        return deletedAt;
    }

    UUID getDeletedBy() {
        return deletedBy;
    }

    boolean isDeleted() {
        return deletedAt != null;
    }

    void markDeleted(UUID actorUserId) {
        this.deletedAt = Instant.now();
        this.deletedBy = actorUserId;
        this.status = CustomerStatus.INACTIVE;
    }

    void restoreInactive() {
        this.deletedAt = null;
        this.deletedBy = null;
        this.status = CustomerStatus.INACTIVE;
    }

    Instant getCreatedAt() {
        return createdAt;
    }

    Instant getUpdatedAt() {
        return updatedAt;
    }
}
