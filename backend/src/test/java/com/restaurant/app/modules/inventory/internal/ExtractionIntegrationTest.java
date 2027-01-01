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

/** Extracción de almacén al mostrador, con autorización (ADR-0045 §5). */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ExtractionIntegrationTest {

    @Autowired private WebApplicationContext context;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TenantRepository tenantRepository;
    @Autowired private BranchRepository branchRepository;
    @Autowired private AppUserRepository appUserRepository;
    @Autowired private JwtService jwtService;
    @Autowired private JdbcClient jdbc;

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
        tenant = tenantRepository.save(new Tenant("Extracción " + suffix, "ex-" + suffix));
        tenantId = tenant.getId();
        branchId = branchRepository.save(new Branch(tenantId, "Sucursal Central", "America/La_Paz")).getId();
        admin = tokenFor("ADMIN_TENANT", List.copyOf(SystemPermissions.ALL_PERMISSIONS));
        cashier = tokenFor("CASHIER", List.copyOf(SystemPermissions.getDefaultPermissionsForRole("CASHIER")));
    }

    @Test
    @DisplayName("Al aprobarla, el stock pasa al mostrador y queda ligada al turno")
    void approvedExtractionMovesStockToTheCounter() throws Exception {
        UUID soda = createItem("SODA", 10);
        createDish("Soda", soda);
        UUID storage = storageHolding(soda, 6);
        UUID shiftId = id(openShift());

        JsonNode request = ok(requestExtraction(cashier, shiftId, storage, soda, "5"));
        assertThat(request.get("status").asText()).isEqualTo("PENDING");
        assertThat(request.get("payload").get("lines").get(0).get("name").asText()).isEqualTo("SODA");
        assertThat(onCounter(soda)).isEqualByComparingTo("4");

        ok(send(post("/api/v1/finance/authorizations/" + id(request) + "/approve"), admin, "{}"));

        assertThat(onCounter(soda)).isEqualByComparingTo("9");
        assertThat(stockIn("STORAGE", soda)).isEqualByComparingTo("1");
        assertThat(movementsLinkedTo(shiftId, id(request))).isEqualTo(2);
        JsonNode listed = counter(cashier, shiftId).get("extractions").get(0);
        assertThat(listed.get("status").asText()).isEqualTo("APPROVED");
        assertThat(listed.get("lines").get(0).get("quantity").decimalValue()).isEqualByComparingTo("5");

        closeCounting(shiftId, soda, "9");
        assertThat(line(counter(admin, shiftId), soda).get("difference").decimalValue()).isEqualByComparingTo("0");
    }

    @Test
    @DisplayName("No se pide ni se aprueba más de lo que tiene el almacén")
    void neverTakesMoreThanStored() throws Exception {
        UUID soda = createItem("SODA", 10);
        createDish("Soda", soda);
        UUID storage = storageHolding(soda, 6);
        UUID shiftId = id(openShift());

        requestExtraction(cashier, shiftId, storage, soda, "7").andExpect(status().is4xxClientError());
        UUID first = id(ok(requestExtraction(cashier, shiftId, storage, soda, "4")));
        UUID second = id(ok(requestExtraction(cashier, shiftId, storage, soda, "4")));
        ok(send(post("/api/v1/finance/authorizations/" + first + "/approve"), admin, "{}"));

        send(post("/api/v1/finance/authorizations/" + second + "/approve"), admin, "{}")
            .andExpect(status().is4xxClientError());
    }

    @Test
    @DisplayName("Rechazada no mueve nada y sigue visible en el cuadre")
    void rejectedExtractionMovesNothing() throws Exception {
        UUID soda = createItem("SODA", 10);
        createDish("Soda", soda);
        UUID storage = storageHolding(soda, 6);
        UUID shiftId = id(openShift());
        UUID request = id(ok(requestExtraction(cashier, shiftId, storage, soda, "2")));

        ok(send(post("/api/v1/finance/authorizations/" + request + "/reject"), admin, "{}"));

        assertThat(onCounter(soda)).isEqualByComparingTo("4");
        assertThat(counter(cashier, shiftId).get("extractions").get(0).get("status").asText()).isEqualTo("REJECTED");
    }

    @Test
    @DisplayName("Pedir una extracción exige su permiso y el cajero no recibe costos")
    void requestingNeedsPermission() throws Exception {
        UUID soda = createItem("SODA", 10);
        createDish("Soda", soda);
        UUID storage = storageHolding(soda, 6);
        UUID shiftId = id(openShift());

        JsonNode options = ok(send(get("/api/v1/inventory/extractions/options?branchId=" + branchId), cashier, null));
        JsonNode product = options.get(0).get("products").get(0);
        assertThat(product.get("available").decimalValue()).isEqualByComparingTo("6");
        assertThat(options.toString()).doesNotContain("Cost", "cost");

        String withoutPermission = tokenFor("CASHIER", List.of("finance:shifts", "pos:access"));
        requestExtraction(withoutPermission, shiftId, storage, soda, "1").andExpect(status().isForbidden());
    }

    private ResultActions requestExtraction(String token, UUID shiftId, UUID storage, UUID item, String quantity)
        throws Exception {
        return send(post("/api/v1/finance/authorizations"), token, String.format("""
            {"branchId":"%s","cashShiftId":"%s","requestType":"WAREHOUSE_EXTRACTION","justification":"Falta en mostrador",
             "payload":{"sourceWarehouseId":"%s","lines":[{"itemId":"%s","quantity":%s}]}}
            """, branchId, shiftId, storage, item, quantity));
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

    private long movementsLinkedTo(UUID shiftId, UUID authorizationId) {
        return jdbc.sql("SELECT COUNT(*) FROM kardex_movements WHERE cash_shift_id = ? AND authorization_id = ?")
            .params(shiftId, authorizationId)
            .query(Long.class)
            .single();
    }

    private void closeCounting(UUID shiftId, UUID item, String counted) throws Exception {
        send(post("/api/v1/finance/shifts/" + shiftId + "/closing"), cashier, null).andExpect(status().isOk());
        count(shiftId, "count", item, counted, null).andExpect(status().isOk());
        ok(close(shiftId, null));
    }

    private JsonNode openShift() throws Exception {
        return ok(send(post("/api/v1/finance/shifts/open"), cashier,
            "{\"branchId\":\"" + branchId + "\",\"initialCash\":100}"));
    }

    private ResultActions close(UUID shiftId, String counterNotes) throws Exception {
        String notes = counterNotes == null ? "" : ",\"counterNotes\":\"" + counterNotes + "\"";
        return send(post("/api/v1/finance/shifts/" + shiftId + "/close"), cashier, "{\"actualCash\":100" + notes + "}");
    }

    private ResultActions count(UUID shiftId, String step, UUID item, String quantity, String reason)
        throws Exception {
        String zeroReason = reason == null ? "" : ",\"zeroReason\":\"" + reason + "\"";
        return send(put("/api/v1/inventory/counter-counts/" + shiftId + "/" + step), cashier,
            "{\"lines\":[{\"itemId\":\"" + item + "\",\"quantity\":" + quantity + zeroReason + "}]}");
    }

    private JsonNode counter(String token, UUID shiftId) throws Exception {
        return ok(send(get("/api/v1/inventory/counter-counts/" + shiftId), token, null));
    }

    private static JsonNode line(JsonNode count, UUID itemId) {
        for (JsonNode line : count.get("lines")) {
            if (itemId.toString().equals(line.get("itemId").asText())) {
                return line;
            }
        }
        throw new AssertionError("El producto no está en el conteo");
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
