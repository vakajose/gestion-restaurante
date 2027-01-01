package com.restaurant.app.modules.inventory;

import com.restaurant.app.core.common.domain.Branch;
import com.restaurant.app.core.common.domain.Tenant;
import com.restaurant.app.core.common.repository.BranchRepository;
import com.restaurant.app.core.common.repository.TenantRepository;
import com.restaurant.app.core.security.AppUser;
import com.restaurant.app.core.security.AppUserRepository;
import com.restaurant.app.core.security.JwtService;
import com.restaurant.app.core.security.SystemPermissions;
import com.restaurant.app.modules.inventory.api.InventoryPublicApi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Almacenes y mostradores por sucursal (ADR-0045, etapa 4). */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class WarehouseIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private BranchRepository branchRepository;

    @Autowired
    private AppUserRepository appUserRepository;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private InventoryPublicApi inventoryPublicApi;

    private MockMvc mockMvc;
    private Tenant tenant;
    private UUID tenantId;
    private UUID branchId;
    private String admin;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        tenant = tenantRepository.save(new Tenant("Warehouse Tenant", "wh-" + UUID.randomUUID()));
        tenantId = tenant.getId();
        branchId = branchRepository.save(new Branch(tenantId, "Sucursal Central", "America/La_Paz")).getId();
        admin = tokenFor("ADMIN_TENANT", List.copyOf(SystemPermissions.ALL_PERMISSIONS));
    }

    @Test
    @DisplayName("Toda sucursal tiene un Mostrador y un Almacén, y el stock existente está en el Mostrador")
    void existingStockLivesInTheCounter() throws Exception {
        UUID soda = createItem("SODA", 10);

        JsonNode warehouses = warehouses();

        assertThat(warehouses).hasSize(2);
        assertThat(warehouses.get(0).get("name").asText()).isEqualTo("Mostrador");
        assertThat(warehouses.get(0).get("type").asText()).isEqualTo("COUNTER");
        assertThat(warehouses.get(0).get("defaultSalesPoint").asBoolean()).isTrue();
        assertThat(warehouses.get(1).get("name").asText()).isEqualTo("Almacén");
        assertThat(warehouses.get(1).get("type").asText()).isEqualTo("STORAGE");
        assertThat(quantityIn(counterId(), soda)).isEqualByComparingTo("10");
        assertThat(quantityIn(storageId(), soda)).isEqualByComparingTo("0");
    }

    @Test
    @DisplayName("Un traslado mueve el stock sin cambiar el total, y solo lo del mostrador se puede vender")
    void transferMovesStockAndOnlyTheCounterIsSellable() throws Exception {
        UUID soda = createItem("SODA", 10);

        transfer(counterId(), storageId(), soda, "6", UUID.randomUUID()).andExpect(status().isOk());

        assertThat(quantityIn(counterId(), soda)).isEqualByComparingTo("4");
        assertThat(quantityIn(storageId(), soda)).isEqualByComparingTo("6");
        assertThat(inventoryPublicApi.getAvailableStock(tenantId, branchId, soda).orElseThrow())
            .isEqualByComparingTo("4");
        assertThat(branchStockOf(soda)).isEqualByComparingTo("10");
        assertThat(inventoryPublicApi.getKardexMovements(tenantId, branchId, soda))
            .extracting(m -> m.movementType())
            .contains("TRANSFER_OUT", "TRANSFER_IN");
    }

    @Test
    @DisplayName("No se traslada más de lo que hay y nada cambia")
    void cannotTransferMoreThanTheSourceHolds() throws Exception {
        UUID soda = createItem("SODA", 3);

        transfer(counterId(), storageId(), soda, "4", UUID.randomUUID()).andExpect(status().is4xxClientError());

        assertThat(quantityIn(counterId(), soda)).isEqualByComparingTo("3");
        assertThat(quantityIn(storageId(), soda)).isEqualByComparingTo("0");
    }

    @Test
    @DisplayName("Repetir la misma solicitud de traslado no mueve el stock dos veces")
    void repeatedTransferRequestIsAppliedOnce() throws Exception {
        UUID soda = createItem("SODA", 10);
        UUID requestId = UUID.randomUUID();

        transfer(counterId(), storageId(), soda, "2", requestId).andExpect(status().isOk());
        transfer(counterId(), storageId(), soda, "2", requestId).andExpect(status().isOk());

        assertThat(quantityIn(storageId(), soda)).isEqualByComparingTo("2");
    }

    @Test
    @DisplayName("El lote viaja con su código y vencimiento")
    void lotsKeepCodeAndExpirationWhenTransferred() throws Exception {
        UUID milk = createLotItem("LECHE");
        receive(milk, "5", "L-01", "2099-03-01", null);

        transfer(counterId(), storageId(), milk, "3", UUID.randomUUID()).andExpect(status().isOk());

        JsonNode stored = stockRow(storageId(), milk).get("lots").get(0);
        assertThat(stored.get("lotCode").asText()).isEqualTo("L-01");
        assertThat(stored.get("expirationDate").asText()).isEqualTo("2099-03-01");
        assertThat(new BigDecimal(stored.get("quantity").asText())).isEqualByComparingTo("3");
        assertThat(quantityIn(counterId(), milk)).isEqualByComparingTo("2");
    }

    @Test
    @DisplayName("Una compra puede recibirse directamente en un almacén")
    void purchaseCanBeReceivedIntoStorage() throws Exception {
        UUID soda = createItem("SODA", 0);

        receive(soda, "12", null, null, storageId());

        assertThat(quantityIn(storageId(), soda)).isEqualByComparingTo("12");
        assertThat(quantityIn(counterId(), soda)).isEqualByComparingTo("0");
    }

    @Test
    @DisplayName("Se crean más mostradores y almacenes, sin repetir nombres, y solo se desactivan vacíos")
    void warehousesAreCreatedRenamedAndOnlyDeactivatedWhenEmpty() throws Exception {
        UUID soda = createItem("SODA", 5);
        UUID second = createWarehouse("Mostrador 2", "COUNTER");

        mockMvc.perform(post("/api/v1/inventory/warehouses?branchId=" + branchId)
                .header("Authorization", admin)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"mostrador 2\",\"type\":\"COUNTER\"}"))
            .andExpect(status().is4xxClientError());

        transfer(counterId(), second, soda, "1", UUID.randomUUID()).andExpect(status().isOk());
        update(second, "Barra", false).andExpect(status().is4xxClientError());
        update(counterId(), "Mostrador", false).andExpect(status().is4xxClientError());

        transfer(second, counterId(), soda, "1", UUID.randomUUID()).andExpect(status().isOk());
        update(second, "Barra", false).andExpect(status().isOk());

        assertThat(warehouses()).anySatisfy(w -> {
            assertThat(w.get("name").asText()).isEqualTo("Barra");
            assertThat(w.get("active").asBoolean()).isFalse();
        });
        transfer(counterId(), second, soda, "1", UUID.randomUUID()).andExpect(status().is4xxClientError());
    }

    @Test
    @DisplayName("Trasladar y administrar almacenes exigen sus permisos")
    void transfersAndAdministrationNeedTheirPermissions() throws Exception {
        UUID soda = createItem("SODA", 5);
        UUID counter = counterId();
        UUID storage = storageId();
        String cashier = tokenFor("CASHIER", List.of("inventory:read"));

        mockMvc.perform(post("/api/v1/inventory/warehouses/transfers")
                .header("Authorization", cashier)
                .contentType(MediaType.APPLICATION_JSON)
                .content(transferBody(counter, storage, soda, "1", UUID.randomUUID())))
            .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/inventory/warehouses?branchId=" + branchId)
                .header("Authorization", tokenFor("BRANCH_MANAGER_LIKE", List.of("inventory:read", "inventory:transfer")))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Bodega\",\"type\":\"STORAGE\"}"))
            .andExpect(status().isForbidden());
    }

    private String tokenFor(String role, List<String> permissions) {
        AppUser user = appUserRepository.save(new AppUser(
            tenantId, branchId, "u" + UUID.randomUUID().toString().substring(0, 8),
            UUID.randomUUID() + "@test.com", "hash", role));
        return "Bearer " + jwtService.generateToken(
            user.getId(), user.getUsername(), role, tenantId, branchId, tenant.getSlug(), permissions);
    }

    private UUID createItem(String code, int stock) throws Exception {
        return createItem(String.format("""
            {"branchId":"%s","code":"%s","name":"%s","unit":"UND","itemNature":"MERCHANDISE",
             "currentStock":%d,"baseUnitCost":2}
            """, branchId, code, code, stock));
    }

    private UUID createLotItem(String code) throws Exception {
        return createItem(String.format("""
            {"branchId":"%s","code":"%s","name":"%s","unit":"UND","itemNature":"MERCHANDISE",
             "trackLots":true,"trackExpiration":true,"rotationPolicy":"FEFO","currentStock":0}
            """, branchId, code, code));
    }

    private UUID createItem(String body) throws Exception {
        JsonNode created = json(mockMvc.perform(post("/api/v1/inventory/items")
                .header("Authorization", admin)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isCreated()));
        return UUID.fromString(created.get("id").asText());
    }

    private void receive(UUID itemId, String quantity, String lotCode, String expiration, UUID warehouseId)
        throws Exception {
        String lot = lotCode == null ? "" : ",\"lotCode\":\"" + lotCode + "\",\"expirationDate\":\"" + expiration + "\"";
        String target = warehouseId == null ? "" : ",\"warehouseId\":\"" + warehouseId + "\"";
        mockMvc.perform(post("/api/v1/inventory/batch-loads")
                .header("Authorization", admin)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {"branchId":"%s","documentType":"INVOICE","documentNumber":"F-1"%s,
                     "items":[{"inventoryItemId":"%s","quantity":%s,"totalCost":10%s}]}
                    """, branchId, target, itemId, quantity, lot)))
            .andExpect(status().isCreated());
    }

    private JsonNode warehouses() throws Exception {
        return json(mockMvc.perform(get("/api/v1/inventory/warehouses?branchId=" + branchId)
                .header("Authorization", admin))
            .andExpect(status().isOk()));
    }

    private UUID counterId() throws Exception {
        return UUID.fromString(warehouses().get(0).get("id").asText());
    }

    private UUID storageId() throws Exception {
        for (JsonNode warehouse : warehouses()) {
            if ("Almacén".equals(warehouse.get("name").asText())) {
                return UUID.fromString(warehouse.get("id").asText());
            }
        }
        throw new AssertionError("Sin almacén");
    }

    private UUID createWarehouse(String name, String type) throws Exception {
        JsonNode created = json(mockMvc.perform(post("/api/v1/inventory/warehouses?branchId=" + branchId)
                .header("Authorization", admin)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"" + name + "\",\"type\":\"" + type + "\"}"))
            .andExpect(status().isCreated()));
        return UUID.fromString(created.get("id").asText());
    }

    private ResultActions update(UUID warehouseId, String name, boolean active) throws Exception {
        return mockMvc.perform(put("/api/v1/inventory/warehouses/" + warehouseId)
            .header("Authorization", admin)
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"name\":\"" + name + "\",\"active\":" + active + "}"));
    }

    private ResultActions transfer(UUID from, UUID to, UUID itemId, String quantity, UUID requestId)
        throws Exception {
        return mockMvc.perform(post("/api/v1/inventory/warehouses/transfers")
            .header("Authorization", admin)
            .contentType(MediaType.APPLICATION_JSON)
            .content(transferBody(from, to, itemId, quantity, requestId)));
    }

    private String transferBody(UUID from, UUID to, UUID itemId, String quantity, UUID requestId) {
        return String.format("""
            {"clientTransferId":"%s","sourceWarehouseId":"%s","destinationWarehouseId":"%s",
             "lines":[{"inventoryItemId":"%s","quantity":%s}]}
            """, requestId, from, to, itemId, quantity);
    }

    private JsonNode stockRow(UUID warehouseId, UUID itemId) throws Exception {
        JsonNode rows = json(mockMvc.perform(get("/api/v1/inventory/warehouses/" + warehouseId + "/stock")
                .header("Authorization", admin))
            .andExpect(status().isOk()));
        for (JsonNode row : rows) {
            if (row.get("inventoryItemId").asText().equals(itemId.toString())) {
                return row;
            }
        }
        return null;
    }

    private BigDecimal quantityIn(UUID warehouseId, UUID itemId) throws Exception {
        JsonNode row = stockRow(warehouseId, itemId);
        return row == null ? BigDecimal.ZERO : new BigDecimal(row.get("quantity").asText());
    }

    private BigDecimal branchStockOf(UUID itemId) throws Exception {
        JsonNode rows = json(mockMvc.perform(get("/api/v1/inventory/stock?branchId=" + branchId)
                .header("Authorization", admin))
            .andExpect(status().isOk()));
        for (JsonNode row : rows) {
            if (row.get("inventoryItemId").asText().equals(itemId.toString())) {
                return new BigDecimal(row.get("currentQuantity").asText());
            }
        }
        throw new AssertionError("Sin fila de stock");
    }

    private JsonNode json(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString());
    }
}
