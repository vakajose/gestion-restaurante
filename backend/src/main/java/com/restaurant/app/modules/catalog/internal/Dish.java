package com.restaurant.app.modules.catalog.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "dishes")
class Dish {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "branch_id")
    private UUID branchId;

    @Column(name = "cloned_from_id")
    private UUID clonedFromId;

    @Column(name = "category_id", nullable = false)
    private UUID categoryId;

    @Column(name = "code", nullable = false, length = 30)
    private String code;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "sale_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal salePrice;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    @Column(name = "sort_order", nullable = false, columnDefinition = "INTEGER DEFAULT 100")
    private int sortOrder = 100;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    @Column(name = "deleted_by")
    private UUID deletedBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version = 0L;

    @jakarta.persistence.Enumerated(jakarta.persistence.EnumType.STRING)
    @Column(name = "inventory_strategy", nullable = false, length = 30)
    private com.restaurant.app.modules.catalog.api.InventoryStrategy inventoryStrategy = com.restaurant.app.modules.catalog.api.InventoryStrategy.RECIPE_BOM_STRICT;

    @jakarta.persistence.Enumerated(jakarta.persistence.EnumType.STRING)
    @Column(name = "item_type", nullable = false, length = 20)
    private com.restaurant.app.modules.catalog.api.CatalogItemType itemType = com.restaurant.app.modules.catalog.api.CatalogItemType.PHYSICAL_PRODUCT;

    @Column(name = "allow_negative_stock_override")
    private Boolean allowNegativeStockOverride;

    @Column(name = "image_url", length = 500)
    private String imageUrl;

    @Column(name = "inventory_item_id")
    private UUID inventoryItemId;

    @Column(name = "inventory_qty_per_sale", nullable = false, precision = 12, scale = 4)
    private BigDecimal inventoryQtyPerSale = BigDecimal.ONE;

    @jakarta.persistence.ManyToMany(fetch = jakarta.persistence.FetchType.LAZY)
    @jakarta.persistence.JoinTable(
        name = "dish_modifier_groups",
        joinColumns = @jakarta.persistence.JoinColumn(name = "dish_id"),
        inverseJoinColumns = @jakarta.persistence.JoinColumn(name = "group_id")
    )
    private java.util.Set<ModifierGroup> modifierGroups = new java.util.LinkedHashSet<>();

    Dish() {
    }

    Dish(UUID tenantId, UUID branchId, UUID clonedFromId, UUID categoryId,
         String code, String name, String description, BigDecimal salePrice, boolean isActive) {
        this.tenantId = tenantId;
        this.branchId = branchId;
        this.clonedFromId = clonedFromId;
        this.categoryId = categoryId;
        this.code = code;
        this.name = name;
        this.description = description;
        this.salePrice = salePrice;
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

    public UUID getClonedFromId() {
        return clonedFromId;
    }

    public void setClonedFromId(UUID clonedFromId) {
        this.clonedFromId = clonedFromId;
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

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public BigDecimal getSalePrice() {
        return salePrice;
    }

    public void setSalePrice(BigDecimal salePrice) {
        this.salePrice = salePrice;
    }

    public boolean isActive() {
        return isActive;
    }

    public void setActive(boolean active) {
        isActive = active;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(int sortOrder) {
        this.sortOrder = sortOrder;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Long getVersion() {
        return version;
    }

    public void setVersion(Long version) {
        this.version = version;
    }

    public java.util.Set<ModifierGroup> getModifierGroups() {
        return modifierGroups;
    }

    public void setModifierGroups(java.util.Set<ModifierGroup> modifierGroups) {
        this.modifierGroups = modifierGroups;
    }

    public com.restaurant.app.modules.catalog.api.InventoryStrategy getInventoryStrategy() {
        return inventoryStrategy;
    }

    public void setInventoryStrategy(com.restaurant.app.modules.catalog.api.InventoryStrategy inventoryStrategy) {
        this.inventoryStrategy = inventoryStrategy;
    }

    public Boolean getAllowNegativeStockOverride() {
        return allowNegativeStockOverride;
    }

    public void setAllowNegativeStockOverride(Boolean allowNegativeStockOverride) {
        this.allowNegativeStockOverride = allowNegativeStockOverride;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
    }

    public UUID getInventoryItemId() {
        return inventoryItemId;
    }

    public void setInventoryItemId(UUID inventoryItemId) {
        this.inventoryItemId = inventoryItemId;
    }

    public BigDecimal getInventoryQtyPerSale() {
        return inventoryQtyPerSale != null && inventoryQtyPerSale.compareTo(BigDecimal.ZERO) > 0
            ? inventoryQtyPerSale
            : BigDecimal.ONE;
    }

    public void setInventoryQtyPerSale(BigDecimal inventoryQtyPerSale) {
        this.inventoryQtyPerSale = (inventoryQtyPerSale != null && inventoryQtyPerSale.compareTo(BigDecimal.ZERO) > 0)
            ? inventoryQtyPerSale
            : BigDecimal.ONE;
    }

    public com.restaurant.app.modules.catalog.api.CatalogItemType getItemType() {
        return itemType != null ? itemType : com.restaurant.app.modules.catalog.api.CatalogItemType.PHYSICAL_PRODUCT;
    }

    public void setItemType(com.restaurant.app.modules.catalog.api.CatalogItemType itemType) {
        this.itemType = itemType != null ? itemType : com.restaurant.app.modules.catalog.api.CatalogItemType.PHYSICAL_PRODUCT;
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
