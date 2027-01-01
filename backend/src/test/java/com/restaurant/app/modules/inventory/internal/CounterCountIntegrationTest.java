package com.restaurant.app.modules.inventory.internal;

import java.sql.Timestamp;
import org.springframework.jdbc.core.JdbcTemplate;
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
import com.restaurant.app.modules.inventory.api.InventoryPublicApi;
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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Cuadre de mostrador del turno (ADR-0045, etapa 5). */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CounterCountIntegrationTest {

    @Autowired private WebApplicationContext context;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TenantRepository tenantRepository;
    @Autowired private BranchRepository branchRepository;
    @Autowired private AppUserRepository appUserRepository;
    @Autowired private JwtService jwtService;
    @Autowired private InventoryPublicApi inventory;
    @Autowired private KardexService kardex;
    @Autowired private JdbcTemplate jdbc;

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
        tenant = tenantRepository.save(new Tenant("Mostrador " + suffix, "mo-" + suffix));
        tenantId = tenant.getId();
        branchId = branchRepository.save(new Branch(tenantId, "Sucursal Central", "America/La_Paz")).getId();
        admin = tokenFor("ADMIN_TENANT", List.copyOf(SystemPermissions.ALL_PERMISSIONS));
        cashier = tokenFor("CASHIER", List.copyOf(SystemPermissions.getDefaultPermissionsForRole("CASHIER")));
    }

    @Test
    @DisplayName("La revisión del turno muestra las ventas que no descontaron stock")
    void reviewShowsSalesThatDidNotDeductStock() throws Exception {
        UUID dish = createDish("Soda", createItem("SODA", 10));
        UUID shiftId = id(openShift());
        JsonNode order = ok(send(post("/api/v1/pos/orders"), admin, String.format("""
            {"branchId":"%s","cashShiftId":"%s","paymentMethod":"CASH","items":[{"dishId":"%s","dishName":"Soda","quantity":1,"unitPrice":5}]}
            """, branchId, shiftId, dish)));
        failedDeduction(id(order), "NEEDS_ATTENTION");
        failedDeduction(UUID.randomUUID(), "NEEDS_ATTENTION");

        JsonNode incidents = ok(send(get("/api/v1/finance/shifts/" + shiftId + "/audit-detail"), admin, null))
            .get("stockIncidents");

        assertThat(incidents).hasSize(1);
        assertThat(incidents.get(0).get("ticketNumber").asText()).isEqualTo("T-FALLA");
        assertThat(incidents.get(0).get("products").asText()).isEqualTo("1 × Soda");
        assertThat(incidents.get(0).get("status").asText()).isEqualTo("NEEDS_ATTENTION");
    }

    private void failedDeduction(UUID orderId, String status) {
        Timestamp now = Timestamp.from(Instant.now());
        jdbc.update("""
            INSERT INTO failed_processes (id, tenant_id, branch_id, process, reference_id, label, detail, occurred_at,
                status, retries, failed_at, last_error)
            VALUES (?, ?, ?, ?, ?, 'T-FALLA', '1 × Soda', ?, ?, 0, ?, 'detalle interno')
            """, UUID.randomUUID(), tenantId, branchId, InventoryRecovery.SALE_DEDUCTION, orderId, now, status, now);
    }

    @Test
    @DisplayName("Del conteo ciego a la consolidación: solo se ajusta la diferencia")
    void blindCountReturnAndConsolidation() throws Exception {
        UUID soda = createItem("SODA", 10);
        UUID dish = createDish("Soda", soda);
        JsonNode shift = openShift();
        UUID shiftId = id(shift);
        assertThat(shift.get("counter").get("status").asText()).isEqualTo("PENDING");

        JsonNode toVerify = line(counter(cashier, shiftId), soda);
        assertThat(toVerify.get("openingQuantity").decimalValue()).isEqualByComparingTo("10");
        assertThat(toVerify.get("expectedQuantity").isNull()).isTrue();

        JsonNode verified = line(ok(count(shiftId, "verification", soda, "9", null)), soda);
        assertThat(verified.get("openingDifference").decimalValue()).isEqualByComparingTo("-1");
        sell(shiftId, dish, 3);

        send(post("/api/v1/finance/shifts/" + shiftId + "/closing"), cashier, null).andExpect(status().isOk());
        JsonNode blind = line(counter(cashier, shiftId), soda);
        assertThat(blind.get("openingQuantity").isNull()).isTrue();
        assertThat(blind.get("expectedQuantity").isNull()).isTrue();

        close(shiftId, null).andExpect(status().is4xxClientError()); // falta contar el mostrador
        count(shiftId, "count", soda, "0", null).andExpect(status().isOk());
        close(shiftId, null).andExpect(status().is4xxClientError()); // falta explicar el cero

        count(shiftId, "count", soda, "5", null).andExpect(status().isOk());
        JsonNode closed = ok(close(shiftId, null));
        assertThat(closed.get("status").asText()).isEqualTo("IN_REVIEW");
        assertThat(closed.get("counter").get("productsWithDifference").asInt()).isEqualTo(1);
        JsonNode reviewed = line(counter(admin, shiftId), soda);
        assertThat(reviewed.get("expectedQuantity").decimalValue()).isEqualByComparingTo("6");
        assertThat(reviewed.get("difference").decimalValue()).isEqualByComparingTo("-1");

        consolidate(shiftId, null).andExpect(status().is4xxClientError()); // con diferencia exige nota
        send(post("/api/v1/finance/shifts/" + shiftId + "/return"), admin,
            "{\"reason\":\"Revisa las sodas\",\"kind\":\"COUNTER\"}").andExpect(status().isOk());
        count(shiftId, "count", soda, "6", null).andExpect(status().isOk());
        ok(close(shiftId, "Había una en la heladera"));
        assertThat(line(counter(admin, shiftId), soda).get("difference").decimalValue()).isEqualByComparingTo("0");
        assertThat(onHand(soda)).isEqualByComparingTo("7"); // todavía sin ajustar

        consolidate(shiftId, null).andExpect(status().isOk());
        assertThat(onHand(soda)).isEqualByComparingTo("6");
    }

    @Test
    @DisplayName("Una venta del turno que se descuenta después del conteo baja lo esperado")
    void lateSaleLowersWhatWasExpected() throws Exception {
        UUID soda = createItem("SODA", 10);
        UUID dish = createDish("Soda", soda);
        UUID shiftId = id(openShift());
        closeCounting(shiftId, soda, "8");

        sell(shiftId, dish, 2);

        JsonNode line = line(counter(admin, shiftId), soda);
        assertThat(line.get("expectedQuantity").decimalValue()).isEqualByComparingTo("8");
        assertThat(line.get("difference").decimalValue()).isEqualByComparingTo("0");
        consolidate(shiftId, null).andExpect(status().isOk());
        assertThat(onHand(soda)).isEqualByComparingTo("8");
    }

    @Test
    @DisplayName("El turno siguiente no vuelve a cargar una diferencia pendiente de consolidar")
    void pendingDifferenceIsAppliedOnce() throws Exception {
        UUID soda = createItem("SODA", 10);
        createDish("Soda", soda);
        UUID first = id(openShift());
        closeCounting(first, soda, "8");

        UUID second = id(openShift());
        assertThat(line(counter(cashier, second), soda).get("openingQuantity").decimalValue())
            .isEqualByComparingTo("8");
        consolidate(first, "Faltan dos").andExpect(status().isOk());
        assertThat(onHand(soda)).isEqualByComparingTo("8");

        closeCounting(second, soda, "7");
        assertThat(line(counter(admin, second), soda).get("difference").decimalValue()).isEqualByComparingTo("-1");
        consolidate(second, "Falta una").andExpect(status().isOk());
        assertThat(onHand(soda)).isEqualByComparingTo("7");
    }

    @Test
    @DisplayName("Cancelar el cierre descarta lo contado")
    void cancellingTheClosingDiscardsTheCount() throws Exception {
        UUID soda = createItem("SODA", 4);
        createDish("Soda", soda);
        UUID shiftId = id(openShift());
        send(post("/api/v1/finance/shifts/" + shiftId + "/closing"), cashier, null).andExpect(status().isOk());
        count(shiftId, "count", soda, "3", null).andExpect(status().isOk());

        send(post("/api/v1/finance/shifts/" + shiftId + "/closing/cancel"), cashier, null).andExpect(status().isOk());
        send(post("/api/v1/finance/shifts/" + shiftId + "/closing"), cashier, null).andExpect(status().isOk());

        assertThat(line(counter(cashier, shiftId), soda).get("countedQuantity").isNull()).isTrue();
    }

    @Test
    @DisplayName("Sin productos del catálogo vinculados, el turno solo cuadra la caja")
    void withoutLinkedProductsThereIsNoCounter() throws Exception {
        createItem("SODA", 10);

        JsonNode shift = openShift();

        assertThat(shift.get("counter").isNull()).isTrue();
        send(get("/api/v1/inventory/counter-counts/" + id(shift)), cashier, null).andExpect(status().isNotFound());
        send(post("/api/v1/finance/shifts/" + id(shift) + "/closing"), cashier, null).andExpect(status().isOk());
        ok(close(id(shift), null));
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

    private ResultActions consolidate(UUID shiftId, String notes) throws Exception {
        return send(post("/api/v1/finance/shifts/" + shiftId + "/consolidate"), admin,
            notes == null ? "{}" : "{\"notes\":\"" + notes + "\"}");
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

    private void sell(UUID shiftId, UUID dishId, int quantity) {
        BigDecimal total = BigDecimal.valueOf(quantity * 5L);
        kardex.processOrderDeduction(new OrderPaidEvent(
            UUID.randomUUID(), tenantId, branchId, UUID.randomUUID(), UUID.randomUUID(), "T-1",
            List.of(new OrderItemSummary(dishId, "Soda", quantity, BigDecimal.valueOf(5), total)),
            total, "CASH", Instant.now(), shiftId, null, List.of()));
    }

    private BigDecimal onHand(UUID itemId) {
        return inventory.getAvailableStock(tenantId, branchId, itemId).orElseThrow();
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
