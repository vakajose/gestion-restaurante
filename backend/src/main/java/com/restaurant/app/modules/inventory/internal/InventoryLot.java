package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.modules.inventory.api.InventoryLotStatus;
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
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "inventory_lots", uniqueConstraints = {
    @UniqueConstraint(
        name = "uq_inventory_lot_warehouse_item_code",
        columnNames = {"tenant_id", "branch_id", "warehouse_id", "inventory_item_id", "lot_code"}
    )
})
class InventoryLot {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Column(name = "branch_id", nullable = false, updatable = false)
    private UUID branchId;

    @Column(name = "warehouse_id", nullable = false, updatable = false)
    private UUID warehouseId;

    @Column(name = "inventory_item_id", nullable = false, updatable = false)
    private UUID inventoryItemId;

    @Column(name = "lot_code", nullable = false, length = 80)
    private String lotCode;

    @Column(name = "received_date", nullable = false)
    private LocalDate receivedDate;

    @Column(name = "expiration_date")
    private LocalDate expirationDate;

    @Column(name = "unit_cost", nullable = false, precision = 12, scale = 4)
    private BigDecimal unitCost = BigDecimal.ZERO;

    @Column(name = "initial_quantity", nullable = false, precision = 14, scale = 4)
    private BigDecimal initialQuantity = BigDecimal.ZERO;

    @Column(name = "current_quantity", nullable = false, precision = 14, scale = 4)
    private BigDecimal currentQuantity = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private InventoryLotStatus status = InventoryLotStatus.ACTIVE;

    @Column(name = "batch_load_id")
    private UUID batchLoadId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version = 0L;

    InventoryLot() {
    }

    InventoryLot(
        UUID tenantId,
        UUID branchId,
        UUID warehouseId,
        UUID inventoryItemId,
        String lotCode,
        LocalDate receivedDate,
        LocalDate expirationDate,
        BigDecimal unitCost,
        BigDecimal initialQuantity,
        BigDecimal currentQuantity,
        InventoryLotStatus status,
        UUID batchLoadId
    ) {
        this.tenantId = tenantId;
        this.branchId = branchId;
        this.warehouseId = warehouseId;
        this.inventoryItemId = inventoryItemId;
        this.lotCode = lotCode;
        this.receivedDate = receivedDate;
        this.expirationDate = expirationDate;
        this.unitCost = unitCost != null ? unitCost : BigDecimal.ZERO;
        this.initialQuantity = initialQuantity != null ? initialQuantity : BigDecimal.ZERO;
        this.currentQuantity = currentQuantity != null ? currentQuantity : BigDecimal.ZERO;
        this.status = status != null ? status : InventoryLotStatus.ACTIVE;
        this.batchLoadId = batchLoadId;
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

    public UUID getInventoryItemId() {
        return inventoryItemId;
    }

    public void setInventoryItemId(UUID inventoryItemId) {
        this.inventoryItemId = inventoryItemId;
    }

    public String getLotCode() {
        return lotCode;
    }

    public void setLotCode(String lotCode) {
        this.lotCode = lotCode;
    }

    public LocalDate getReceivedDate() {
        return receivedDate;
    }

    public void setReceivedDate(LocalDate receivedDate) {
        this.receivedDate = receivedDate;
    }

    public LocalDate getExpirationDate() {
        return expirationDate;
    }

    public void setExpirationDate(LocalDate expirationDate) {
        this.expirationDate = expirationDate;
    }

    public BigDecimal getUnitCost() {
        return unitCost;
    }

    public void setUnitCost(BigDecimal unitCost) {
        this.unitCost = unitCost;
    }

    public BigDecimal getInitialQuantity() {
        return initialQuantity;
    }

    public void setInitialQuantity(BigDecimal initialQuantity) {
        this.initialQuantity = initialQuantity;
    }

    public BigDecimal getCurrentQuantity() {
        return currentQuantity;
    }

    public void setCurrentQuantity(BigDecimal currentQuantity) {
        this.currentQuantity = currentQuantity;
    }

    public InventoryLotStatus getStatus() {
        return status;
    }

    public void setStatus(InventoryLotStatus status) {
        this.status = status;
    }

    public UUID getBatchLoadId() {
        return batchLoadId;
    }

    public void setBatchLoadId(UUID batchLoadId) {
        this.batchLoadId = batchLoadId;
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
