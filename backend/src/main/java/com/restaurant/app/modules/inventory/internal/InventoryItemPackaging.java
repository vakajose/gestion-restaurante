package com.restaurant.app.modules.inventory.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "inventory_item_packagings", uniqueConstraints = {
    @UniqueConstraint(name = "uq_inventory_packaging_item_name", columnNames = {"inventory_item_id", "name"})
})
class InventoryItemPackaging {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Column(name = "inventory_item_id", nullable = false, updatable = false)
    private UUID inventoryItemId;

    @Column(name = "name", nullable = false, length = 80)
    private String name;

    @Column(name = "factor_to_base", nullable = false, precision = 14, scale = 4)
    private BigDecimal factorToBase;

    @Column(name = "barcode", length = 80)
    private String barcode;

    @Column(name = "is_default_purchase", nullable = false)
    private boolean isDefaultPurchase = false;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    InventoryItemPackaging() {
    }

    InventoryItemPackaging(
        UUID tenantId,
        UUID inventoryItemId,
        String name,
        BigDecimal factorToBase,
        String barcode,
        boolean isDefaultPurchase,
        boolean isActive
    ) {
        this.tenantId = tenantId;
        this.inventoryItemId = inventoryItemId;
        this.name = name;
        this.factorToBase = factorToBase;
        this.barcode = barcode;
        this.isDefaultPurchase = isDefaultPurchase;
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

    public UUID getInventoryItemId() {
        return inventoryItemId;
    }

    public void setInventoryItemId(UUID inventoryItemId) {
        this.inventoryItemId = inventoryItemId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public BigDecimal getFactorToBase() {
        return factorToBase;
    }

    public void setFactorToBase(BigDecimal factorToBase) {
        this.factorToBase = factorToBase;
    }

    public String getBarcode() {
        return barcode;
    }

    public void setBarcode(String barcode) {
        this.barcode = barcode;
    }

    public boolean isDefaultPurchase() {
        return isDefaultPurchase;
    }

    public void setDefaultPurchase(boolean defaultPurchase) {
        isDefaultPurchase = defaultPurchase;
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
}
