package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.modules.inventory.api.InventoryItemNature;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "inventory_categories")
class InventoryCategory {

    @Id
    private UUID id;

    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Column(name = "parent_id")
    private UUID parentId;

    @Column(name = "code", nullable = false, length = 40)
    private String code;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Column(name = "materialized_path", nullable = false, length = 500)
    private String materializedPath;

    @Column(name = "depth", nullable = false)
    private int depth = 0;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder = 0;

    @Enumerated(EnumType.STRING)
    @Column(name = "default_item_nature", length = 30)
    private InventoryItemNature defaultItemNature;

    @Column(name = "default_track_lots")
    private Boolean defaultTrackLots;

    @Column(name = "default_track_expiration")
    private Boolean defaultTrackExpiration;

    @Column(name = "default_expiry_alert_days")
    private Integer defaultExpiryAlertDays;

    @Column(name = "sku_prefix", length = 20)
    private String skuPrefix;

    @Column(name = "account_asset_code", length = 40)
    private String accountAssetCode;

    @Column(name = "account_cogs_code", length = 40)
    private String accountCogsCode;

    @Column(name = "account_expense_code", length = 40)
    private String accountExpenseCode;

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

    InventoryCategory() {
    }

    InventoryCategory(
        UUID tenantId,
        UUID parentId,
        String code,
        String name,
        String materializedPath,
        int depth
    ) {
        this.id = UUID.randomUUID();
        this.tenantId = tenantId;
        this.parentId = parentId;
        this.code = code;
        this.name = name;
        this.materializedPath = materializedPath;
        this.depth = depth;
    }

    @PrePersist
    void ensureId() {
        if (this.id == null) {
            this.id = UUID.randomUUID();
        }
        if (this.materializedPath == null || this.materializedPath.isBlank()) {
            this.materializedPath = "/" + this.id + "/";
        }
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

    public UUID getParentId() {
        return parentId;
    }

    public void setParentId(UUID parentId) {
        this.parentId = parentId;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getMaterializedPath() {
        return materializedPath;
    }

    public void setMaterializedPath(String materializedPath) {
        this.materializedPath = materializedPath;
    }

    public int getDepth() {
        return depth;
    }

    public void setDepth(int depth) {
        this.depth = depth;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(int sortOrder) {
        this.sortOrder = sortOrder;
    }

    public InventoryItemNature getDefaultItemNature() {
        return defaultItemNature;
    }

    public void setDefaultItemNature(InventoryItemNature defaultItemNature) {
        this.defaultItemNature = defaultItemNature;
    }

    public Boolean getDefaultTrackLots() {
        return defaultTrackLots;
    }

    public void setDefaultTrackLots(Boolean defaultTrackLots) {
        this.defaultTrackLots = defaultTrackLots;
    }

    public Boolean getDefaultTrackExpiration() {
        return defaultTrackExpiration;
    }

    public void setDefaultTrackExpiration(Boolean defaultTrackExpiration) {
        this.defaultTrackExpiration = defaultTrackExpiration;
    }

    public Integer getDefaultExpiryAlertDays() {
        return defaultExpiryAlertDays;
    }

    public void setDefaultExpiryAlertDays(Integer defaultExpiryAlertDays) {
        this.defaultExpiryAlertDays = defaultExpiryAlertDays;
    }

    public String getSkuPrefix() {
        return skuPrefix;
    }

    public void setSkuPrefix(String skuPrefix) {
        this.skuPrefix = skuPrefix;
    }

    public String getAccountAssetCode() {
        return accountAssetCode;
    }

    public void setAccountAssetCode(String accountAssetCode) {
        this.accountAssetCode = accountAssetCode;
    }

    public String getAccountCogsCode() {
        return accountCogsCode;
    }

    public void setAccountCogsCode(String accountCogsCode) {
        this.accountCogsCode = accountCogsCode;
    }

    public String getAccountExpenseCode() {
        return accountExpenseCode;
    }

    public void setAccountExpenseCode(String accountExpenseCode) {
        this.accountExpenseCode = accountExpenseCode;
    }

    public boolean isActive() {
        return isActive;
    }

    public void setActive(boolean active) {
        isActive = active;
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
}
