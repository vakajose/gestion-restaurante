package com.restaurant.app.modules.inventory;

import com.restaurant.app.core.common.domain.Branch;
import com.restaurant.app.core.common.domain.Tenant;
import com.restaurant.app.core.common.repository.BranchRepository;
import com.restaurant.app.core.common.repository.TenantRepository;
import com.restaurant.app.core.inventory.api.StockAvailabilityPort;
import com.restaurant.app.core.security.AppUser;
import com.restaurant.app.core.security.AppUserRepository;
import com.restaurant.app.core.security.JwtService;
import com.restaurant.app.core.security.SystemPermissions;
import com.restaurant.app.modules.configuration.api.ConfigurationPublicApi;
import com.restaurant.app.modules.configuration.api.ParameterScope;
import com.restaurant.app.modules.configuration.api.SystemParameter;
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
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class StockLedgerAndLotsIntegrationTest {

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
    private ConfigurationPublicApi configurationPublicApi;

    @Autowired
    private StockAvailabilityPort stockAvailabilityPort;

    private MockMvc mockMvc;
    private UUID tenantId;
    private UUID branchId;
    private UUID adminUserId;
    private String adminToken;
    private LocalDate branchToday;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
            .webAppContextSetup(context)
            .apply(springSecurity())
            .build();

        Tenant tenant = tenantRepository.save(new Tenant("Ledger Lots Tenant", "ledger-" + UUID.randomUUID()));
        tenantId = tenant.getId();
        Branch branch = branchRepository.save(new Branch(tenantId, "Sucursal La Paz", "America/La_Paz"));
        branchId = branch.getId();
        branchToday = LocalDate.now(ZoneId.of("America/La_Paz"));

        AppUser admin = new AppUser(
            tenantId,
            branchId,
            "admin_ledger_" + UUID.randomUUID().toString().substring(0, 6),
            "admin.ledger@test.com",
            "hash",
            "ADMIN_TENANT"
        );
        admin = appUserRepository.save(admin);
        adminUserId = admin.getId();

        adminToken = "Bearer " + jwtService.generateToken(
            adminUserId,
            admin.getUsername(),
            "ADMIN_TENANT",
            tenantId,
            branchId,
            tenant.getSlug(),
            List.copyOf(SystemPermissions.ALL_PERMISSIONS)
        );
    }

    @Test
    @DisplayName("Recepción con PackagingConverter (Caja x 24), auto-lote AUTO-YYYYMMDD, clientBatchId idempotente y consulta /lots")
    void shouldReceivePurchaseWithPackagingAutoLotAndIdempotentClientBatchId() throws Exception {
        MvcResult itemRes = mockMvc.perform(post("/api/v1/inventory/items")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "branchId": "%s",
                        "code": "CERV-01",
                        "name": "Cerveza Pack",
                        "unit": "UND",
                        "itemNature": "MERCHANDISE",
                        "trackLots": true,
                        "trackExpiration": false,
                        "rotationPolicy": "FIFO",
                        "currentStock": 0
                    }
                    """, branchId)))
            .andExpect(status().isCreated())
            .andReturn();
        UUID itemId = UUID.fromString(objectMapper.readTree(itemRes.getResponse().getContentAsString()).get("id").asText());

        MvcResult packRes = mockMvc.perform(post("/api/v1/inventory/items/" + itemId + "/packagings")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "name": "Caja x 24",
                        "factorToBase": 24,
                        "isDefaultPurchase": true
                    }
                    """))
            .andExpect(status().isCreated())
            .andReturn();
        UUID packId = UUID.fromString(objectMapper.readTree(packRes.getResponse().getContentAsString()).get("id").asText());

        UUID clientBatchId = UUID.randomUUID();
        String payload = String.format("""
            {
                "branchId": "%s",
                "clientBatchId": "%s",
                "documentType": "INVOICE",
                "documentNumber": "FAC-PACK-01",
                "supplierName": "Cervecería",
                "items": [
                    {
                        "inventoryItemId": "%s",
                        "packagingId": "%s",
                        "quantity": 2,
                        "totalCost": 240.00
                    }
                ]
            }
            """, branchId, clientBatchId, itemId, packId);

        MvcResult res1 = mockMvc.perform(post("/api/v1/inventory/batch-loads")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.items[0].quantity").value(48.0))
            .andExpect(jsonPath("$.items[0].unitCost").value(5.0))
            .andExpect(jsonPath("$.items[0].enteredQuantity").value(2.0))
            .andExpect(jsonPath("$.items[0].packagingFactor").value(24.0))
            .andExpect(jsonPath("$.items[0].packagingName").value("Caja x 24"))
            .andReturn();

        String batchId1 = objectMapper.readTree(res1.getResponse().getContentAsString()).get("id").asText();

        // Reenvío idempotente con mismo clientBatchId no duplica stock ni crea nuevo batch
        MvcResult res2 = mockMvc.perform(post("/api/v1/inventory/batch-loads")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
            .andExpect(status().isCreated())
            .andReturn();
        assertThat(objectMapper.readTree(res2.getResponse().getContentAsString()).get("id").asText()).isEqualTo(batchId1);

        mockMvc.perform(get("/api/v1/inventory/items/" + itemId)
                .header("Authorization", adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.currentStock").value(48.0))
            .andExpect(jsonPath("$.baseUnitCost").value(5.0));

        String expectedAutoLot = "AUTO-" + DateTimeFormatter.BASIC_ISO_DATE.format(branchToday);
        mockMvc.perform(get("/api/v1/inventory/lots")
                .param("branchId", branchId.toString())
                .param("inventoryItemId", itemId.toString())
                .header("Authorization", adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(1)))
            .andExpect(jsonPath("$[0].lotCode").value(expectedAutoLot))
            .andExpect(jsonPath("$[0].currentQuantity").value(48.0));
    }

    @Test
    @DisplayName("FEFO timezone-aware bloquea vencidos en descarga automática, permite baja EXPIRED_WRITE_OFF y soporta los 6 MovementReason")
    void shouldSupportFefoExpiryBlockingAndAllSixTypedAdjustmentReasons() throws Exception {
        MvcResult itemRes = mockMvc.perform(post("/api/v1/inventory/items")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "branchId": "%s",
                        "code": "YOG-01",
                        "name": "Yogurt Natural",
                        "unit": "UND",
                        "itemNature": "MERCHANDISE",
                        "trackLots": true,
                        "trackExpiration": true,
                        "rotationPolicy": "FEFO",
                        "expiryAlertDays": 10
                    }
                    """, branchId)))
            .andExpect(status().isCreated())
            .andReturn();
        UUID itemId = UUID.fromString(objectMapper.readTree(itemRes.getResponse().getContentAsString()).get("id").asText());

        // Cargar lote vencido (-2 días) y lote vigente (+15 días)
        LocalDate expOld = branchToday.minusDays(2);
        LocalDate expFresh = branchToday.plusDays(15);

        mockMvc.perform(post("/api/v1/inventory/batch-loads")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "branchId": "%s",
                        "documentType": "INVOICE",
                        "items": [
                            { "inventoryItemId": "%s", "quantity": 5, "unitCost": 10.00, "lotCode": "LOT-VENC", "expirationDate": "%s" },
                            { "inventoryItemId": "%s", "quantity": 10, "unitCost": 12.00, "lotCode": "LOT-VIG", "expirationDate": "%s" }
                        ]
                    }
                    """, branchId, itemId, expOld, itemId, expFresh)))
            .andExpect(status().isCreated());

        // Verificar filtro expiredOnly en /lots
        mockMvc.perform(get("/api/v1/inventory/lots")
                .param("branchId", branchId.toString())
                .param("inventoryItemId", itemId.toString())
                .param("expiredOnly", "true")
                .header("Authorization", adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(1)))
            .andExpect(jsonPath("$[0].lotCode").value("LOT-VENC"))
            .andExpect(jsonPath("$[0].expirySemaphore").value("EXPIRED"));

        // Consumo operativo de 12 unidades debe fallar (409) porque 5 vencidas están bloqueadas (solo 10 vigentes)
        mockMvc.perform(post("/api/v1/inventory/adjustments")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "branchId": "%s",
                        "inventoryItemId": "%s",
                        "reason": "OPERATIONAL_CONSUMPTION",
                        "quantity": 12,
                        "notes": "Intento excede vigente"
                    }
                    """, branchId, itemId)))
            .andExpect(status().isConflict());

        // Baja tipificada EXPIRED_WRITE_OFF sí permite descargar las 5 unidades vencidas
        mockMvc.perform(post("/api/v1/inventory/adjustments")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "branchId": "%s",
                        "inventoryItemId": "%s",
                        "reason": "EXPIRED_WRITE_OFF",
                        "quantity": 5,
                        "notes": "Descarte vencidos"
                    }
                    """, branchId, itemId)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.reason").value("EXPIRED_WRITE_OFF"))
            .andExpect(jsonPath("$.newBranchStock").value(10.0));

        // Otros motivos de salida: OPERATIONAL_CONSUMPTION (2), WASTE_DAMAGE (1), INTERNAL_CAPITALIZATION (1) -> quedan 6
        for (String reason : List.of("OPERATIONAL_CONSUMPTION", "WASTE_DAMAGE", "INTERNAL_CAPITALIZATION")) {
            mockMvc.perform(post("/api/v1/inventory/adjustments")
                    .header("Authorization", adminToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(String.format("""
                        {
                            "branchId": "%s",
                            "inventoryItemId": "%s",
                            "reason": "%s",
                            "quantity": 1,
                            "notes": "Ajuste %s"
                        }
                        """, branchId, itemId, reason, reason)))
                .andExpect(status().isOk());
        }

        // Motivo entrada FOUND_SURPLUS (+2 a 12.00) y SUPPLIER_BONUS (+8 a costo 0) -> stock final = 16
        mockMvc.perform(post("/api/v1/inventory/adjustments")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "branchId": "%s",
                        "inventoryItemId": "%s",
                        "reason": "FOUND_SURPLUS",
                        "quantity": 2,
                        "lotCode": "LOT-SOB",
                        "expirationDate": "%s",
                        "unitCost": 12.00,
                        "notes": "Sobrante encontrado"
                    }
                    """, branchId, itemId, expFresh.plusDays(5))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.newBranchStock").value(9.0));

        mockMvc.perform(post("/api/v1/inventory/adjustments")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "branchId": "%s",
                        "inventoryItemId": "%s",
                        "reason": "SUPPLIER_BONUS",
                        "quantity": 9,
                        "lotCode": "LOT-BONO",
                        "expirationDate": "%s",
                        "notes": "Bonificación sin costo"
                    }
                    """, branchId, itemId, expFresh.plusDays(10))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.newBranchStock").value(18.0));
    }

    @Test
    @DisplayName("Costeo dual: LOT_ACTUAL_COST valoriza salidas al costo del lote FEFO y recalcula promedio de remanentes")
    void shouldSwitchValuationMethodToLotActualCost() throws Exception {
        configurationPublicApi.setOverride(
            SystemParameter.INVENTORY_VALUATION_METHOD,
            ParameterScope.TENANT,
            tenantId,
            null,
            "LOT_ACTUAL_COST",
            adminUserId,
            "Test LOT_ACTUAL_COST"
        );

        MvcResult itemRes = mockMvc.perform(post("/api/v1/inventory/items")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "branchId": "%s",
                        "code": "PROT-01",
                        "name": "Proteína Whey",
                        "unit": "UND",
                        "itemNature": "MERCHANDISE",
                        "trackLots": true,
                        "trackExpiration": true,
                        "rotationPolicy": "FEFO"
                    }
                    """, branchId)))
            .andExpect(status().isCreated())
            .andReturn();
        UUID itemId = UUID.fromString(objectMapper.readTree(itemRes.getResponse().getContentAsString()).get("id").asText());

        // Lote A vence antes (+5 días) costo 100.00 (4 und); Lote B vence después (+30 días) costo 200.00 (6 und)
        mockMvc.perform(post("/api/v1/inventory/batch-loads")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "branchId": "%s",
                        "documentType": "INVOICE",
                        "items": [
                            { "inventoryItemId": "%s", "quantity": 4, "unitCost": 100.00, "lotCode": "L-A", "expirationDate": "%s" },
                            { "inventoryItemId": "%s", "quantity": 6, "unitCost": 200.00, "lotCode": "L-B", "expirationDate": "%s" }
                        ]
                    }
                    """, branchId, itemId, branchToday.plusDays(5), itemId, branchToday.plusDays(30))))
            .andExpect(status().isCreated());

        // Salida de 5 unidades: consume 4 de L-A (400) + 1 de L-B (200) -> quedan 5 de L-B (a 200.00), nuevo promedio = 200.00
        MvcResult adjRes = mockMvc.perform(post("/api/v1/inventory/adjustments")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "branchId": "%s",
                        "inventoryItemId": "%s",
                        "reason": "WASTE_DAMAGE",
                        "quantity": 5,
                        "notes": "Salida dual"
                    }
                    """, branchId, itemId)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.newBranchStock").value(5.0))
            .andExpect(jsonPath("$.averageUnitCost").value(200.0))
            .andReturn();

        JsonNode adjJson = objectMapper.readTree(adjRes.getResponse().getContentAsString());
        assertThat(adjJson.get("kardexMovementIds")).hasSize(2);
    }

    @Test
    @DisplayName("Valida vencimiento obligatorio, suma multi-sucursal en inventory_items, SUPPLIER_BONUS reduce WAC y StockAvailabilityPort excluye lotes vencidos")
    void shouldValidateExpiryMultiBranchSumSupplierBonusWacAndStockAvailabilityPort() throws Exception {
        Branch branch2 = branchRepository.save(new Branch(tenantId, "Sucursal Norte", "America/La_Paz"));

        MvcResult itemRes = mockMvc.perform(post("/api/v1/inventory/items")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "code": "LECHE-MB",
                        "name": "Leche Multi Sucursal",
                        "unit": "UND",
                        "itemNature": "RAW_MATERIAL",
                        "trackLots": true,
                        "trackExpiration": true,
                        "rotationPolicy": "FEFO"
                    }
                    """)))
            .andExpect(status().isCreated())
            .andReturn();
        UUID itemId = UUID.fromString(objectMapper.readTree(itemRes.getResponse().getContentAsString()).get("id").asText());

        // 1. trackExpiration = true sin expirationDate -> 400 Bad Request
        mockMvc.perform(post("/api/v1/inventory/batch-loads")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "branchId": "%s",
                        "documentType": "INVOICE",
                        "items": [
                            { "inventoryItemId": "%s", "quantity": 5, "unitCost": 10.00 }
                        ]
                    }
                    """, branchId, itemId)))
            .andExpect(status().isBadRequest());

        // 2. Compra en branch 1 (10 und a 10.00) + bonificación SUPPLIER_BONUS en branch 1 (10 und a costo 0) -> WAC = 5.00
        mockMvc.perform(post("/api/v1/inventory/batch-loads")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "branchId": "%s",
                        "documentType": "INVOICE",
                        "items": [
                            { "inventoryItemId": "%s", "quantity": 10, "unitCost": 10.00, "lotCode": "L-VIG", "expirationDate": "%s" }
                        ]
                    }
                    """, branchId, itemId, branchToday.plusDays(20))))
            .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/inventory/adjustments")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "branchId": "%s",
                        "inventoryItemId": "%s",
                        "reason": "SUPPLIER_BONUS",
                        "quantity": 10,
                        "lotCode": "L-BON",
                        "expirationDate": "%s",
                        "notes": "Bonificación"
                    }
                    """, branchId, itemId, branchToday.plusDays(25))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.newBranchStock").value(20.0))
            .andExpect(jsonPath("$.averageUnitCost").value(5.0));

        // 3. Compra en branch 2 (5 und vencidas ayer) -> inventory_items.current_stock = 20 + 5 = 25
        mockMvc.perform(post("/api/v1/inventory/batch-loads")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "branchId": "%s",
                        "documentType": "INVOICE",
                        "items": [
                            { "inventoryItemId": "%s", "quantity": 5, "unitCost": 6.00, "lotCode": "L-EXP", "expirationDate": "%s" }
                        ]
                    }
                    """, branch2.getId(), itemId, branchToday.minusDays(1))))
            .andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/inventory/items/" + itemId)
                .header("Authorization", adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.currentStock").value(25.0));

        // 4. StockAvailabilityPort en branch2: con BLOCK_AUTO_DISPATCH y allow_negative_stock=false, los 5 vencidos NO cuentan -> available = false
        configurationPublicApi.setOverride(
            SystemParameter.INVENTORY_ALLOW_NEGATIVE_STOCK,
            ParameterScope.TENANT,
            tenantId,
            null,
            "false",
            adminUserId,
            "Strict availability check"
        );
        StockAvailabilityPort.StockAvailabilityResult strictBlocked = stockAvailabilityPort.checkSellableAvailability(
            tenantId,
            branch2.getId(),
            List.of(new StockAvailabilityPort.SellableStockDemand(
                null,
                "Extra Leche",
                1,
                List.of(),
                List.of(new StockAvailabilityPort.ModifierStockDemand(itemId, "Extra Leche", new java.math.BigDecimal("2.0000")))
            ))
        );
        assertThat(strictBlocked.available()).isFalse();
        assertThat(strictBlocked.deficitMessages()).isNotEmpty();

        // Con WARN_ONLY, los 5 vencidos sí cuentan -> available = true
        configurationPublicApi.setOverride(
            SystemParameter.INVENTORY_EXPIRED_LOT_POLICY,
            ParameterScope.BRANCH,
            tenantId,
            branch2.getId(),
            "WARN_ONLY",
            adminUserId,
            "Allow expired with warning"
        );
        StockAvailabilityPort.StockAvailabilityResult warnAllowed = stockAvailabilityPort.checkSellableAvailability(
            tenantId,
            branch2.getId(),
            List.of(new StockAvailabilityPort.SellableStockDemand(
                null,
                "Extra Leche",
                1,
                List.of(),
                List.of(new StockAvailabilityPort.ModifierStockDemand(itemId, "Extra Leche", new java.math.BigDecimal("2.0000")))
            ))
        );
        assertThat(warnAllowed.available()).isTrue();
    }
}
