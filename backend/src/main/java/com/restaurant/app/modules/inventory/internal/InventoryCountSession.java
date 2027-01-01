package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.modules.inventory.api.InventoryCountStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "inventory_count_sessions", uniqueConstraints = {
    @UniqueConstraint(name = "uq_inventory_count_session_code", columnNames = {"tenant_id", "branch_id", "session_code"})
})
class InventoryCountSession {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Column(name = "branch_id", nullable = false, updatable = false)
    private UUID branchId;

    @Column(name = "warehouse_id", updatable = false)
    private UUID warehouseId;

    @Column(name = "session_code", nullable = false, length = 40)
    private String sessionCode;

    @Column(name = "category_id")
    private UUID categoryId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private InventoryCountStatus status = InventoryCountStatus.DRAFT;

    @Column(name = "notes", length = 500)
    private String notes;

    @Column(name = "total_items_counted", nullable = false)
    private int totalItemsCounted = 0;

    @Column(name = "total_variance_value", nullable = false, precision = 14, scale = 2)
    private BigDecimal totalVarianceValue = BigDecimal.ZERO;

    @Column(name = "created_by")
    private UUID createdBy;

    @Column(name = "applied_by")
    private UUID appliedBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "applied_at")
    private Instant appliedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version = 0L;

    InventoryCountSession() {
    }

    InventoryCountSession(
        UUID tenantId,
        UUID branchId,
        UUID warehouseId,
        String sessionCode,
        UUID categoryId,
        InventoryCountStatus status,
        String notes,
        int totalItemsCounted,
        BigDecimal totalVarianceValue,
        UUID createdBy
    ) {
        this.tenantId = tenantId;
        this.branchId = branchId;
        this.warehouseId = warehouseId;
        this.sessionCode = sessionCode;
        this.categoryId = categoryId;
        this.status = status != null ? status : InventoryCountStatus.DRAFT;
        this.notes = notes;
        this.totalItemsCounted = totalItemsCounted;
        this.totalVarianceValue = totalVarianceValue != null ? totalVarianceValue : BigDecimal.ZERO;
        this.createdBy = createdBy;
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public UUID getTenantId() {
        return tenantId;
    }

    public void setTenantId(UUID tenantId) {
        this.tenantId = tenantId;
    }

    public UUID getBranchId() {
        return branchId;
    }

    public void setBranchId(UUID branchId) {
        this.branchId = branchId;
    }

    public UUID getWarehouseId() {
        return warehouseId;
    }

    public String getSessionCode() {
        return sessionCode;
    }

    public void setSessionCode(String sessionCode) {
        this.sessionCode = sessionCode;
    }

    public UUID getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(UUID categoryId) {
        this.categoryId = categoryId;
    }

    public InventoryCountStatus getStatus() {
        return status;
    }

    public void setStatus(InventoryCountStatus status) {
        this.status = status;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public int getTotalItemsCounted() {
        return totalItemsCounted;
    }

    public void setTotalItemsCounted(int totalItemsCounted) {
        this.totalItemsCounted = totalItemsCounted;
    }

    public BigDecimal getTotalVarianceValue() {
        return totalVarianceValue;
    }

    public void setTotalVarianceValue(BigDecimal totalVarianceValue) {
        this.totalVarianceValue = totalVarianceValue;
    }

    public UUID getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(UUID createdBy) {
        this.createdBy = createdBy;
    }

    public UUID getAppliedBy() {
        return appliedBy;
    }

    public void setAppliedBy(UUID appliedBy) {
        this.appliedBy = appliedBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getAppliedAt() {
        return appliedAt;
    }

    public void setAppliedAt(Instant appliedAt) {
        this.appliedAt = appliedAt;
    }

    public Long getVersion() {
        return version;
    }

    public void setVersion(Long version) {
        this.version = version;
    }
}
