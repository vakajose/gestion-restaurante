package com.restaurant.app.modules.inventory;

import com.restaurant.app.modules.inventory.api.KardexMovementDto;
import com.restaurant.app.modules.inventory.api.InventoryPublicApi;
import com.restaurant.app.modules.inventory.api.StockBalanceDto;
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
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class InventoryItemAndBatchLoadIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private InventoryPublicApi inventoryPublicApi;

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
    @DisplayName("TASK-713: CRUD y búsqueda por código/nombre/itemType en /api/v1/inventory/items")
    void shouldCreateUpdateAndSearchInventoryItems() throws Exception {
        String code = "SKU-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();

        MvcResult created = mockMvc.perform(post("/api/v1/inventory/items")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "code": "%s",
                        "name": "Salsa Base Demi-Glace",
                        "unit": "LITER",
                        "itemType": "PRE_ELABORATED",
                        "baseUnitCost": 18.0000,
                        "currentStock": 0,
                        "minStock": 2.0000
                    }
                    """, code)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.code").value(code))
            .andExpect(jsonPath("$.itemType").value("PRE_ELABORATED"))
            .andReturn();

        String itemId = objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asText();

        // Duplicado -> 409 Conflict
        mockMvc.perform(post("/api/v1/inventory/items")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "code": "%s",
                        "name": "Otro Nombre",
                        "unit": "UNIT"
                    }
                    """, code)))
            .andExpect(status().isConflict());

        // Búsqueda por código y filtro por itemType
        mockMvc.perform(get("/api/v1/inventory/items")
                .param("search", code)
                .param("itemType", "PRE_ELABORATED")
                .header("Authorization", adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(1)))
            .andExpect(jsonPath("$[0].name").value("Salsa Base Demi-Glace"));

        // Actualización PUT
        mockMvc.perform(put("/api/v1/inventory/items/" + itemId)
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "code": "%s",
                        "name": "Salsa Demi-Glace Premium",
                        "unit": "LITER",
                        "itemType": "PRE_ELABORATED",
                        "minStock": 4.0000
                    }
                    """, code)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("Salsa Demi-Glace Premium"))
            .andExpect(jsonPath("$.minStock").value(4.0));

        // ADR-0044: PUT no permite sobrescribir currentStock manualmente (400 Bad Request)
        mockMvc.perform(put("/api/v1/inventory/items/" + itemId)
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "code": "%s",
                        "name": "Salsa Demi-Glace Premium",
                        "unit": "LITER",
                        "itemType": "PRE_ELABORATED",
                        "currentStock": 999.0000,
                        "minStock": 4.0000
                    }
                    """, code)))
            .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("TASK-713: Carga masiva en lote calcula promedio ponderado, actualiza BranchStock/Kardex y persiste bitácora")
    void shouldProcessAtomicBatchLoadWithWeightedAverageCostAndHistory() throws Exception {
        // 1. Ítem agnóstico puro (sin ingrediente) con stock inicial = 0
        String rawCode = "HAR-" + UUID.randomUUID().toString().substring(0, 5).toUpperCase();
        MvcResult itemRes = mockMvc.perform(post("/api/v1/inventory/items")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "code": "%s",
                        "name": "Harina 0000",
                        "unit": "KG",
                        "itemType": "RAW",
                        "baseUnitCost": 0,
                        "currentStock": 0,
                        "minStock": 5
                    }
                    """, rawCode)))
            .andExpect(status().isCreated())
            .andReturn();
        UUID rawItemId = UUID.fromString(objectMapper.readTree(itemRes.getResponse().getContentAsString()).get("id").asText());

        // 2. Segundo artículo en Maestro Único para verificar actualización paralela en BranchStock y Kardex
        String linkedCode = "AZU-" + UUID.randomUUID().toString().substring(0, 5).toUpperCase();
        MvcResult linkedRes = mockMvc.perform(post("/api/v1/inventory/items")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "code": "%s",
                        "name": "Azúcar Refinada %s",
                        "unit": "KG",
                        "itemType": "RAW",
                        "itemNature": "RAW_MATERIAL",
                        "baseUnitCost": 0,
                        "currentStock": 0,
                        "minStock": 2.0
                    }
                    """, linkedCode, UUID.randomUUID().toString().substring(0, 4))))
            .andExpect(status().isCreated())
            .andReturn();
        JsonNode linkedJson = objectMapper.readTree(linkedRes.getResponse().getContentAsString());
        UUID linkedItemId = UUID.fromString(linkedJson.get("id").asText());

        // Primera carga: stock previo <= 0 -> usa unitCost directo (10 KG a total 100.00 => unitCost = 10.0000)
        MvcResult batch1 = mockMvc.perform(post("/api/v1/inventory/batch-loads")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "documentType": "INVOICE",
                        "documentNumber": "FAC-001",
                        "supplierName": "Molinos del Sur",
                        "notes": "Primera compra",
                        "items": [
                            { "itemCode": "%s", "quantity": 10.0000, "totalCost": 100.00 },
                            { "itemCode": "%s", "quantity": 5.0000, "unitCost": 8.0000 }
                        ]
                    }
                    """, rawCode, linkedCode)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.documentType").value("INVOICE"))
            .andExpect(jsonPath("$.documentNumber").value("FAC-001"))
            .andExpect(jsonPath("$.totalAmount").value(140.00))
            .andExpect(jsonPath("$.itemCount").value(2))
            .andExpect(jsonPath("$.items", hasSize(2)))
            .andExpect(jsonPath("$.items[0].kardexMovementId").isNotEmpty())
            .andReturn();

        UUID batch1Id = UUID.fromString(objectMapper.readTree(batch1.getResponse().getContentAsString()).get("id").asText());

        // Verificar item 1 después de primera carga: stock=10, cost=10.0000
        mockMvc.perform(get("/api/v1/inventory/items/" + rawItemId)
                .header("Authorization", adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.currentStock").value(10.0))
            .andExpect(jsonPath("$.baseUnitCost").value(10.0));

        // Segunda carga sobre el mismo ítem (stock previo = 10 > 0, costo = 10):
        // Ingresa 10 KG por total 200.00 (unitCost 20.00) -> nuevo stock = 20, promedio ponderado = (100 + 200) / 20 = 15.0000
        mockMvc.perform(post("/api/v1/inventory/batch-loads")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "documentType": "RECEIPT",
                        "documentNumber": "REC-002",
                        "supplierName": "Molinos del Sur",
                        "items": [
                            { "inventoryItemId": "%s", "quantity": 10.0000, "totalCost": 200.00 }
                        ]
                    }
                    """, rawItemId)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.totalAmount").value(200.00));

        mockMvc.perform(get("/api/v1/inventory/items/" + rawItemId)
                .header("Authorization", adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.currentStock").value(20.0))
            .andExpect(jsonPath("$.baseUnitCost").value(15.0));

        // Verificar actualización paralela de BranchStock y KardexMovement para el artículo vinculado
        List<StockBalanceDto> summary = inventoryPublicApi.getBranchStockSummary(tenantId, branchId);
        StockBalanceDto linkedStock = summary.stream()
            .filter(s -> linkedItemId.equals(s.inventoryItemId()))
            .findFirst()
            .orElseThrow();
        assertThat(linkedStock.currentQuantity()).isEqualByComparingTo(new BigDecimal("5.0000"));
        assertThat(linkedStock.averageUnitCost()).isEqualByComparingTo(new BigDecimal("8.0000"));

        List<KardexMovementDto> kardex = inventoryPublicApi.getKardexMovements(tenantId, branchId, linkedItemId);
        assertThat(kardex).anyMatch(m -> "PURCHASE_IN".equals(m.movementType())
            && m.quantity().compareTo(new BigDecimal("5.0000")) == 0
            && batch1Id.equals(m.referenceId()));

        // Verificar bitácora paginada y consulta individual
        mockMvc.perform(get("/api/v1/inventory/batch-loads")
                .param("page", "0")
                .param("size", "10")
                .header("Authorization", adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[0].documentNumber").value("REC-002"))
            .andExpect(jsonPath("$.content[1].documentNumber").value("FAC-001"));

        mockMvc.perform(get("/api/v1/inventory/batch-loads/" + batch1Id)
                .header("Authorization", adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(batch1Id.toString()))
            .andExpect(jsonPath("$.items", hasSize(2)));
    }

    @Test
    @DisplayName("TASK-713: Si una línea tiene código inexistente hace rollback completo sin alterar stock ni persistir bitácora")
    void shouldRollbackCompleteBatchWhenAnyItemCodeDoesNotExist() throws Exception {
        String validCode = "RBK-" + UUID.randomUUID().toString().substring(0, 5).toUpperCase();
        MvcResult itemRes = mockMvc.perform(post("/api/v1/inventory/items")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "code": "%s",
                        "name": "Leche Entera",
                        "unit": "LITER",
                        "itemType": "RAW",
                        "baseUnitCost": 6.0000,
                        "currentStock": 10.0000
                    }
                    """, validCode)))
            .andExpect(status().isCreated())
            .andReturn();
        UUID itemId = UUID.fromString(objectMapper.readTree(itemRes.getResponse().getContentAsString()).get("id").asText());

        String missingDocNum = "FAIL-DOC-" + UUID.randomUUID().toString().substring(0, 6);

        // Línea 1 válida + Línea 2 con código inexistente -> debe fallar con 404 y hacer rollback de Línea 1 y cabecera
        mockMvc.perform(post("/api/v1/inventory/batch-loads")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "documentType": "INVOICE",
                        "documentNumber": "%s",
                        "supplierName": "Proveedor Rollback",
                        "items": [
                            { "itemCode": "%s", "quantity": 15.0000, "totalCost": 150.00 },
                            { "itemCode": "NO-EXISTE-999", "quantity": 2.0000, "totalCost": 20.00 }
                        ]
                    }
                    """, missingDocNum, validCode)))
            .andExpect(status().isNotFound());

        // Verificar que stock y costo del ítem válido siguen exactamente intactos (10.0000 y 6.0000)
        mockMvc.perform(get("/api/v1/inventory/items/" + itemId)
                .header("Authorization", adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.currentStock").value(10.0))
            .andExpect(jsonPath("$.baseUnitCost").value(6.0));

        // Verificar que la bitácora no registró la cabecera fallida
        mockMvc.perform(get("/api/v1/inventory/batch-loads")
                .param("search", missingDocNum)
                .header("Authorization", adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content", hasSize(0)));
    }

    @Test
    @DisplayName("TASK-713: RBAC rechaza con 403 Forbidden a usuarios sin permisos de inventario (CASHIER)")
    void shouldRejectCashierOnInventoryItemsAndBatchLoads() throws Exception {
        mockMvc.perform(get("/api/v1/inventory/items")
                .header("Authorization", cashierToken))
            .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/inventory/items")
                .header("Authorization", cashierToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "name": "No Autorizado",
                        "unit": "UNIT"
                    }
                    """))
            .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/inventory/batch-loads")
                .header("Authorization", cashierToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "documentType": "INVOICE",
                        "items": [
                            { "itemCode": "X", "quantity": 1, "unitCost": 10 }
                        ]
                    }
                    """))
            .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/inventory/batch-loads")
                .header("Authorization", cashierToken))
            .andExpect(status().isForbidden());
    }
}
