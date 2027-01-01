package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.common.domain.Branch;
import com.restaurant.app.core.common.domain.Tenant;
import com.restaurant.app.core.common.repository.BranchRepository;
import com.restaurant.app.core.common.repository.TenantRepository;
import com.restaurant.app.core.security.JwtService;
import com.restaurant.app.core.security.SystemPermissions;
import com.restaurant.app.modules.inventory.api.InventoryItemType;
import com.restaurant.app.modules.pos.api.ModifierItemSummary;
import com.restaurant.app.modules.pos.api.OrderItemSummary;
import com.restaurant.app.modules.pos.api.OrderPaidEvent;
import com.restaurant.app.modules.inventory.internal.warehouse.application.SalesCounters;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** BUG-1111: cada venta descuenta su stock aunque varias se cobren a la vez. */
@SpringBootTest
@ActiveProfiles("test")
class ConcurrentSalesDeductionTest {

    private static final int SALES = 24;
    private static final BigDecimal INITIAL = new BigDecimal("100");

    @Autowired
    private KardexService kardexService;
    @Autowired
    private SalesCounters salesCounters;

    @Autowired
    private BranchStockRepository branchStockRepository;
    @Autowired
    private InventoryItemRepository inventoryItemRepository;
    @Autowired
    private KardexMovementRepository kardexMovementRepository;
    @Autowired
    private TenantRepository tenantRepository;
    @Autowired
    private BranchRepository branchRepository;

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private JwtService jwtService;
    @Autowired
    private JdbcTemplate jdbc;

    private Tenant tenant;
    private Branch central;
    private Branch south;
    private UUID beef;
    private UUID cheese;

    @BeforeEach
    void setUp() {
        tenant = tenantRepository.save(new Tenant("Ventas simultáneas", "conc-" + UUID.randomUUID()));
        central = branchRepository.save(new Branch(tenant.getId(), "Central", "America/La_Paz"));
        south = branchRepository.save(new Branch(tenant.getId(), "Sur", "America/La_Paz"));
        beef = itemWithStock("CARNE", central, south);
        cheese = itemWithStock("QUESO", central);
    }

    @AfterEach
    void tearDown() {
        jdbc.update("DELETE FROM dish_recipes WHERE dish_id IN (SELECT id FROM dishes WHERE tenant_id = ?)", tenant.getId());
        jdbc.update("DELETE FROM dishes WHERE tenant_id = ?", tenant.getId());
        jdbc.update("DELETE FROM categories WHERE tenant_id = ?", tenant.getId());
        kardexMovementRepository.deleteAll(kardexMovementRepository.findAll().stream()
            .filter(m -> tenant.getId().equals(m.getTenantId())).toList());
        branchStockRepository.deleteAll(branchStockRepository.findByTenantId(tenant.getId()));
        inventoryItemRepository.deleteAllById(List.of(beef, cheese));
        branchRepository.deleteAll(List.of(central, south));
        tenantRepository.delete(tenant);
    }

    @Test
    @DisplayName("Ventas simultáneas del mismo producto descuentan todas")
    void sameItemInOneBranch() throws Exception {
        sellAtOnce(IntStream.range(0, SALES).mapToObj(i -> sale(central, beef)).toList());

        assertThat(stockOf(central, beef)).isEqualByComparingTo("76");
        assertThat(totalOf(beef)).isEqualByComparingTo("176");
        assertThat(kardexMovementRepository
            .findByTenantIdAndBranchIdAndInventoryItemIdOrderByMovementDateDesc(tenant.getId(), central.getId(), beef))
            .hasSize(SALES);
    }

    @Test
    @DisplayName("Dos sucursales venden el mismo producto a la vez y el total de la empresa cuadra")
    void sameItemInTwoBranches() throws Exception {
        sellAtOnce(IntStream.range(0, SALES).mapToObj(i -> sale(i % 2 == 0 ? central : south, beef)).toList());

        assertThat(stockOf(central, beef)).isEqualByComparingTo("88");
        assertThat(stockOf(south, beef)).isEqualByComparingTo("88");
        assertThat(totalOf(beef)).isEqualByComparingTo("176");
    }

    @Test
    @DisplayName("Pedidos con los mismos productos en distinto orden no se bloquean entre sí")
    void sameItemsInOppositeOrder() throws Exception {
        sellAtOnce(IntStream.range(0, SALES)
            .mapToObj(i -> i % 2 == 0 ? sale(central, beef, cheese) : sale(central, cheese, beef)).toList());

        assertThat(stockOf(central, beef)).isEqualByComparingTo("76");
        assertThat(stockOf(central, cheese)).isEqualByComparingTo("76");
    }

    @Test
    @DisplayName("Ventas simultáneas de un plato con receta descuentan todos sus insumos")
    void sameDishWithRecipe() throws Exception {
        UUID burger = dishWithRecipe(beef, cheese);

        sellAtOnce(IntStream.range(0, SALES)
            .mapToObj(i -> order(central, List.of(new OrderItemSummary(
                burger, "Hamburguesa", 1, BigDecimal.TEN, BigDecimal.TEN))))
            .toList());

        assertThat(stockOf(central, beef)).isEqualByComparingTo("76");
        assertThat(stockOf(central, cheese)).isEqualByComparingTo("76");
        assertThat(totalOf(cheese)).isEqualByComparingTo("76");
    }

    private void sellAtOnce(List<OrderPaidEvent> sales) throws InterruptedException {
        CountDownLatch start = new CountDownLatch(1);
        List<String> failures = new ArrayList<>();
        try (var pool = Executors.newFixedThreadPool(8)) {
            List<Future<?>> running = new ArrayList<>();
            for (OrderPaidEvent sale : sales) {
                running.add(pool.submit(() -> {
                    start.await();
                    kardexService.processOrderDeduction(sale);
                    return null;
                }));
            }
            start.countDown();
            for (Future<?> one : running) {
                try {
                    one.get();
                } catch (ExecutionException ex) {
                    failures.add(ex.getCause().getClass().getSimpleName());
                }
            }
        }
        assertThat(failures).as("ventas que no descontaron stock").isEmpty();
    }

    private OrderPaidEvent sale(Branch branch, UUID... itemIds) {
        List<OrderItemSummary> lines = Arrays.stream(itemIds)
            .map(id -> new OrderItemSummary(
                null, "Plato", 1, BigDecimal.TEN, BigDecimal.TEN, null, List.of(),
                List.of(new ModifierItemSummary(UUID.randomUUID(), "Extra", id, BigDecimal.ONE))
            ))
            .toList();
        return order(branch, lines);
    }

    private OrderPaidEvent order(Branch branch, List<OrderItemSummary> lines) {
        return new OrderPaidEvent(
            UUID.randomUUID(), tenant.getId(), branch.getId(), UUID.randomUUID(), UUID.randomUUID(),
            "T-CONC", lines, BigDecimal.TEN, "CASH", Instant.now()
        );
    }

    private UUID dishWithRecipe(UUID... itemIds) throws Exception {
        String token = "Bearer " + jwtService.generateToken(
            UUID.randomUUID(), "admin", "ADMIN_TENANT", tenant.getId(), central.getId(), "conc",
            List.copyOf(SystemPermissions.ALL_PERMISSIONS));
        String category = create("/api/v1/catalog/categories", token, """
            {"name": "Platos", "codePrefix": "PLA"}""");
        String recipe = Arrays.stream(itemIds)
            .map("{\"inventoryItemId\": \"%s\", \"quantity\": 1}"::formatted)
            .collect(Collectors.joining(","));
        return UUID.fromString(create("/api/v1/catalog/dishes", token, """
            {"categoryId": "%s", "branchId": "%s", "code": "PLA-1", "name": "Hamburguesa", "salePrice": 10,
             "isActive": true, "inventoryStrategy": "RECIPE_BOM_STRICT", "itemType": "PHYSICAL_PRODUCT",
             "recipeItems": [%s]}""".formatted(category, central.getId(), recipe)));
    }

    private String create(String path, String token, String body) throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        String response = mockMvc.perform(post(path).header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("id").asString();
    }

    private UUID itemWithStock(String code, Branch... branches) {
        BigDecimal total = INITIAL.multiply(BigDecimal.valueOf(branches.length));
        UUID id = inventoryItemRepository.save(new InventoryItem(
            tenant.getId(), null, code, code, "UND", InventoryItemType.RAW, BigDecimal.ONE, total, BigDecimal.ZERO, true
        )).getId();
        for (Branch branch : branches) {
            branchStockRepository.save(new BranchStock(tenant.getId(), branch.getId(), salesCounters.salesPointOf(tenant.getId(), branch.getId()), id, INITIAL, BigDecimal.ONE));
        }
        return id;
    }

    private BigDecimal stockOf(Branch branch, UUID itemId) {
        return branchStockRepository
            .findByTenantIdAndBranchIdAndWarehouseIdAndInventoryItemId(tenant.getId(), branch.getId(), salesCounters.salesPointOf(tenant.getId(), branch.getId()), itemId)
            .orElseThrow().getCurrentQuantity();
    }

    private BigDecimal totalOf(UUID itemId) {
        return inventoryItemRepository.findById(itemId).orElseThrow().getCurrentStock();
    }
}
