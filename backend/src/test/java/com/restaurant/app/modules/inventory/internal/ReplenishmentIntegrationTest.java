package com.restaurant.app.modules.inventory.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
import java.math.BigDecimal;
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

/** Reposición del mostrador al abrir la jornada (ADR-0045 §4.4 y §4.5). */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ReplenishmentIntegrationTest {

    @Autowired private WebApplicationContext context;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TenantRepository tenantRepository;
    @Autowired private BranchRepository branchRepository;
    @Autowired private AppUserRepository appUserRepository;
    @Autowired private JwtService jwtService;
    @Autowired private JdbcClient jdbc;
    @Autowired private ConfigurationPublicApi configuration;

    private MockMvc mockMvc;
    private Tenant tenant;
    private UUID tenantId;
    private UUID branchId;
    private String admin;
    private String cashier;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        tenant = tenantRepository.save(new Tenant("Reposición " + suffix, "rp-" + suffix));
        tenantId = tenant.getId();
        branchId = branchRepository.save(new Branch(tenantId, "Sucursal Central", "America/La_Paz")).getId();
        admin = tokenFor("ADMIN_TENANT", List.copyOf(SystemPermissions.ALL_PERMISSIONS));
        cashier = tokenFor("CASHIER", List.copyOf(SystemPermissions.getDefaultPermissionsForRole("CASHIER")));
    }

    @Test
    @DisplayName("La primera configuración se propone y no vale hasta guardarla")
    void firstConfigurationIsProposed() throws Exception {
        UUID soda = createItem("SODA", 20);
        storageHolding(soda, 12);

        JsonNode proposed = config();
        assertThat(proposed.get("saved").asBoolean()).isFalse();
        assertThat(line(proposed, soda).get("target").decimalValue()).isEqualByComparingTo("5");
        startWith("REPLENISH");
        assertThat(preview().get("counters")).isEmpty();

        saveTarget(soda, "10");

        JsonNode saved = config();
        assertThat(saved.get("saved").asBoolean()).isTrue();
        assertThat(line(saved, soda).get("target").decimalValue()).isEqualByComparingTo("10");
        JsonNode planned = line(preview().get("counters").get(0), soda);
        assertThat(planned.get("onCounter").decimalValue()).isEqualByComparingTo("8");
        assertThat(planned.get("toMove").decimalValue()).isEqualByComparingTo("2");
    }

    @Test
    @DisplayName("Confirmar traslada una sola vez, marca el movimiento como automático y la jornada lo guarda")
    void confirmingMovesOnceAndRecordsWho() throws Exception {
        UUID soda = createItem("SODA", 20);
        storageHolding(soda, 12);
        saveTarget(soda, "10");
        startWith("REPLENISH");
        UUID session = openSession();
        assertThat(run(session).get("status").asText()).isEqualTo("PENDING");

        ok(replenish(admin, session, false));
        ok(replenish(admin, session, false));

        assertThat(onCounter(soda)).isEqualByComparingTo("10");
        assertThat(stockIn("STORAGE", soda)).isEqualByComparingTo("10");
        assertThat(automaticMovements()).isEqualTo(2);
        JsonNode done = run(session);
        assertThat(done.get("status").asText()).isEqualTo("DONE");
        assertThat(done.get("decidedByName").asText()).isNotBlank();
        assertThat(done.get("decidedAt").asText()).isNotBlank();
        assertThat(done.get("units").decimalValue()).isEqualByComparingTo("2");
    }

    @Test
    @DisplayName("Continuar sin reponer queda anotado y todavía se puede reponer después")
    void skippingIsRecorded() throws Exception {
        UUID soda = createItem("SODA", 20);
        storageHolding(soda, 12);
        saveTarget(soda, "10");
        startWith("REPLENISH");
        UUID session = openSession();

        ok(replenish(admin, session, true));

        assertThat(onCounter(soda)).isEqualByComparingTo("8");
        assertThat(run(session).get("status").asText()).isEqualTo("SKIPPED");
        ok(replenish(admin, session, false));
        assertThat(onCounter(soda)).isEqualByComparingTo("10");
    }

    @Test
    @DisplayName("Por defecto no se mueve nada; con todo el stock pasa el almacén completo")
    void parameterDecidesWhatMoves() throws Exception {
        UUID soda = createItem("SODA", 20);
        storageHolding(soda, 12);
        saveTarget(soda, "10");

        assertThat(preview().get("counters")).isEmpty();
        assertThat(preview().get("summaryThreshold").asInt()).isEqualTo(20);

        startWith("ALL_STOCK");
        ok(replenish(admin, openSession(), false));

        assertThat(onCounter(soda)).isEqualByComparingTo("20");
        assertThat(stockIn("STORAGE", soda)).isEqualByComparingTo("0");
    }

    @Test
    @DisplayName("Reponer y configurar exigen permiso y una jornada de la sucursal")
    void needsPermissionAndSession() throws Exception {
        UUID soda = createItem("SODA", 20);
        storageHolding(soda, 12);

        replenish(cashier, openSession(), false).andExpect(status().isForbidden());
        send(put("/api/v1/inventory/replenishment/config"), cashier, targetsBody(soda, "3"))
            .andExpect(status().isForbidden());
        replenish(admin, UUID.randomUUID(), false).andExpect(status().isNotFound());
    }

    private void startWith(String mode) {
        configuration.setOverride(SystemParameter.INVENTORY_COUNTER_INITIAL_STOCK, ParameterScope.BRANCH,
            tenantId, branchId, mode, UUID.randomUUID(), "test");
    }

    private JsonNode preview() throws Exception {
        return ok(send(get("/api/v1/inventory/replenishment/preview?branchId=" + branchId), admin, null));
    }

    private JsonNode config() throws Exception {
        return ok(send(get("/api/v1/inventory/replenishment/config?counterId=" + counterId()), admin, null));
    }

    private void saveTarget(UUID item, String target) throws Exception {
        ok(send(put("/api/v1/inventory/replenishment/config"), admin, targetsBody(item, target)));
    }

    private String targetsBody(UUID item, String target) throws Exception {
        return String.format(
            "{\"counterId\":\"%s\",\"lines\":[{\"itemId\":\"%s\",\"target\":%s}]}", counterId(), item, target);
    }

    private UUID counterId() throws Exception {
        return place(ok(send(get("/api/v1/inventory/warehouses?branchId=" + branchId), admin, null)), "COUNTER");
    }

    private UUID openSession() throws Exception {
        return id(ok(send(post("/api/v1/finance/service-sessions/open"), admin,
            "{\"branchId\":\"" + branchId + "\",\"menuMode\":\"FULL_CATALOG\"}")).get("session"));
    }

    private ResultActions replenish(String token, UUID session, boolean skip) throws Exception {
        return send(post("/api/v1/inventory/replenishment/sessions/" + session), token,
            "{\"branchId\":\"" + branchId + "\",\"skip\":" + skip + "}");
    }

    private JsonNode run(UUID session) throws Exception {
        return ok(send(get("/api/v1/inventory/replenishment/sessions/" + session), admin, null));
    }

    private long automaticMovements() {
        return jdbc.sql("SELECT COUNT(*) FROM kardex_movements WHERE tenant_id = ? AND is_automatic")
            .params(tenantId)
            .query(Long.class)
            .single();
    }

    private static JsonNode line(JsonNode holder, UUID itemId) {
        for (JsonNode line : holder.get("lines")) {
            if (itemId.toString().equals(line.get("itemId").asText())) {
                return line;
            }
        }
        throw new AssertionError("Falta el producto en " + holder);
    }

    private UUID storageHolding(UUID item, int quantity) throws Exception {
        JsonNode places = ok(send(get("/api/v1/inventory/warehouses?branchId=" + branchId), admin, null));
        UUID counter = place(places, "COUNTER");
        UUID storage = place(places, "STORAGE");
        send(post("/api/v1/inventory/warehouses/transfers"), admin, String.format("""
            {"sourceWarehouseId":"%s","destinationWarehouseId":"%s","lines":[{"inventoryItemId":"%s","quantity":%d}]}
            """, counter, storage, item, quantity)).andExpect(status().isOk());
        return storage;
    }

    private static UUID place(JsonNode places, String type) {
        for (JsonNode place : places) {
            if (type.equals(place.get("type").asText())) {
                return id(place);
            }
        }
        throw new AssertionError("Falta el lugar " + type);
    }

    private BigDecimal onCounter(UUID item) throws Exception {
        return stockIn("COUNTER", item);
    }

    private BigDecimal stockIn(String type, UUID item) throws Exception {
        JsonNode places = ok(send(get("/api/v1/inventory/warehouses?branchId=" + branchId), admin, null));
        JsonNode products = ok(send(get("/api/v1/inventory/warehouses/" + place(places, type) + "/stock"), admin, null));
        for (JsonNode product : products) {
            if (item.toString().equals(product.get("inventoryItemId").asText())) {
                return product.get("quantity").decimalValue();
            }
        }
        return BigDecimal.ZERO;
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
        return "Bearer " + jwtService.generateToken(
            user.getId(), user.getUsername(), role, tenantId, branchId, tenant.getSlug(), permissions);
    }
}
