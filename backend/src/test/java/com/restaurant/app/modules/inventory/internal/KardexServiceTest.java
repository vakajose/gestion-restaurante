package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.common.domain.Branch;
import com.restaurant.app.core.common.domain.Tenant;
import com.restaurant.app.core.common.exception.ResourceConflictException;
import com.restaurant.app.core.common.repository.BranchRepository;
import com.restaurant.app.core.common.repository.TenantRepository;
import com.restaurant.app.modules.catalog.api.CatalogPublicApi;
import com.restaurant.app.modules.catalog.api.DishPriceDto;
import com.restaurant.app.modules.inventory.api.InitialStockRequest;
import com.restaurant.app.modules.inventory.api.KardexMovementDto;
import com.restaurant.app.modules.inventory.api.StockAdjustmentRequest;
import com.restaurant.app.modules.inventory.api.StockBalanceDto;
import com.restaurant.app.modules.pos.api.OrderItemSummary;
import com.restaurant.app.modules.pos.api.OrderPaidEvent;
import com.restaurant.app.modules.pos.api.OrderCancelledEvent;
import com.restaurant.app.modules.inventory.internal.warehouse.application.WarehouseService;
import com.restaurant.app.modules.inventory.internal.warehouse.domain.StoredProduct;
import com.restaurant.app.modules.inventory.internal.warehouse.domain.TransferLine;
import com.restaurant.app.modules.inventory.internal.warehouse.domain.Warehouse;
import com.restaurant.app.modules.inventory.internal.warehouse.domain.WarehouseType;
import com.restaurant.app.modules.configuration.api.ConfigurationPublicApi;
import com.restaurant.app.modules.configuration.api.ParameterScope;
import com.restaurant.app.modules.configuration.api.SystemParameter;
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
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class KardexServiceTest {

    @Autowired
    private ConfigurationPublicApi configurationPublicApi;

    @Autowired
    private WarehouseService warehouseService;

    @Autowired
    private KardexService kardexService;

    @Autowired
    private BranchStockRepository branchStockRepository;

    @Autowired
    private KardexMovementRepository kardexMovementRepository;

    @Autowired
    private InventoryItemRepository inventoryItemRepository;

    @Autowired
    private CatalogPublicApi catalogPublicApi;

    @Autowired
    private PreparedDishBufferRepository preparedDishBufferRepository;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private BranchRepository branchRepository;

    private UUID tenantId;
    private UUID branchId;

    @BeforeEach
    void setUp() {
        Tenant tenant = tenantRepository.findByNitOrTaxId("12345678").orElseThrow();
        Branch branch = branchRepository.findByTenantId(tenant.getId()).get(0);
        this.tenantId = tenant.getId();
        this.branchId = branch.getId();
    }

    @AfterEach
    void restoreStockOutPolicy() {
        // Las pruebas comparten la empresa de demostración.
        configurationPublicApi.resetOverride(
            SystemParameter.INVENTORY_STOCKOUT_POLICY.getKey(), ParameterScope.TENANT, tenantId, null);
    }

    @Test
    @DisplayName("Una venta descuenta solo del mostrador; lo que está en el almacén no se toca (ADR-0045)")
    void saleDeductsOnlyFromTheSalesCounter() {
        DishPriceDto burger = catalogPublicApi.getActiveMenuForBranch(tenantId, branchId).stream()
            .filter(d -> d.name().toLowerCase().contains("hamburguesa"))
            .findFirst()
            .orElseThrow();
        UUID meat = kardexService.getBranchStockSummary(tenantId, branchId).stream()
            .filter(s -> s.itemName().toLowerCase().contains("carne"))
            .findFirst()
            .orElseThrow()
            .inventoryItemId();
        List<Warehouse> places = warehouseService.list(tenantId, branchId);
        UUID counter = places.get(0).id();
        UUID storage = places.stream().filter(w -> w.type() == WarehouseType.STORAGE).findFirst().orElseThrow().id();
        BigDecimal inCounter = quantityIn(counter, meat);
        BigDecimal moved = new BigDecimal("1.0000");
        warehouseService.transfer(tenantId, UUID.randomUUID(), UUID.randomUUID(), counter, storage,
            List.of(new TransferLine(meat, moved)), null);
        BigDecimal stored = quantityIn(storage, meat);

        BigDecimal price = burger.effectivePrice();
        kardexService.processOrderDeduction(new OrderPaidEvent(
            UUID.randomUUID(), tenantId, branchId, UUID.randomUUID(), UUID.randomUUID(), "T-TEST-WH",
            List.of(new OrderItemSummary(burger.dishId(), burger.name(), 2, price, price.multiply(BigDecimal.valueOf(2)))),
            price.multiply(BigDecimal.valueOf(2)), "CASH", Instant.now()));

        assertThat(quantityIn(counter, meat))
            .isEqualByComparingTo(inCounter.subtract(moved).subtract(new BigDecimal("0.3000")));
        assertThat(quantityIn(storage, meat)).isEqualByComparingTo(stored);
    }

    private BigDecimal quantityIn(UUID warehouseId, UUID itemId) {
        return warehouseService.productsIn(tenantId, warehouseId).stream()
            .filter(p -> p.inventoryItemId().equals(itemId))
            .map(StoredProduct::quantity)
            .findFirst()
            .orElse(BigDecimal.ZERO);
    }

    @Test
    @DisplayName("Debe deducir insumos de receta en Kardex ante OrderPaidEvent (AUTOMATIC_PERMISSIVE)")
    void testProcessOrderDeduction_permissive() {
        List<DishPriceDto> menu = catalogPublicApi.getActiveMenuForBranch(tenantId, branchId);
        DishPriceDto burger = menu.stream()
            .filter(d -> d.name().toLowerCase().contains("hamburguesa"))
            .findFirst()
            .orElseThrow();

        List<StockBalanceDto> stockBefore = kardexService.getBranchStockSummary(tenantId, branchId);
        StockBalanceDto carneBefore = stockBefore.stream()
            .filter(s -> s.itemName().toLowerCase().contains("carne"))
            .findFirst()
            .orElseThrow();

        // 2 Hamburguesas -> requiere 2 * 0.150 = 0.300 KG de carne
        OrderPaidEvent event = new OrderPaidEvent(
            UUID.randomUUID(),
            tenantId,
            branchId,
            UUID.randomUUID(),
            UUID.randomUUID(),
            "T-TEST-01",
            List.of(new OrderItemSummary(burger.dishId(), burger.name(), 2, burger.effectivePrice(), burger.effectivePrice().multiply(BigDecimal.valueOf(2)))),
            burger.effectivePrice().multiply(BigDecimal.valueOf(2)),
            "CASH",
            Instant.now()
        );

        kardexService.processOrderDeduction(event);

        List<StockBalanceDto> stockAfter = kardexService.getBranchStockSummary(tenantId, branchId);
        StockBalanceDto carneAfter = stockAfter.stream()
            .filter(s -> s.itemName().toLowerCase().contains("carne"))
            .findFirst()
            .orElseThrow();

        assertThat(carneAfter.currentQuantity())
            .isEqualByComparingTo(carneBefore.currentQuantity().subtract(new BigDecimal("0.3000")));

        List<KardexMovementDto> movements = kardexService.getKardexMovements(tenantId, branchId, carneBefore.inventoryItemId());
        assertThat(movements).isNotEmpty();
        KardexMovementDto latest = movements.get(0);
        assertThat(latest.movementType()).isEqualTo("SALE_OUT");
        assertThat(latest.quantity()).isEqualByComparingTo(new BigDecimal("0.3000"));
    }

    @Test
    @DisplayName("Debe omitir deducción cuando la política al agotarse es No controlar")
    void testProcessOrderDeduction_manualIsolated() {
        configurationPublicApi.setOverride(SystemParameter.INVENTORY_STOCKOUT_POLICY, ParameterScope.TENANT, tenantId, null,
            "NOT_CONTROLLED", null, "prueba");

        List<DishPriceDto> menu = catalogPublicApi.getActiveMenuForBranch(tenantId, branchId);
        DishPriceDto burger = menu.stream()
            .filter(d -> d.name().toLowerCase().contains("hamburguesa"))
            .findFirst()
            .orElseThrow();

        List<StockBalanceDto> stockBefore = kardexService.getBranchStockSummary(tenantId, branchId);
        StockBalanceDto panBefore = stockBefore.stream()
            .filter(s -> s.itemName().toLowerCase().contains("pan"))
            .findFirst()
            .orElseThrow();

        OrderPaidEvent event = new OrderPaidEvent(
            UUID.randomUUID(),
            tenantId,
            branchId,
            UUID.randomUUID(),
            UUID.randomUUID(),
            "T-TEST-MANUAL",
            List.of(new OrderItemSummary(burger.dishId(), burger.name(), 3, burger.effectivePrice(), burger.effectivePrice().multiply(BigDecimal.valueOf(3)))),
            burger.effectivePrice().multiply(BigDecimal.valueOf(3)),
            "CASH",
            Instant.now()
        );

        kardexService.processOrderDeduction(event);

        List<StockBalanceDto> stockAfter = kardexService.getBranchStockSummary(tenantId, branchId);
        StockBalanceDto panAfter = stockAfter.stream()
            .filter(s -> s.itemName().toLowerCase().contains("pan"))
            .findFirst()
            .orElseThrow();

        assertThat(panAfter.currentQuantity()).isEqualByComparingTo(panBefore.currentQuantity());
    }

    @Test
    @DisplayName("Debe ajustar stock físicamente y registrar movimiento PHYSICAL_COUNT_ADJUSTMENT")
    void testAdjustStock() {
        List<InventoryItem> items = inventoryItemRepository.findByTenantIdAndDeletedAtIsNull(tenantId);
        InventoryItem queso = items.stream()
            .filter(i -> i.getName().toLowerCase().contains("queso"))
            .findFirst()
            .orElseThrow();

        StockAdjustmentRequest request = new StockAdjustmentRequest(
            queso.getId(),
            new BigDecimal("12.5000"),
            new BigDecimal("42.00"),
            "Conteo físico mensual"
        );

        StockBalanceDto adjusted = kardexService.adjustStock(tenantId, branchId, request, UUID.randomUUID());
        assertThat(adjusted.currentQuantity()).isEqualByComparingTo(new BigDecimal("12.5000"));
        assertThat(adjusted.averageUnitCost()).isEqualByComparingTo(new BigDecimal("42.00"));

        List<KardexMovementDto> movements = kardexService.getKardexMovements(tenantId, branchId, queso.getId());
        assertThat(movements).isNotEmpty();
        assertThat(movements.get(0).movementType()).isEqualTo("PHYSICAL_COUNT_ADJUSTMENT");
        assertThat(movements.get(0).balanceQuantity()).isEqualByComparingTo(new BigDecimal("12.5000"));
    }

    @Test
    @DisplayName("Debe registrar exitosamente INITIAL_STOCK cuando no existen movimientos previos en la sucursal")
    void testRegisterInitialStock_success() {
        Branch branch2 = branchRepository.save(new Branch(tenantId, "Sucursal Nueva Kardex", "America/La_Paz"));

        List<InventoryItem> items = inventoryItemRepository.findByTenantIdAndDeletedAtIsNull(tenantId);
        InventoryItem item = items.get(0);

        InitialStockRequest request = new InitialStockRequest(
            item.getId(),
            new BigDecimal("25.0000"),
            new BigDecimal("15.50")
        );

        kardexService.registerInitialStock(tenantId, branch2.getId(), request);

        List<StockBalanceDto> summary = kardexService.getBranchStockSummary(tenantId, branch2.getId());
        StockBalanceDto stockItem = summary.stream()
            .filter(s -> s.inventoryItemId().equals(item.getId()))
            .findFirst()
            .orElseThrow();

        assertThat(stockItem.currentQuantity()).isEqualByComparingTo(new BigDecimal("25.0000"));
        assertThat(stockItem.averageUnitCost()).isEqualByComparingTo(new BigDecimal("15.50"));

        List<KardexMovementDto> movements = kardexService.getKardexMovements(tenantId, branch2.getId(), item.getId());
        assertThat(movements).hasSize(1);
        assertThat(movements.get(0).movementType()).isEqualTo("INITIAL_STOCK");
        assertThat(movements.get(0).quantity()).isEqualByComparingTo(new BigDecimal("25.0000"));
        assertThat(movements.get(0).unitCost()).isEqualByComparingTo(new BigDecimal("15.50"));
    }

    @Test
    @DisplayName("Debe rechazar con IllegalStateException (Conflict) si el insumo ya cuenta con movimientos previos")
    void testRegisterInitialStock_conflictWhenMovementsExist() {
        List<InventoryItem> items = inventoryItemRepository.findByTenantIdAndDeletedAtIsNull(tenantId);
        InventoryItem carne = items.stream()
            .filter(i -> i.getName().toLowerCase().contains("carne"))
            .findFirst()
            .orElseThrow();

        InitialStockRequest request = new InitialStockRequest(
            carne.getId(),
            new BigDecimal("50.0000"),
            new BigDecimal("30.00")
        );

        // Ya fue sembrada la carne en demo branch con INITIAL_STOCK
        assertThatThrownBy(() -> kardexService.registerInitialStock(tenantId, branchId, request))
            .isInstanceOf(ResourceConflictException.class);
    }

    @Test
    @DisplayName("Debe reincorporar stock con CANCELLATION_REVERSAL ante OrderCancelledEvent con wasPrepared=false")
    void testProcessOrderCancellation_notPrepared_reversesStock() {
        List<DishPriceDto> menu = catalogPublicApi.getActiveMenuForBranch(tenantId, branchId);
        DishPriceDto burger = menu.stream()
            .filter(d -> d.name().toLowerCase().contains("hamburguesa"))
            .findFirst()
            .orElseThrow();

        List<StockBalanceDto> stockBefore = kardexService.getBranchStockSummary(tenantId, branchId);
        StockBalanceDto carneBefore = stockBefore.stream()
            .filter(s -> s.itemName().toLowerCase().contains("carne"))
            .findFirst()
            .orElseThrow();

        UUID orderId = UUID.randomUUID();
        // 1. Simular venta cobrada (OrderPaidEvent)
        OrderPaidEvent paidEvent = new OrderPaidEvent(
            UUID.randomUUID(),
            tenantId,
            branchId,
            orderId,
            UUID.randomUUID(),
            "T-CANCEL-01",
            List.of(new OrderItemSummary(burger.dishId(), burger.name(), 2, burger.effectivePrice(), burger.effectivePrice().multiply(BigDecimal.valueOf(2)))),
            burger.effectivePrice().multiply(BigDecimal.valueOf(2)),
            "CASH",
            Instant.now()
        );
        kardexService.processOrderDeduction(paidEvent);

        // 2. Simular cancelación con wasPrepared=false
        OrderCancelledEvent cancelledEvent = new OrderCancelledEvent(
            UUID.randomUUID(),
            tenantId,
            branchId,
            orderId,
            UUID.randomUUID(),
            "T-CANCEL-01",
            burger.effectivePrice().multiply(BigDecimal.valueOf(2)),
            "CASH",
            false,
            "CANCELLATION_REVERSAL",
            List.of(new OrderItemSummary(burger.dishId(), burger.name(), 2, burger.effectivePrice(), burger.effectivePrice().multiply(BigDecimal.valueOf(2)))),
            Instant.now(),
            UUID.randomUUID(),
            UUID.randomUUID()
        );
        kardexService.processOrderCancellation(cancelledEvent);

        // 3. El saldo final debe coincidir con el saldo antes de la venta
        List<StockBalanceDto> stockAfter = kardexService.getBranchStockSummary(tenantId, branchId);
        StockBalanceDto carneAfter = stockAfter.stream()
            .filter(s -> s.itemName().toLowerCase().contains("carne"))
            .findFirst()
            .orElseThrow();

        assertThat(carneAfter.currentQuantity()).isEqualByComparingTo(carneBefore.currentQuantity());

        // Verificar movimiento en kardex
        List<KardexMovementDto> movements = kardexService.getKardexMovements(tenantId, branchId, carneBefore.inventoryItemId());
        boolean hasReversal = movements.stream().anyMatch(m -> "CANCELLATION_REVERSAL".equals(m.movementType()));
        assertThat(hasReversal).isTrue();
    }

    @Test
    @DisplayName("Debe registrar plato en buffer de vitrina ante OrderCancelledEvent con wasPrepared=true y ALLOW_AUTO_BUFFER_REUSE")
    void testProcessOrderCancellation_prepared_createsBufferRecord() {
        List<DishPriceDto> menu = catalogPublicApi.getActiveMenuForBranch(tenantId, branchId);
        DishPriceDto burger = menu.stream()
            .filter(d -> d.name().toLowerCase().contains("hamburguesa"))
            .findFirst()
            .orElseThrow();

        UUID orderId = UUID.randomUUID();
        OrderCancelledEvent cancelledEvent = new OrderCancelledEvent(
            UUID.randomUUID(),
            tenantId,
            branchId,
            orderId,
            UUID.randomUUID(),
            "T-CANCEL-02",
            burger.effectivePrice(),
            "CASH",
            true, // wasPrepared = true
            "ALLOW_AUTO_BUFFER_REUSE",
            List.of(new OrderItemSummary(burger.dishId(), burger.name(), 1, burger.effectivePrice(), burger.effectivePrice())),
            Instant.now(),
            UUID.randomUUID(),
            UUID.randomUUID()
        );

        kardexService.processOrderCancellation(cancelledEvent);

        List<PreparedDishBuffer> buffers = preparedDishBufferRepository.findByTenantIdAndBranchIdAndDishIdAndIsConsumedFalse(
            tenantId, branchId, burger.dishId()
        );
        assertThat(buffers).isNotEmpty();
        assertThat(buffers.get(0).getQuantity()).isEqualTo(1);
    }

    @Test
    @DisplayName("TASK-802 / PB-076: Debe procesar políticas multi-rubro RESTOCK_OR_DAMAGE (RETURN_IN / WASTE_OUT) y NO_PHYSICAL_IMPACT")
    void testProcessOrderCancellation_multiVerticalPolicies() {
        List<DishPriceDto> menu = catalogPublicApi.getActiveMenuForBranch(tenantId, branchId);
        DishPriceDto burger = menu.stream()
            .filter(d -> d.name().toLowerCase().contains("hamburguesa"))
            .findFirst()
            .orElseThrow();

        StockBalanceDto carneStart = kardexService.getBranchStockSummary(tenantId, branchId).stream()
            .filter(s -> s.itemName().toLowerCase().contains("carne"))
            .findFirst()
            .orElseThrow();

        // 1. RESTOCK_OR_DAMAGE + RESTOCK -> registra RETURN_IN y reincorpora stock
        UUID restockOrderId = UUID.randomUUID();
        kardexService.processOrderDeduction(new OrderPaidEvent(
            UUID.randomUUID(), tenantId, branchId, restockOrderId, UUID.randomUUID(), "T-RET-1",
            List.of(new OrderItemSummary(burger.dishId(), burger.name(), 2, burger.effectivePrice(), burger.effectivePrice().multiply(BigDecimal.valueOf(2)))),
            burger.effectivePrice().multiply(BigDecimal.valueOf(2)), "CASH", Instant.now()
        ));
        kardexService.processOrderCancellation(new OrderCancelledEvent(
            UUID.randomUUID(), tenantId, branchId, restockOrderId, UUID.randomUUID(), "T-RET-1",
            burger.effectivePrice().multiply(BigDecimal.valueOf(2)), "CASH", false, "RESTOCK_RETURN_IN",
            List.of(new OrderItemSummary(burger.dishId(), burger.name(), 2, burger.effectivePrice(), burger.effectivePrice().multiply(BigDecimal.valueOf(2)))),
            Instant.now(), UUID.randomUUID(), UUID.randomUUID(),
            "RESTOCK_OR_DAMAGE", "RESTOCK"
        ));

        StockBalanceDto carneAfterRestock = kardexService.getBranchStockSummary(tenantId, branchId).stream()
            .filter(s -> s.itemName().toLowerCase().contains("carne"))
            .findFirst()
            .orElseThrow();
        assertThat(carneAfterRestock.currentQuantity()).isEqualByComparingTo(carneStart.currentQuantity());
        assertThat(kardexService.getKardexMovements(tenantId, branchId, carneStart.inventoryItemId()))
            .anyMatch(m -> "RETURN_IN".equals(m.movementType()) && restockOrderId.equals(m.referenceId()));

        // 2. RESTOCK_OR_DAMAGE + WASTE -> registra WASTE_OUT sin devolver stock
        UUID wasteOrderId = UUID.randomUUID();
        kardexService.processOrderCancellation(new OrderCancelledEvent(
            UUID.randomUUID(), tenantId, branchId, wasteOrderId, UUID.randomUUID(), "T-WST-1",
            burger.effectivePrice(), "CASH", true, "WASTE_ADJUSTMENT",
            List.of(new OrderItemSummary(burger.dishId(), burger.name(), 1, burger.effectivePrice(), burger.effectivePrice())),
            Instant.now(), UUID.randomUUID(), UUID.randomUUID(),
            "RESTOCK_OR_DAMAGE", "WASTE"
        ));
        assertThat(kardexService.getKardexMovements(tenantId, branchId, carneStart.inventoryItemId()))
            .anyMatch(m -> "WASTE_OUT".equals(m.movementType()) && wasteOrderId.equals(m.referenceId()));

        // 3. NO_PHYSICAL_IMPACT -> cero movimientos generados
        UUID noImpactOrderId = UUID.randomUUID();
        kardexService.processOrderCancellation(new OrderCancelledEvent(
            UUID.randomUUID(), tenantId, branchId, noImpactOrderId, UUID.randomUUID(), "T-SRV-1",
            burger.effectivePrice(), "DIGITAL", false, "NO_PHYSICAL_IMPACT",
            List.of(new OrderItemSummary(burger.dishId(), burger.name(), 1, burger.effectivePrice(), burger.effectivePrice())),
            Instant.now(), UUID.randomUUID(), UUID.randomUUID(),
            "NO_PHYSICAL_IMPACT", "NONE"
        ));
        assertThat(kardexService.getKardexMovements(tenantId, branchId, carneStart.inventoryItemId()))
            .noneMatch(m -> noImpactOrderId.equals(m.referenceId()));
    }
}
