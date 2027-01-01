package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.common.domain.Branch;
import com.restaurant.app.core.common.domain.Tenant;
import com.restaurant.app.core.common.repository.BranchRepository;
import com.restaurant.app.core.common.repository.TenantRepository;
import com.restaurant.app.core.security.TenantContext;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.catalog.api.CatalogPublicApi;
import com.restaurant.app.modules.catalog.api.InventoryStrategy;
import com.restaurant.app.modules.inventory.api.InitialStockRequest;
import com.restaurant.app.modules.inventory.api.InventoryPublicApi;
import com.restaurant.app.modules.inventory.api.KardexMovementDto;
import com.restaurant.app.modules.pos.api.OrderItemSummary;
import com.restaurant.app.modules.pos.api.OrderPaidEvent;
import com.restaurant.app.modules.inventory.internal.warehouse.application.SalesCounters;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class InventoryStrategyFactoryTest {

    @Autowired
    private InventoryPublicApi inventoryPublicApi;

    @Autowired
    private CatalogPublicApi catalogPublicApi;

    @Autowired
    private SalesCounters salesCounters;

    @Autowired
    private BranchStockRepository branchStockRepository;

    @Autowired
    private KardexMovementRepository kardexMovementRepository;

    @Autowired
    private KardexService kardexService;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private BranchRepository branchRepository;

    @Autowired
    private org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;

    private UUID tenantId;
    private UUID branchId;
    private UUID dishBomId;
    private UUID dishUnitId;
    private UUID dishCommercialId;
    private UUID itemCarneId;
    private UUID itemEmpanadaId;

    @BeforeEach
    void setUp() {
        Tenant tenant = tenantRepository.save(new Tenant("Restaurante Strategy Test", "strategy-test"));
        tenantId = tenant.getId();

        Branch branch = branchRepository.save(new Branch(tenantId, "Sucursal Inventario", "America/La_Paz"));
        branchId = branch.getId();

        TenantContextHolder.set(new TenantContext(
            tenantId,
            branchId,
            UUID.randomUUID(),
            "admin_strat",
            "ADMIN_TENANT"
        ));

        // Artículo de Inventario: Carne Molida
        itemCarneId = UUID.randomUUID();
        jdbcTemplate.update(
            "INSERT INTO inventory_items (id, tenant_id, code, name, unit, item_type, item_nature, track_lots, track_expiration, rotation_policy, base_unit_cost, current_stock, min_stock, is_active, created_at, updated_at, version) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
            itemCarneId, tenantId, "ING-CARNE", "Carne Molida", "KG", "RAW", "RAW_MATERIAL", false, false, "NONE", new BigDecimal("40.00"), BigDecimal.ZERO, new BigDecimal("5.0000"), true, Instant.now(), Instant.now(), 0L
        );

        // Stock inicial del insumo carne (10.0000 KG)
        inventoryPublicApi.registerInitialStock(
            tenantId,
            branchId,
            new InitialStockRequest(itemCarneId, new BigDecimal("10.0000"), new BigDecimal("40.00"))
        );

        // Artículo de Inventario: Empanada de Queso (1:1 con vendible DIRECT_UNIT)
        itemEmpanadaId = UUID.randomUUID();
        jdbcTemplate.update(
            "INSERT INTO inventory_items (id, tenant_id, code, name, unit, item_type, item_nature, track_lots, track_expiration, rotation_policy, base_unit_cost, current_stock, min_stock, is_active, created_at, updated_at, version) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
            itemEmpanadaId, tenantId, "UNIT-01", "Empanada de Queso", "UND", "RAW", "MERCHANDISE", false, false, "NONE", new BigDecimal("4.50"), BigDecimal.ZERO, new BigDecimal("5.0000"), true, Instant.now(), Instant.now(), 0L
        );

        UUID categoryId = UUID.randomUUID();
        jdbcTemplate.update(
            "INSERT INTO categories (id, tenant_id, name, icon, sort_order, code_prefix, created_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
            categoryId, tenantId, "General", "utensils", 1, "GEN", Instant.now()
        );

        // 1. Plato RECIPE_BOM_STRICT: Hamburguesa con receta de 0.2000 KG de carne
        dishBomId = UUID.randomUUID();
        jdbcTemplate.update(
            "INSERT INTO dishes (id, tenant_id, branch_id, category_id, code, name, description, sale_price, is_active, created_at, version, inventory_strategy, allow_negative_stock_override, item_type, inventory_qty_per_sale) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
            dishBomId, tenantId, branchId, categoryId, "BOM-01", "Hamburguesa BOM", "Con receta", new BigDecimal("35.00"), true, Instant.now(), 0L, "RECIPE_BOM_STRICT", false, "PHYSICAL_PRODUCT", BigDecimal.ONE
        );
        jdbcTemplate.update(
            "INSERT INTO dish_recipes (id, dish_id, inventory_item_id, quantity) VALUES (?, ?, ?, ?)",
            UUID.randomUUID(), dishBomId, itemCarneId, new BigDecimal("0.2000")
        );

        // 2. Plato DISH_AS_INVENTORY_UNIT: Empanada (enlazada a inventory_items)
        dishUnitId = UUID.randomUUID();
        jdbcTemplate.update(
            "INSERT INTO dishes (id, tenant_id, branch_id, category_id, code, name, description, sale_price, is_active, created_at, version, inventory_strategy, allow_negative_stock_override, item_type, inventory_item_id, inventory_qty_per_sale) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
            dishUnitId, tenantId, branchId, categoryId, "UNIT-01", "Empanada de Queso", "Unidad física", new BigDecimal("8.00"), true, Instant.now(), 0L, "DISH_AS_INVENTORY_UNIT", false, "PHYSICAL_PRODUCT", itemEmpanadaId, BigDecimal.ONE
        );

        // Stock del artículo empanada en branch_stock (20 unidades)
        branchStockRepository.save(new BranchStock(
            tenantId,
            branchId,
            salesCounters.salesPointOf(tenantId, branchId),
            itemEmpanadaId,
            new BigDecimal("20.0000"),
            new BigDecimal("4.50")
        ));

        // 3. Plato COMMERCIAL_NO_INVENTORY: Bebida comercial sin control de stock
        dishCommercialId = UUID.randomUUID();
        jdbcTemplate.update(
            "INSERT INTO dishes (id, tenant_id, branch_id, category_id, code, name, description, sale_price, is_active, created_at, version, inventory_strategy, allow_negative_stock_override, item_type, inventory_qty_per_sale) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
            dishCommercialId, tenantId, branchId, categoryId, "COM-01", "Bebida Comercial Libre", "Sin stock", new BigDecimal("12.00"), true, Instant.now(), 0L, "COMMERCIAL_NO_INVENTORY", true, "PHYSICAL_PRODUCT", BigDecimal.ONE
        );
    }

    @AfterEach
    void tearDown() {
        TenantContextHolder.clear();
    }

    @Test
    @DisplayName("TC-INV-005: Deducción Polimórfica según Estrategia de Inventario (PB-044)")
    void testPolymorphicInventoryDeduction() {
        UUID eventId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        OrderPaidEvent event = new OrderPaidEvent(
            eventId,
            tenantId,
            branchId,
            orderId,
            UUID.randomUUID(),
            "T-STRATEGY-01",
            List.of(
                new OrderItemSummary(dishBomId, "Hamburguesa BOM", 1, new BigDecimal("35.00"), new BigDecimal("35.00")),
                new OrderItemSummary(dishUnitId, "Empanada de Queso", 1, new BigDecimal("8.00"), new BigDecimal("8.00")),
                new OrderItemSummary(dishCommercialId, "Bebida Comercial Libre", 1, new BigDecimal("12.00"), new BigDecimal("12.00"))
            ),
            new BigDecimal("55.00"),
            "CASH",
            Instant.now()
        );

        // Procesar deducción polimórfica
        kardexService.processOrderDeduction(event);

        // 1. Verificación RECIPE_BOM_STRICT:
        // El insumo carne debe haber bajado de 10.0000 a 9.8000
        var carneStock = branchStockRepository.findByTenantIdAndBranchIdAndWarehouseIdAndInventoryItemId(tenantId, branchId, salesCounters.salesPointOf(tenantId, branchId), itemCarneId).orElseThrow();
        assertThat(carneStock.getCurrentQuantity()).isEqualByComparingTo(new BigDecimal("9.8000"));

        var carneMovements = kardexMovementRepository.findByTenantIdAndBranchIdAndInventoryItemIdOrderByMovementDateDesc(tenantId, branchId, itemCarneId);
        assertThat(carneMovements).anyMatch(m -> "SALE_OUT".equals(m.getMovementType()) &&
            m.getQuantity().compareTo(new BigDecimal("0.2000")) == 0 &&
            orderId.equals(m.getReferenceId()));

        // 2. Verificación DISH_AS_INVENTORY_UNIT:
        // El artículo vinculado debe haber bajado de 20.0000 a 19.0000 en el maestro único
        var dishStock = branchStockRepository.findByTenantIdAndBranchIdAndWarehouseIdAndInventoryItemId(tenantId, branchId, salesCounters.salesPointOf(tenantId, branchId), itemEmpanadaId).orElseThrow();
        assertThat(dishStock.getCurrentQuantity()).isEqualByComparingTo(new BigDecimal("19.0000"));

        var dishMovements = kardexMovementRepository.findByTenantIdAndBranchIdAndInventoryItemIdOrderByMovementDateDesc(tenantId, branchId, itemEmpanadaId);
        assertThat(dishMovements).hasSize(1);
        assertThat(dishMovements.get(0).getMovementType()).isEqualTo("SALE_OUT");
        assertThat(dishMovements.get(0).getQuantity()).isEqualByComparingTo(new BigDecimal("1.0000"));
        assertThat(dishMovements.get(0).getReferenceId()).isEqualTo(orderId);

        // 3. Verificación COMMERCIAL_NO_INVENTORY:
        // Ningún movimiento adicional generado para el plato comercial (solo los 2 artículos vinculados)
        assertThat(kardexMovementRepository.findByTenantIdAndBranchIdOrderByMovementDateDesc(tenantId, branchId).stream()
                .filter(m -> orderId.equals(m.getReferenceId()))
                .toList())
            .hasSize(2)
            .extracting(KardexMovement::getInventoryItemId)
            .containsExactlyInAnyOrder(itemCarneId, itemEmpanadaId);
    }
}
