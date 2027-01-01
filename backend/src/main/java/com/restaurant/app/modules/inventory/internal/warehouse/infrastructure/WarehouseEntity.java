package com.restaurant.app.modules.inventory.internal.warehouse.infrastructure;

import com.restaurant.app.modules.inventory.internal.warehouse.domain.Warehouse;
import com.restaurant.app.modules.inventory.internal.warehouse.domain.WarehouseType;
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

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "inventory_warehouses", uniqueConstraints = {
    @UniqueConstraint(name = "uq_inventory_warehouse_name", columnNames = {"tenant_id", "branch_id", "name"})
})
class WarehouseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Column(name = "branch_id", nullable = false, updatable = false)
    private UUID branchId;

    @Column(name = "name", nullable = false, length = 80)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "warehouse_type", nullable = false, updatable = false, length = 20)
    private WarehouseType type;

    @Column(name = "is_default_sales_point", nullable = false, updatable = false)
    private boolean defaultSalesPoint;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected WarehouseEntity() {
    }

    WarehouseEntity(UUID tenantId, UUID branchId, String name, WarehouseType type, boolean defaultSalesPoint) {
        this.tenantId = tenantId;
        this.branchId = branchId;
        this.name = name;
        this.type = type;
        this.defaultSalesPoint = defaultSalesPoint;
    }

    void apply(Warehouse warehouse) {
        this.name = warehouse.name();
        this.active = warehouse.active();
    }

    Warehouse toDomain() {
        return new Warehouse(id, tenantId, branchId, name, type, defaultSalesPoint, active);
    }
}
