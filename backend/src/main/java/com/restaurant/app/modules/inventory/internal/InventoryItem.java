package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.modules.inventory.api.InventoryItemNature;
import com.restaurant.app.modules.inventory.api.InventoryItemType;
import com.restaurant.app.modules.inventory.api.RotationPolicy;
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
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "inventory_items", uniqueConstraints = {
    @UniqueConstraint(name = "uq_inventory_item_code", columnNames = {"tenant_id", "code"})
})
class InventoryItem {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Column(name = "branch_id")
    private UUID branchId;

    @Column(name = "category_id")
    private UUID categoryId;

    @Column(name = "code", nullable = false, length = 50)
    private String code;

    @Column(name = "barcode", length = 80)
    private String barcode;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Column(name = "unit", nullable = false, length = 30)
    private String unit;

    @Enumerated(EnumType.STRING)
    @Column(name = "item_type", nullable = false, length = 25)
    private InventoryItemType itemType = InventoryItemType.RAW;

    @Enumerated(EnumType.STRING)
    @Column(name = "item_nature", nullable = false, length = 30)
    private InventoryItemNature itemNature = InventoryItemNature.RAW_MATERIAL;

    @Column(name = "track_lots", nullable = false)
    private boolean trackLots = false;

    @Column(name = "track_expiration", nullable = false)
    private boolean trackExpiration = false;

    @Enumerated(EnumType.STRING)
    @Column(name = "rotation_policy", nullable = false, length = 10)
    private RotationPolicy rotationPolicy = RotationPolicy.NONE;

    @Column(name = "expiry_alert_days")
    private Integer expiryAlertDays;

    @Column(name = "base_unit_cost", nullable = false, precision = 12, scale = 4)
    private BigDecimal baseUnitCost = BigDecimal.ZERO;

    @Column(name = "current_stock", nullable = false, precision = 14, scale = 4)
    private BigDecimal currentStock = BigDecimal.ZERO;

    @Column(name = "min_stock", nullable = false, precision = 14, scale = 4)
    private BigDecimal minStock = BigDecimal.ZERO;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    @Column(name = "deleted_by")
    private UUID deletedBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version = 0L;

    InventoryItem() {
    }

    InventoryItem(
        UUID tenantId,
        UUID branchId,
        String code,
        String name,
        String unit,
        InventoryItemType itemType,
        BigDecimal baseUnitCost,
        BigDecimal currentStock,
        BigDecimal minStock,
        boolean isActive
    ) {
        this.tenantId = tenantId;
        this.branchId = branchId;
        this.code = code;
        this.name = name;
        this.unit = unit;
        this.itemType = itemType != null ? itemType : InventoryItemType.RAW;
        this.itemNature = this.itemType == InventoryItemType.FINISHED_GOOD
            ? InventoryItemNature.MERCHANDISE
            : InventoryItemNature.RAW_MATERIAL;
        this.baseUnitCost = baseUnitCost != null ? baseUnitCost : BigDecimal.ZERO;
        this.currentStock = currentStock != null ? currentStock : BigDecimal.ZERO;
        this.minStock = minStock != null ? minStock : BigDecimal.ZERO;
        this.isActive = isActive;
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

    public UUID getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(UUID categoryId) {
        this.categoryId = categoryId;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getBarcode() {
        return barcode;
    }

    public void setBarcode(String barcode) {
        this.barcode = barcode;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getUnit() {
        return unit;
    }

    public void setUnit(String unit) {
        this.unit = unit;
    }

    public InventoryItemType getItemType() {
        return itemType;
    }

    public void setItemType(InventoryItemType itemType) {
        this.itemType = itemType;
    }

    public InventoryItemNature getItemNature() {
        return itemNature;
    }

    public void setItemNature(InventoryItemNature itemNature) {
        this.itemNature = itemNature;
    }

    public boolean isTrackLots() {
        return trackLots;
    }

    public void setTrackLots(boolean trackLots) {
        this.trackLots = trackLots;
    }

    public boolean isTrackExpiration() {
        return trackExpiration;
    }

    public void setTrackExpiration(boolean trackExpiration) {
        this.trackExpiration = trackExpiration;
    }

    public RotationPolicy getRotationPolicy() {
        return rotationPolicy;
    }

    public void setRotationPolicy(RotationPolicy rotationPolicy) {
        this.rotationPolicy = rotationPolicy;
    }

    public Integer getExpiryAlertDays() {
        return expiryAlertDays;
    }

    public void setExpiryAlertDays(Integer expiryAlertDays) {
        this.expiryAlertDays = expiryAlertDays;
    }

    public BigDecimal getBaseUnitCost() {
        return baseUnitCost;
    }

    public void setBaseUnitCost(BigDecimal baseUnitCost) {
        this.baseUnitCost = baseUnitCost;
    }

    public BigDecimal getCurrentStock() {
        return currentStock;
    }

    public void setCurrentStock(BigDecimal currentStock) {
        this.currentStock = currentStock;
    }

    public BigDecimal getMinStock() {
        return minStock;
    }

    public void setMinStock(BigDecimal minStock) {
        this.minStock = minStock;
    }

    public boolean isActive() {
        return isActive;
    }

    public void setActive(boolean active) {
        isActive = active;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    public Long getVersion() {
        return version;
    }

    public void setVersion(Long version) {
        this.version = version;
    }

    public Instant getDeletedAt() {
        return deletedAt;
    }

    public void setDeletedAt(Instant deletedAt) {
        this.deletedAt = deletedAt;
    }

    public UUID getDeletedBy() {
        return deletedBy;
    }

    public void setDeletedBy(UUID deletedBy) {
        this.deletedBy = deletedBy;
    }

    public boolean isDeleted() {
        return deletedAt != null;
    }

    public void markDeleted(UUID actorId) {
        this.deletedAt = Instant.now();
        this.deletedBy = actorId;
        this.isActive = false;
    }

    public void restorePaused() {
        this.deletedAt = null;
        this.deletedBy = null;
        this.isActive = false;
    }
}
