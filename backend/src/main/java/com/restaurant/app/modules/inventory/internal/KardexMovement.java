package com.restaurant.app.modules.inventory.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "kardex_movements")
class KardexMovement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "branch_id", nullable = false)
    private UUID branchId;

    @Column(name = "warehouse_id", nullable = false)
    private UUID warehouseId;

    @Column(name = "inventory_item_id", nullable = false)
    private UUID inventoryItemId;

    @Column(name = "lot_id")
    private UUID lotId;

    @Column(name = "movement_type", nullable = false, length = 30)
    private String movementType;

    @Column(name = "movement_reason", length = 40)
    private String movementReason;

    @Column(name = "notes", length = 500)
    private String notes;

    @Column(name = "quantity", nullable = false, precision = 12, scale = 4)
    private BigDecimal quantity;

    @Column(name = "unit_cost", nullable = false, precision = 12, scale = 4)
    private BigDecimal unitCost;

    @Column(name = "total_cost", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalCost;

    @Column(name = "balance_quantity", nullable = false, precision = 12, scale = 4)
    private BigDecimal balanceQuantity;

    @Column(name = "reference_id")
    private UUID referenceId;

    /** Identificadores lógicos de Caja: el Kardex no conoce sus reglas. */
    @Column(name = "cash_shift_id")
    private UUID cashShiftId;

    @Column(name = "authorization_id")
    private UUID authorizationId;

    @Column(name = "is_automatic", nullable = false)
    private boolean automatic;

    @CreationTimestamp
    @Column(name = "movement_date", nullable = false)
    private Instant movementDate;

    @Column(name = "created_by")
    private UUID createdBy;

    KardexMovement() {
    }

    KardexMovement(
        UUID tenantId,
        UUID branchId,
        UUID warehouseId,
        UUID inventoryItemId,
        String movementType,
        BigDecimal quantity,
        BigDecimal unitCost,
        BigDecimal totalCost,
        BigDecimal balanceQuantity,
        UUID referenceId,
        Instant movementDate,
        UUID createdBy
    ) {
        this.tenantId = tenantId;
        this.branchId = branchId;
        this.warehouseId = warehouseId;
        this.inventoryItemId = inventoryItemId;
        this.movementType = movementType;
        this.quantity = quantity;
        this.unitCost = unitCost != null ? unitCost : BigDecimal.ZERO;
        this.totalCost = totalCost != null ? totalCost : BigDecimal.ZERO;
        this.balanceQuantity = balanceQuantity;
        this.referenceId = referenceId;
        this.movementDate = movementDate != null ? movementDate : Instant.now();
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

    public UUID getWarehouseId() {
        return warehouseId;
    }

    public String getMovementType() {
        return movementType;
    }

    public void setMovementType(String movementType) {
        this.movementType = movementType;
    }

    public String getMovementReason() {
        return movementReason;
    }

    public void setMovementReason(String movementReason) {
        this.movementReason = movementReason;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    public void setQuantity(BigDecimal quantity) {
        this.quantity = quantity;
    }

    public BigDecimal getUnitCost() {
        return unitCost;
    }

    public void setUnitCost(BigDecimal unitCost) {
        this.unitCost = unitCost;
    }

    public BigDecimal getTotalCost() {
        return totalCost;
    }

    public void setTotalCost(BigDecimal totalCost) {
        this.totalCost = totalCost;
    }

    public BigDecimal getBalanceQuantity() {
        return balanceQuantity;
    }

    public void setBalanceQuantity(BigDecimal balanceQuantity) {
        this.balanceQuantity = balanceQuantity;
    }

    public UUID getReferenceId() {
        return referenceId;
    }

    public void setReferenceId(UUID referenceId) {
        this.referenceId = referenceId;
    }

    public Instant getMovementDate() {
        return movementDate;
    }

    public void setMovementDate(Instant movementDate) {
        this.movementDate = movementDate;
    }

    public UUID getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(UUID createdBy) {
        this.createdBy = createdBy;
    }
}
