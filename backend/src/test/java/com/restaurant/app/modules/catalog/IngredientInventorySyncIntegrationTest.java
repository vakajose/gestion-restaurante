package com.restaurant.app.modules.catalog;

import com.restaurant.app.core.inventory.api.InventoryBridgePort;
import com.restaurant.app.modules.catalog.api.CatalogPublicApi;
import com.restaurant.app.modules.catalog.api.IngredientDto;
import com.restaurant.app.modules.configuration.api.ConfigurationPublicApi;
import com.restaurant.app.modules.configuration.api.ParameterScope;
import com.restaurant.app.modules.configuration.api.SystemParameter;
import com.restaurant.app.modules.inventory.api.InitialStockRequest;
import com.restaurant.app.modules.inventory.api.InventoryPublicApi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class IngredientInventorySyncIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ConfigurationPublicApi configurationPublicApi;

    @Autowired
    private CatalogPublicApi catalogPublicApi;

    @Autowired
    private InventoryPublicApi inventoryPublicApi;

    @Autowired
    private InventoryBridgePort inventoryBridgePort;

    private MockMvc mockMvc;
    private String adminToken;
    private String cashierToken;
    private UUID tenantId;
    private UUID branchId;

    @BeforeEach
    void setUp() throws Exception {
        this.mockMvc = MockMvcBuilders
            .webAppContextSetup(context)
            .apply(springSecurity())
            .build();

        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "login": "admin",
                        "password": "admin123"
                    }
                    """))
            .andExpect(status().isOk())
            .andReturn();

        JsonNode loginJson = objectMapper.readTree(loginResult.getResponse().getContentAsString());
        this.adminToken = "Bearer " + loginJson.get("token").asText();
        this.tenantId = UUID.fromString(loginJson.get("user").get("tenantId").asText());
        this.branchId = UUID.fromString(loginJson.get("user").get("branchId").asText());

        MvcResult cashierLogin = mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "tenantIdentifier": "demo-restaurant",
                        "login": "cajero1",
                        "password": "cajero123"
                    }
                    """))
            .andExpect(status().isOk())
            .andReturn();

        this.cashierToken = "Bearer " + objectMapper.readTree(cashierLogin.getResponse().getContentAsString()).get("token").asText();
    }

    @Test
    @DisplayName("TASK-712: Al crear insumo con auto-sync activo crea ítem de inventario, puebla inventoryItemId y expone costo por bridge")
    void shouldAutoSyncIngredientToInventoryWhenEnabled() throws Exception {
        String uniqueName = "Aceite de Oliva " + UUID.randomUUID().toString().substring(0, 6);
        String customCode = "ACE-" + UUID.randomUUID().toString().substring(0, 5).toUpperCase();

        MvcResult created = mockMvc.perform(post("/api/v1/catalog/ingredients")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "name": "%s",
                        "unitOfMeasure": "LITER",
                        "minStockAlert": 3.5000,
                        "inventoryCode": "%s"
                    }
                    """, uniqueName, customCode)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.linkedToInventory").value(true))
            .andExpect(jsonPath("$.inventoryItemId").isNotEmpty())
            .andReturn();

        JsonNode ingJson = objectMapper.readTree(created.getResponse().getContentAsString());
        UUID inventoryItemId = UUID.fromString(ingJson.get("inventoryItemId").asText());

        // Verificar que el ítem existe en /api/v1/inventory/items
        mockMvc.perform(get("/api/v1/inventory/items")
                .param("search", customCode)
                .header("Authorization", adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].id").value(inventoryItemId.toString()))
            .andExpect(jsonPath("$[0].code").value(customCode))
            .andExpect(jsonPath("$[0].name").value(uniqueName))
            .andExpect(jsonPath("$[0].unit").value("LITER"))
            .andExpect(jsonPath("$[0].itemType").value("RAW"));

        // Verificar consulta de costo por InventoryBridgePort
        Optional<BigDecimal> unitCost = inventoryBridgePort.getBaseUnitCost(tenantId, branchId, inventoryItemId);
        assertThat(unitCost).isPresent();
        assertThat(unitCost.get()).isEqualByComparingTo(BigDecimal.ZERO);

        Map<UUID, BigDecimal> batchCosts = inventoryBridgePort.getBaseUnitCosts(tenantId, branchId, List.of(inventoryItemId));
        assertThat(batchCosts).containsKey(inventoryItemId);
    }

    @Test
    @DisplayName("TASK-712: Crear insumo con syncToInventory=false o parámetro desactivado deja inventoryItemId en null")
    void shouldSkipInventorySyncWhenDisabledByRequestOrParameter() throws Exception {
        String nameExplicitFalse = "Sal Rosada " + UUID.randomUUID().toString().substring(0, 6);

        mockMvc.perform(post("/api/v1/catalog/ingredients")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "name": "%s",
                        "unitOfMeasure": "KG",
                        "minStockAlert": 2.0000,
                        "syncToInventory": false
                    }
                    """, nameExplicitFalse)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.linkedToInventory").value(false))
            .andExpect(jsonPath("$.inventoryItemId").isEmpty());

        // Desactivar parámetro a nivel sucursal
        configurationPublicApi.setOverride(
            SystemParameter.INVENTORY_AUTO_SYNC_FROM_CATALOG,
            ParameterScope.BRANCH,
            tenantId,
            branchId,
            "false",
            UUID.randomUUID(),
            "Test desactivación auto sync"
        );

        try {
            String nameParamOff = "Orégano Seco " + UUID.randomUUID().toString().substring(0, 6);
            MvcResult res = mockMvc.perform(post("/api/v1/catalog/ingredients")
                    .header("Authorization", adminToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(String.format("""
                        {
                            "name": "%s",
                            "unitOfMeasure": "GRAM",
                            "minStockAlert": 100.0000
                        }
                        """, nameParamOff)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.linkedToInventory").value(false))
                .andExpect(jsonPath("$.inventoryItemId").isEmpty())
                .andReturn();

            UUID ingId = UUID.fromString(objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asText());
            IngredientDto persisted = catalogPublicApi.findIngredientById(ingId).orElseThrow();
            assertThat(persisted.inventoryItemId()).isNull();
            assertThat(persisted.linkedToInventory()).isFalse();
        } finally {
            configurationPublicApi.resetOverride(
                SystemParameter.INVENTORY_AUTO_SYNC_FROM_CATALOG,
                ParameterScope.BRANCH,
                tenantId,
                branchId
            );
        }
    }

    @Test
    @DisplayName("TASK-712: POST /api/v1/catalog/ingredients/{id}/link-inventory vincula en 1 clic insumos previos e hidrata stock existente")
    void shouldLinkUnlinkedIngredientInOneClickAndPreserveExistingStock() throws Exception {
        String name = "Mantequilla " + UUID.randomUUID().toString().substring(0, 6);
        MvcResult created = mockMvc.perform(post("/api/v1/catalog/ingredients")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "name": "%s",
                        "unitOfMeasure": "KG",
                        "minStockAlert": 1.0000,
                        "syncToInventory": false
                    }
                    """, name)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.linkedToInventory").value(false))
            .andReturn();

        UUID ingredientId = UUID.fromString(objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asText());

        // Registrar stock previo en BranchStock para verificar hidratación
        inventoryPublicApi.registerInitialStock(
            tenantId,
            branchId,
            new InitialStockRequest(ingredientId, new BigDecimal("8.0000"), new BigDecimal("32.5000"))
        );

        // Cajero sin catalog:write recibe 403
        mockMvc.perform(post("/api/v1/catalog/ingredients/" + ingredientId + "/link-inventory")
                .header("Authorization", cashierToken))
            .andExpect(status().isForbidden());

        // Vinculación en 1 clic sin cuerpo JSON
        MvcResult linkedResult = mockMvc.perform(post("/api/v1/catalog/ingredients/" + ingredientId + "/link-inventory")
                .header("Authorization", adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.linkedToInventory").value(true))
            .andExpect(jsonPath("$.inventoryItemId").isNotEmpty())
            .andReturn();

        UUID inventoryItemId = UUID.fromString(
            objectMapper.readTree(linkedResult.getResponse().getContentAsString()).get("inventoryItemId").asText()
        );

        // Verificar que InventoryItem heredó stock y costo
        mockMvc.perform(get("/api/v1/inventory/items/" + inventoryItemId)
                .header("Authorization", adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value(org.hamcrest.Matchers.startsWith("INV-")))
            .andExpect(jsonPath("$.currentStock").value(8.0))
            .andExpect(jsonPath("$.baseUnitCost").value(32.5));

        // Repetir llamada es idempotente
        mockMvc.perform(post("/api/v1/catalog/ingredients/" + ingredientId + "/link-inventory")
                .header("Authorization", adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.inventoryItemId").value(inventoryItemId.toString()));
    }

    @Test
    @DisplayName("TASK-712: Si el código sugerido está repetido genera SKU único sin fallar")
    void shouldGenerateUniqueSkuWhenSuggestedCodeIsDuplicated() throws Exception {
        String duplicatedCode = "DUP-" + UUID.randomUUID().toString().substring(0, 5).toUpperCase();

        MvcResult first = mockMvc.perform(post("/api/v1/catalog/ingredients")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "name": "Insumo Uno %s",
                        "unitOfMeasure": "UNIT",
                        "minStockAlert": 1,
                        "inventoryCode": "%s"
                    }
                    """, UUID.randomUUID().toString().substring(0, 5), duplicatedCode)))
            .andExpect(status().isCreated())
            .andReturn();

        MvcResult second = mockMvc.perform(post("/api/v1/catalog/ingredients")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "name": "Insumo Dos %s",
                        "unitOfMeasure": "UNIT",
                        "minStockAlert": 1,
                        "inventoryCode": "%s"
                    }
                    """, UUID.randomUUID().toString().substring(0, 5), duplicatedCode)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.linkedToInventory").value(true))
            .andReturn();

        String itemId2 = objectMapper.readTree(second.getResponse().getContentAsString()).get("inventoryItemId").asText();
        String itemId1 = objectMapper.readTree(first.getResponse().getContentAsString()).get("inventoryItemId").asText();
        assertThat(itemId2).isNotEqualTo(itemId1);

        mockMvc.perform(get("/api/v1/inventory/items/" + itemId2)
                .header("Authorization", adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value(org.hamcrest.Matchers.startsWith("INV-")));
    }
}
