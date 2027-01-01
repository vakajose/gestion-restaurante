package com.restaurant.app.modules.inventory.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.restaurant.app.core.common.domain.Branch;
import com.restaurant.app.core.common.domain.Tenant;
import com.restaurant.app.core.common.repository.BranchRepository;
import com.restaurant.app.core.common.repository.TenantRepository;
import com.restaurant.app.core.security.AppUser;
import com.restaurant.app.core.security.AppUserRepository;
import com.restaurant.app.core.security.JwtService;
import com.restaurant.app.core.security.SystemPermissions;
import com.restaurant.app.modules.configuration.api.ConfigurationPublicApi;
import com.restaurant.app.modules.configuration.api.ParameterScope;
import com.restaurant.app.modules.configuration.api.SystemParameter;
import com.restaurant.app.core.inventory.api.StockAvailabilityPort;
import com.restaurant.app.core.security.TenantContext;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.pos.api.OrderCancelledEvent;
import com.restaurant.app.modules.pos.api.OrderItemSummary;
import com.restaurant.app.modules.pos.api.OrderPaidEvent;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Mostradores propios: cada turno vende, cuenta y pide para el suyo (ADR-0045 §4.6). */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class OwnCounterIntegrationTest {

    @Autowired private WebApplicationContext context;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TenantRepository tenantRepository;
    @Autowired private BranchRepository branchRepository;
    @Autowired private AppUserRepository appUserRepository;
    @Autowired private JwtService jwtService;
    @Autowired private ConfigurationPublicApi configuration;
    @Autowired private KardexService kardexService;
    @Autowired private StockAvailabilityPort availability;

    private MockMvc mockMvc;
    private Tenant tenant;
    private UUID tenantId;
    private UUID branchId;
    private UUID lastUser;
    private String admin;
    private UUID anaId;
    private String ana;
    private String beto;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        tenant = tenantRepository.save(new Tenant("Puestos " + suffix, "pu-" + suffix));
        tenantId = tenant.getId();
        branchId = branchRepository.save(new Branch(tenantId, "Sucursal Central", "America/La_Paz")).getId();
        admin = tokenFor("ADMIN_TENANT", List.copyOf(SystemPermissions.ALL_PERMISSIONS));
        ana = tokenFor("CASHIER", List.copyOf(SystemPermissions.getDefaultPermissionsForRole("CASHIER")));
        anaId = lastUser;
        beto = tokenFor("CASHIER", List.copyOf(SystemPermissions.getDefaultPermissionsForRole("CASHIER")));
        configuration.setOverride(SystemParameter.FINANCE_SHIFT_CONCURRENCY_MODE, ParameterScope.BRANCH,
            tenantId, branchId, "INDIVIDUAL_PER_CASHIER", UUID.randomUUID(), "test");
        configuration.setOverride(SystemParameter.INVENTORY_STOCKOUT_POLICY, ParameterScope.BRANCH,
            tenantId, branchId, "BLOCK", UUID.randomUUID(), "test");
    }

    @Test
    @DisplayName("Cada cajero abre en un mostrador libre y sus ventas salen de él")
    void salesLeaveTheShiftCounter() throws Exception {
        UUID soda = createItem("SODA", 10);
        UUID dish = createDish("Soda", soda);
        UUID main = counterId();
        UUID second = secondCounterWith(soda, 4);

        JsonNode offered = offeredTo(ana);
        assertThat(offered.get("selectable").asBoolean()).isTrue();
        assertThat(offered.get("counters")).hasSize(2);

        JsonNode anaShift = open(ana, second);
        assertThat(anaShift.get("counterId").asText()).isEqualTo(second.toString());
        send(post("/api/v1/finance/shifts/open"), beto, openBody(second)).andExpect(status().is4xxClientError());
        JsonNode betoShift = open(beto, null);
        assertThat(betoShift.get("counterId").asText()).isEqualTo(main.toString());

        sell(id(anaShift), dish, 3);

        assertThat(stockAt(second, soda)).isEqualByComparingTo("1");
        assertThat(stockAt(main, soda)).isEqualByComparingTo("6");
        assertThat(available(anaId, dish, 2)).isFalse();
        assertThat(available(lastUser, dish, 2)).isTrue();
        JsonNode counted = ok(send(get("/api/v1/inventory/counter-counts/" + id(anaShift)), admin, null));
        assertThat(counted.get("lines").get(0).get("openingQuantity").decimalValue()).isEqualByComparingTo("1");
    }

    @Test
    @DisplayName("Lo anulado vuelve al mostrador que lo vendió")
    void cancelledSalesReturnToTheShiftCounter() throws Exception {
        UUID soda = createItem("SODA", 10);
        UUID dish = createDish("Soda", soda);
        UUID main = counterId();
        UUID second = secondCounterWith(soda, 4);
        UUID shift = id(open(ana, second));
        UUID order = UUID.randomUUID();
        sell(order, shift, dish, 3);

        cancel(order, shift, dish, 3);

        assertThat(stockAt(second, soda)).isEqualByComparingTo("4");
        assertThat(stockAt(main, soda)).isEqualByComparingTo("6");
    }

    @Test
    @DisplayName("Sin elegir se usa el último mostrador del cajero si está libre")
    void remembersTheLastCounter() throws Exception {
        createDish("Soda", createItem("SODA", 10));
        UUID second = secondCounterWith(createItem("AGUA", 10), 2);
        closeCountingAsIs(id(open(ana, second)));

        assertThat(offeredTo(ana).get("suggestedId").asText()).isEqualTo(second.toString());
        assertThat(open(ana, null).get("counterId").asText()).isEqualTo(second.toString());
    }

    @Test
    @DisplayName("Con un solo mostrador, el segundo cajero no abre turno propio hasta que haya otro")
    void oneCounterAllowsOneOwnShift() throws Exception {
        createDish("Soda", createItem("SODA", 10));
        assertThat(open(ana, null).get("counterId").asText()).isEqualTo(counterId().toString());

        JsonNode offered = offeredTo(beto);
        assertThat(offered.get("selectable").asBoolean()).isTrue();
        assertThat(offered.get("suggestedId").isNull()).isTrue();
        assertThat(offered.get("counters").get(0).get("busy").asBoolean()).isTrue();
        send(post("/api/v1/finance/shifts/open"), beto, openBody(null))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.detail").value(containsString("mostrador")));

        id(ok(send(post("/api/v1/inventory/warehouses?branchId=" + branchId), admin,
            "{\"name\":\"Mostrador 2\",\"type\":\"COUNTER\"}")));
        assertThat(open(beto, null).get("counterId").isNull()).isFalse();
    }

    @Test
    @DisplayName("Un negocio que no cuadra mostrador abre sus turnos propios sin puesto")
    void withoutLinkedProductsShiftsNeedNoCounter() throws Exception {
        assertThat(offeredTo(ana).get("selectable").asBoolean()).isFalse();
        assertThat(open(ana, null).get("counterId").isNull()).isTrue();
        assertThat(open(beto, null).get("counterId").isNull()).isTrue();
    }

    private JsonNode offeredTo(String token) throws Exception {
        return ok(send(get("/api/v1/finance/shifts/counters?branchId=" + branchId), token, null));
    }

    private void closeCountingAsIs(UUID shiftId) throws Exception {
        send(post("/api/v1/finance/shifts/" + shiftId + "/closing"), ana, null).andExpect(status().isOk());
        JsonNode count = ok(send(get("/api/v1/inventory/counter-counts/" + shiftId), ana, null));
        StringBuilder lines = new StringBuilder();
        for (JsonNode line : count.get("lines")) {
            lines.append(lines.length() == 0 ? "" : ",")
                .append("{\"itemId\":\"").append(line.get("itemId").asText()).append("\",\"quantity\":2}");
        }
        ok(send(put("/api/v1/inventory/counter-counts/" + shiftId + "/count"), ana, "{\"lines\":[" + lines + "]}"));
        ok(send(post("/api/v1/finance/shifts/" + shiftId + "/close"), ana,
            "{\"actualCash\":100,\"counterNotes\":\"prueba\"}"));
    }

    private String openBody(UUID counter) {
        String chosen = counter == null ? "" : ",\"counterId\":\"" + counter + "\"";
        return "{\"branchId\":\"" + branchId + "\",\"initialCash\":100" + chosen + "}";
    }

    private JsonNode open(String token, UUID counter) throws Exception {
        return ok(send(post("/api/v1/finance/shifts/open"), token, openBody(counter)));
    }

    private void sell(UUID shiftId, UUID dish, int quantity) {
        sell(UUID.randomUUID(), shiftId, dish, quantity);
    }

    private void cancel(UUID orderId, UUID shiftId, UUID dish, int quantity) {
        BigDecimal price = new BigDecimal("5");
        BigDecimal total = price.multiply(BigDecimal.valueOf(quantity));
        kardexService.processOrderCancellation(new OrderCancelledEvent(
            UUID.randomUUID(), tenantId, branchId, orderId, shiftId, "T-1", total, "CASH", false, null,
            List.of(new OrderItemSummary(dish, "Soda", quantity, price, total)),
            Instant.now(), anaId, anaId, null, null, null));
    }

    private void sell(UUID orderId, UUID shiftId, UUID dish, int quantity) {
        BigDecimal price = new BigDecimal("5");
        BigDecimal total = price.multiply(BigDecimal.valueOf(quantity));
        kardexService.processOrderDeduction(new OrderPaidEvent(
            UUID.randomUUID(), tenantId, branchId, orderId, UUID.randomUUID(), "T-1",
            List.of(new OrderItemSummary(dish, "Soda", quantity, price, total)),
            total, "CASH", Instant.now(), shiftId, null, List.of()));
    }

    private boolean available(UUID seller, UUID dish, int quantity) {
        TenantContextHolder.set(new TenantContext(tenantId, branchId, seller, "cajera", "CASHIER"));
        try {
            return availability.checkSellableAvailability(tenantId, branchId, List.of(
                new StockAvailabilityPort.SellableStockDemand(dish, "Soda", quantity, List.of(), List.of()))).available();
        } finally {
            TenantContextHolder.clear();
        }
    }

    private UUID counterId() throws Exception {
        return place(ok(send(get("/api/v1/inventory/warehouses?branchId=" + branchId), admin, null)), "COUNTER");
    }

    private UUID secondCounterWith(UUID item, int quantity) throws Exception {
        UUID main = counterId();
        UUID second = id(ok(send(post("/api/v1/inventory/warehouses?branchId=" + branchId), admin,
            "{\"name\":\"Mostrador 2\",\"type\":\"COUNTER\"}")));
        send(post("/api/v1/inventory/warehouses/transfers"), admin, String.format("""
            {"sourceWarehouseId":"%s","destinationWarehouseId":"%s","lines":[{"inventoryItemId":"%s","quantity":%d}]}
            """, main, second, item, quantity)).andExpect(status().isOk());
        return second;
    }

    private BigDecimal stockAt(UUID place, UUID item) throws Exception {
        JsonNode products = ok(send(get("/api/v1/inventory/warehouses/" + place + "/stock"), admin, null));
        for (JsonNode product : products) {
            if (item.toString().equals(product.get("inventoryItemId").asText())) {
                return product.get("quantity").decimalValue();
            }
        }
        return BigDecimal.ZERO;
    }

    private static UUID place(JsonNode places, String type) {
        for (JsonNode place : places) {
            if (type.equals(place.get("type").asText())) {
                return id(place);
            }
        }
        throw new AssertionError("Falta el lugar " + type);
    }

    private UUID createItem(String code, int stock) throws Exception {
        return id(ok(send(post("/api/v1/inventory/items"), admin, String.format("""
            {"branchId":"%s","code":"%s","name":"%s","unit":"UND","itemNature":"MERCHANDISE",
             "currentStock":%d,"baseUnitCost":2}
            """, branchId, code, code, stock))));
    }

    private UUID createDish(String name, UUID itemId) throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 6);
        UUID category = id(ok(send(post("/api/v1/catalog/categories"), admin,
            "{\"name\":\"Bebidas " + suffix + "\",\"icon\":\"tag\",\"sortOrder\":1,\"codePrefix\":\"BEB\"}")));
        return id(ok(send(post("/api/v1/catalog/dishes"), admin, String.format("""
            {"categoryId":"%s","branchId":"%s","code":"%s","name":"%s","salePrice":5,"isActive":true,
             "recipeItems":[],"inventoryStrategy":"DISH_AS_INVENTORY_UNIT","inventoryItemId":"%s",
             "inventoryQtyPerSale":1}
            """, category, branchId, "D-" + suffix, name, itemId))));
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String token, String body) throws Exception {
        request.header("Authorization", token);
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mockMvc.perform(request);
    }

    private JsonNode ok(ResultActions result) throws Exception {
        result.andExpect(r -> assertThat(r.getResponse().getStatus())
            .as(r.getResponse().getContentAsString()).isBetween(200, 299));
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString());
    }

    private static UUID id(JsonNode node) {
        return UUID.fromString(node.get("id").asText());
    }

    private String tokenFor(String role, List<String> permissions) {
        AppUser user = appUserRepository.save(new AppUser(
            tenantId, branchId, "u" + UUID.randomUUID().toString().substring(0, 8),
            UUID.randomUUID() + "@test.com", "hash", role));
        lastUser = user.getId();
        return "Bearer " + jwtService.generateToken(
            user.getId(), user.getUsername(), role, tenantId, branchId, tenant.getSlug(), permissions);
    }
}
