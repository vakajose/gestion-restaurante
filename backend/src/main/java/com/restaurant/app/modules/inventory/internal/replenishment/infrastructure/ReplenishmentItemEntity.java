package com.restaurant.app.modules.inventory.internal.replenishment.infrastructure;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "replenishment_items",
    uniqueConstraints = @UniqueConstraint(columnNames = {"warehouse_id", "inventory_item_id"}))
class ReplenishmentItemEntity {

    @Id
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "branch_id", nullable = false)
    private UUID branchId;

    @Column(name = "warehouse_id", nullable = false)
    private UUID warehouseId;

    @Column(name = "inventory_item_id", nullable = false)
    private UUID inventoryItemId;

    @Column(name = "target_quantity", nullable = false, precision = 12, scale = 4)
    private BigDecimal targetQuantity;

    protected ReplenishmentItemEntity() {
    }

    ReplenishmentItemEntity(UUID tenantId, UUID branchId, UUID warehouseId, UUID inventoryItemId) {
        this.id = UUID.randomUUID();
        this.tenantId = tenantId;
        this.branchId = branchId;
        this.warehouseId = warehouseId;
        this.inventoryItemId = inventoryItemId;
    }

    UUID getInventoryItemId() {
        return inventoryItemId;
    }

    BigDecimal getTargetQuantity() {
        return targetQuantity;
    }

    void completeUpTo(BigDecimal quantity) {
        this.targetQuantity = quantity;
    }
}
