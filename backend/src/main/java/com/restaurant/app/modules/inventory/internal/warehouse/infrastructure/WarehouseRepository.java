package com.restaurant.app.modules.inventory.internal.warehouse.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface WarehouseRepository extends JpaRepository<WarehouseEntity, UUID> {

    List<WarehouseEntity> findByTenantIdAndBranchId(UUID tenantId, UUID branchId);

    Optional<WarehouseEntity> findByTenantIdAndId(UUID tenantId, UUID id);

    Optional<WarehouseEntity> findByTenantIdAndBranchIdAndDefaultSalesPointTrue(UUID tenantId, UUID branchId);

    boolean existsByTenantIdAndBranchId(UUID tenantId, UUID branchId);

    /** Si otra petición los crea a la vez, esta no falla: se queda con los que ya están. */
    @Modifying
    @Query(value = """
        INSERT INTO inventory_warehouses
            (id, tenant_id, branch_id, name, warehouse_type, is_default_sales_point, is_active, created_at, version)
        VALUES (:id, :tenantId, :branchId, :name, :type, :salesPoint, TRUE, CURRENT_TIMESTAMP, 0)
        ON CONFLICT DO NOTHING
        """, nativeQuery = true)
    void insertIfAbsent(
        @Param("id") UUID id,
        @Param("tenantId") UUID tenantId,
        @Param("branchId") UUID branchId,
        @Param("name") String name,
        @Param("type") String type,
        @Param("salesPoint") boolean salesPoint
    );
}
