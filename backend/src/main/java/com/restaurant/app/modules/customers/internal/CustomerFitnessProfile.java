package com.restaurant.app.modules.customers.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "customer_fitness_profiles")
class CustomerFitnessProfile {

    @Id
    @Column(name = "customer_id", nullable = false)
    private UUID customerId;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "emergency_contact_name", length = 120)
    private String emergencyContactName;

    @Column(name = "emergency_contact_phone", length = 30)
    private String emergencyContactPhone;

    @Column(name = "medical_notes", columnDefinition = "TEXT")
    private String medicalNotes;

    @Column(name = "medical_clearance_until")
    private LocalDate medicalClearanceUntil;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected CustomerFitnessProfile() {
    }

    CustomerFitnessProfile(UUID customerId, UUID tenantId) {
        this.customerId = customerId;
        this.tenantId = tenantId;
    }

    @PrePersist
    @PreUpdate
    void touch() {
        this.updatedAt = Instant.now();
    }

    UUID getCustomerId() {
        return customerId;
    }

    UUID getTenantId() {
        return tenantId;
    }

    String getEmergencyContactName() {
        return emergencyContactName;
    }

    void setEmergencyContactName(String emergencyContactName) {
        this.emergencyContactName = emergencyContactName;
    }

    String getEmergencyContactPhone() {
        return emergencyContactPhone;
    }

    void setEmergencyContactPhone(String emergencyContactPhone) {
        this.emergencyContactPhone = emergencyContactPhone;
    }

    String getMedicalNotes() {
        return medicalNotes;
    }

    void setMedicalNotes(String medicalNotes) {
        this.medicalNotes = medicalNotes;
    }

    LocalDate getMedicalClearanceUntil() {
        return medicalClearanceUntil;
    }

    void setMedicalClearanceUntil(LocalDate medicalClearanceUntil) {
        this.medicalClearanceUntil = medicalClearanceUntil;
    }

    Instant getUpdatedAt() {
        return updatedAt;
    }
}
