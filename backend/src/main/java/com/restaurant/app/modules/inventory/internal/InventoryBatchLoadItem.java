package com.restaurant.app.modules.inventory.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "inventory_batch_load_items")
class InventoryBatchLoadItem {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "batch_load_id", nullable = false, updatable = false)
    private UUID batchLoadId;

    @Column(name = "inventory_item_id", nullable = false)
    private UUID inventoryItemId;

    @Column(name = "item_code", nullable = false, length = 50)
    private String itemCode;

    @Column(name = "item_name", nullable = false, length = 150)
    private String itemName;

    @Column(name = "quantity", nullable = false, precision = 14, scale = 4)
    private BigDecimal quantity;

    @Column(name = "total_cost", nullable = false, precision = 14, scale = 2)
    private BigDecimal totalCost;

    @Column(name = "unit_cost", nullable = false, precision = 12, scale = 4)
    private BigDecimal unitCost;

    @Column(name = "kardex_movement_id")
    private UUID kardexMovementId;

    @Column(name = "packaging_id")
    private UUID packagingId;

    @Column(name = "packaging_name", length = 80)
    private String packagingName;

    @Column(name = "packaging_factor", nullable = false, precision = 14, scale = 4)
    private BigDecimal packagingFactor = BigDecimal.ONE;

    @Column(name = "entered_quantity", precision = 14, scale = 4)
    private BigDecimal enteredQuantity;

    @Column(name = "lot_code", length = 80)
    private String lotCode;

    @Column(name = "expiration_date")
    private LocalDate expirationDate;

    @Column(name = "lot_id")
    private UUID lotId;

    InventoryBatchLoadItem() {
    }

    InventoryBatchLoadItem(
        UUID batchLoadId,
        UUID inventoryItemId,
        String itemCode,
        String itemName,
        BigDecimal quantity,
        BigDecimal totalCost,
        BigDecimal unitCost,
        UUID kardexMovementId
    ) {
        this.batchLoadId = batchLoadId;
        this.inventoryItemId = inventoryItemId;
        this.itemCode = itemCode;
        this.itemName = itemName;
        this.quantity = quantity;
        this.totalCost = totalCost;
        this.unitCost = unitCost;
        this.kardexMovementId = kardexMovementId;
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public UUID getBatchLoadId() {
        return batchLoadId;
    }

    public void setBatchLoadId(UUID batchLoadId) {
        this.batchLoadId = batchLoadId;
    }

    public UUID getInventoryItemId() {
        return inventoryItemId;
    }

    public void setInventoryItemId(UUID inventoryItemId) {
        this.inventoryItemId = inventoryItemId;
    }

    public String getItemCode() {
        return itemCode;
    }

    public void setItemCode(String itemCode) {
        this.itemCode = itemCode;
    }

    public String getItemName() {
        return itemName;
    }

    public void setItemName(String itemName) {
        this.itemName = itemName;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    public void setQuantity(BigDecimal quantity) {
        this.quantity = quantity;
    }

    public BigDecimal getTotalCost() {
        return totalCost;
    }

    public void setTotalCost(BigDecimal totalCost) {
        this.totalCost = totalCost;
    }

    public BigDecimal getUnitCost() {
        return unitCost;
    }

    public void setUnitCost(BigDecimal unitCost) {
        this.unitCost = unitCost;
    }

    public UUID getKardexMovementId() {
        return kardexMovementId;
    }

    public void setKardexMovementId(UUID kardexMovementId) {
        this.kardexMovementId = kardexMovementId;
    }

    public UUID getPackagingId() {
        return packagingId;
    }

    public void setPackagingId(UUID packagingId) {
        this.packagingId = packagingId;
    }

    public String getPackagingName() {
        return packagingName;
    }

    public void setPackagingName(String packagingName) {
        this.packagingName = packagingName;
    }

    public BigDecimal getPackagingFactor() {
        return packagingFactor;
    }

    public void setPackagingFactor(BigDecimal packagingFactor) {
        this.packagingFactor = packagingFactor;
    }

    public BigDecimal getEnteredQuantity() {
        return enteredQuantity;
    }

    public void setEnteredQuantity(BigDecimal enteredQuantity) {
        this.enteredQuantity = enteredQuantity;
    }

    public String getLotCode() {
        return lotCode;
    }

    public void setLotCode(String lotCode) {
        this.lotCode = lotCode;
    }

    public LocalDate getExpirationDate() {
        return expirationDate;
    }

    public void setExpirationDate(LocalDate expirationDate) {
        this.expirationDate = expirationDate;
    }

    public UUID getLotId() {
        return lotId;
    }

    public void setLotId(UUID lotId) {
        this.lotId = lotId;
    }
}
