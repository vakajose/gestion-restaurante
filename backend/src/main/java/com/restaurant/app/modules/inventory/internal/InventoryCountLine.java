package com.restaurant.app.modules.inventory.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "inventory_count_lines")
class InventoryCountLine {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "session_id", nullable = false, updatable = false)
    private UUID sessionId;

    @Column(name = "inventory_item_id", nullable = false)
    private UUID inventoryItemId;

    @Column(name = "lot_id")
    private UUID lotId;

    @Column(name = "system_quantity", nullable = false, precision = 14, scale = 4)
    private BigDecimal systemQuantity;

    @Column(name = "counted_quantity", nullable = false, precision = 14, scale = 4)
    private BigDecimal countedQuantity;

    @Column(name = "variance_quantity", nullable = false, precision = 14, scale = 4)
    private BigDecimal varianceQuantity;

    @Column(name = "unit_cost_snapshot", nullable = false, precision = 12, scale = 4)
    private BigDecimal unitCostSnapshot = BigDecimal.ZERO;

    @Column(name = "variance_value", nullable = false, precision = 14, scale = 2)
    private BigDecimal varianceValue = BigDecimal.ZERO;

    @Column(name = "kardex_movement_id")
    private UUID kardexMovementId;

    @Column(name = "notes", length = 255)
    private String notes;

    InventoryCountLine() {
    }

    InventoryCountLine(
        UUID sessionId,
        UUID inventoryItemId,
        UUID lotId,
        BigDecimal systemQuantity,
        BigDecimal countedQuantity,
        BigDecimal varianceQuantity,
        BigDecimal unitCostSnapshot,
        BigDecimal varianceValue,
        String notes
    ) {
        this.sessionId = sessionId;
        this.inventoryItemId = inventoryItemId;
        this.lotId = lotId;
        this.systemQuantity = systemQuantity;
        this.countedQuantity = countedQuantity;
        this.varianceQuantity = varianceQuantity;
        this.unitCostSnapshot = unitCostSnapshot != null ? unitCostSnapshot : BigDecimal.ZERO;
        this.varianceValue = varianceValue != null ? varianceValue : BigDecimal.ZERO;
        this.notes = notes;
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public UUID getSessionId() {
        return sessionId;
    }

    public void setSessionId(UUID sessionId) {
        this.sessionId = sessionId;
    }

    public UUID getInventoryItemId() {
        return inventoryItemId;
    }

    public void setInventoryItemId(UUID inventoryItemId) {
        this.inventoryItemId = inventoryItemId;
    }

    public UUID getLotId() {
        return lotId;
    }

    public void setLotId(UUID lotId) {
        this.lotId = lotId;
    }

    public BigDecimal getSystemQuantity() {
        return systemQuantity;
    }

    public void setSystemQuantity(BigDecimal systemQuantity) {
        this.systemQuantity = systemQuantity;
    }

    public BigDecimal getCountedQuantity() {
        return countedQuantity;
    }

    public void setCountedQuantity(BigDecimal countedQuantity) {
        this.countedQuantity = countedQuantity;
    }

    public BigDecimal getVarianceQuantity() {
        return varianceQuantity;
    }

    public void setVarianceQuantity(BigDecimal varianceQuantity) {
        this.varianceQuantity = varianceQuantity;
    }

    public BigDecimal getUnitCostSnapshot() {
        return unitCostSnapshot;
    }

    public void setUnitCostSnapshot(BigDecimal unitCostSnapshot) {
        this.unitCostSnapshot = unitCostSnapshot;
    }

    public BigDecimal getVarianceValue() {
        return varianceValue;
    }

    public void setVarianceValue(BigDecimal varianceValue) {
        this.varianceValue = varianceValue;
    }

    public UUID getKardexMovementId() {
        return kardexMovementId;
    }

    public void setKardexMovementId(UUID kardexMovementId) {
        this.kardexMovementId = kardexMovementId;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }
}
