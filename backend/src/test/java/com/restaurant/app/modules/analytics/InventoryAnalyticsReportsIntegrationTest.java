package com.restaurant.app.modules.analytics;

import com.restaurant.app.core.common.domain.Branch;
import com.restaurant.app.core.common.domain.Tenant;
import com.restaurant.app.core.common.repository.BranchRepository;
import com.restaurant.app.core.common.repository.TenantRepository;
import com.restaurant.app.core.security.AppUser;
import com.restaurant.app.core.security.AppUserRepository;
import com.restaurant.app.core.security.JwtService;
import com.restaurant.app.core.security.SystemPermissions;
import com.restaurant.app.core.security.TenantContext;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.finance.api.FinancePublicApi;
import com.restaurant.app.modules.finance.api.OpenShiftRequest;
import org.junit.jupiter.api.AfterEach;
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
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class InventoryAnalyticsReportsIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private BranchRepository branchRepository;

    @Autowired
    private AppUserRepository userRepository;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private FinancePublicApi financePublicApi;

    private MockMvc mockMvc;
    private String authHeader;
    private UUID tenantId;
    private UUID branchAId;
    private UUID branchBId;
    private UUID adminUserId;

    @BeforeEach
    void setUp() throws Exception {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();

        String suffix = UUID.randomUUID().toString().substring(0, 6);
        Tenant tenant = tenantRepository.save(new Tenant("Analytics Inv " + suffix, "NIT-ANL-" + suffix));
        this.tenantId = tenant.getId();
        Branch branchA = branchRepository.save(new Branch(tenantId, "Sede A", "America/La_Paz"));
        Branch branchB = branchRepository.save(new Branch(tenantId, "Sede B", "America/La_Paz"));
        this.branchAId = branchA.getId();
        this.branchBId = branchB.getId();

        AppUser admin = userRepository.save(new AppUser(
            tenantId, branchAId, "admin_anl_" + suffix, "admin_anl_" + suffix + "@test.local",
            "hashed", "ADMIN_TENANT"
        ));
        this.adminUserId = admin.getId();

        String token = jwtService.generateToken(
            admin, tenant.getSlug(), SystemPermissions.ALL_PERMISSIONS, Set.of(branchAId, branchBId)
        );
        this.authHeader = "Bearer " + token;

        TenantContextHolder.set(new TenantContext(
            tenantId, branchAId, adminUserId, admin.getUsername(), "ADMIN_TENANT",
            tenant.getSlug(), SystemPermissions.ALL_PERMISSIONS, Set.of(branchAId, branchBId)
        ));

        financePublicApi.openShift(new OpenShiftRequest(branchAId, new BigDecimal("100.00")));
    }

    @AfterEach
    void tearDown() {
        TenantContextHolder.clear();
    }

    @Test
    @DisplayName("N3: /reports/stock filtra por subárbol de categoría, naturaleza y consolida múltiples sucursales")
    void shouldFilterAndConsolidateStockReportAcrossBranchesCategoriesAndNatures() throws Exception {
        UUID parentCatId = createInventoryCategory("50", "Reventa Custom", null);
        UUID childCatId = createInventoryCategory("50.01", "Proteínas Custom", parentCatId);
        UUID opsCatId = createInventoryCategory("60", "Suministros Custom", null);

        UUID wheyId = createItem("WHEY-R1", "Whey Gold", "UNIT", "MERCHANDISE", childCatId, false, false, "NONE", null);
        UUID soapId = createItem("SOAP-R1", "Detergente Piso", "LITER", "OPERATIONAL_SUPPLY", opsCatId, false, false, "NONE", null);

        // Cargar Whey en Sede A (10 @ 100) y Sede B (5 @ 100)
        loadStock(branchAId, wheyId, "10.0000", "100.0000", null, null);
        loadStock(branchBId, wheyId, "5.0000", "100.0000", null, null);
        // Cargar Detergente en Sede A (4 @ 25)
        loadStock(branchAId, soapId, "4.0000", "25.0000", null, null);

        // Filtro por categoría padre ("10") incluye hija ("10.01" -> Whey) y excluye Detergente
        mockMvc.perform(get("/api/v1/reports/stock")
                .header("Authorization", authHeader)
                .param("branchId", branchAId.toString())
                .param("categoryId", parentCatId.toString()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[*].itemName").value(hasItem("Whey Gold")))
            .andExpect(jsonPath("$.items[*].itemName").value(not(hasItem("Detergente Piso"))));

        // Filtro por naturaleza OPERATIONAL_SUPPLY
        mockMvc.perform(get("/api/v1/reports/stock")
                .header("Authorization", authHeader)
                .param("branchId", branchAId.toString())
                .param("itemNature", "OPERATIONAL_SUPPLY"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalItems").value(1))
            .andExpect(jsonPath("$.items[0].itemName").value("Detergente Piso"));

        // Consolidado multi-sucursal (sin branchId, consolidated=true)
        MvcResult consRes = mockMvc.perform(get("/api/v1/reports/stock")
                .header("Authorization", authHeader)
                .param("consolidated", "true"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.consolidated").value(true))
            .andExpect(jsonPath("$.byNature").isNotEmpty())
            .andExpect(jsonPath("$.byCategory").isNotEmpty())
            .andReturn();

        JsonNode consJson = objectMapper.readTree(consRes.getResponse().getContentAsString());
        // Total = 1000 (Whey A) + 500 (Whey B) + 100 (Soap A) = 1600.00
        assertThat(consJson.get("totalInventoryValue").decimalValue()).isEqualByComparingTo("1600.00");
        assertThat(consJson.get("byNature")).anySatisfy(n -> {
            assertThat(n.get("itemNature").asText()).isEqualTo("MERCHANDISE");
            assertThat(n.get("totalValue").decimalValue()).isEqualByComparingTo("1500.00");
        });
    }

    @Test
    @DisplayName("N3: /reports/inventory-lots expone costo de lote vs CPP/WAC, semáforos de vencimiento y filtros")
    void shouldReportDualLotVsWacValuationAndExpirySemaphores() throws Exception {
        UUID catId = createInventoryCategory("70", "Suplementos Custom", null);
        UUID dualItemId = createItem("DUAL-L1", "Creatina Monohidrato", "UNIT", "MERCHANDISE", catId, true, true, "FEFO", 30);
        UUID noExpItemId = createItem("NOEXP-L1", "Shaker Clásico", "UNIT", "MERCHANDISE", catId, true, false, "FIFO", null);

        LocalDate today = LocalDate.now();
        // Lote 1 vigente lejano: 10 @ 20.00
        loadStock(branchAId, dualItemId, "10.0000", "20.0000", "LOT-OK", today.plusDays(120));
        // Lote 2 por vencer (10 días <= 30): 10 @ 30.00 -> WAC = (200 + 300) / 20 = 25.00
        loadStock(branchAId, dualItemId, "10.0000", "30.0000", "LOT-WARN", today.plusDays(10));
        // Lote 3 vencido: 5 @ 25.00 -> WAC se mantiene 25.00
        loadStock(branchAId, dualItemId, "5.0000", "25.0000", "LOT-EXP", today.minusDays(3));
        // Lote 4 sin vencimiento
        loadStock(branchAId, noExpItemId, "4.0000", "15.0000", "LOT-NOEXP", null);

        MvcResult res = mockMvc.perform(get("/api/v1/reports/inventory-lots")
                .header("Authorization", authHeader)
                .param("branchId", branchAId.toString()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.expiredLotsCount").value(1))
            .andExpect(jsonPath("$.expiringSoonCount").value(1))
            .andReturn();

        JsonNode root = objectMapper.readTree(res.getResponse().getContentAsString());
        assertThat(root.get("lots")).anySatisfy(l -> {
            if ("LOT-OK".equals(l.get("lotCode").asText())) {
                assertThat(l.get("expirySemaphore").asText()).isEqualTo("OK");
                assertThat(l.get("lotUnitCost").decimalValue()).isEqualByComparingTo("20.0000");
                assertThat(l.get("wacUnitCost").decimalValue()).isEqualByComparingTo("25.0000");
                assertThat(l.get("lotTotalValue").decimalValue()).isEqualByComparingTo("200.00");
                assertThat(l.get("wacTotalValue").decimalValue()).isEqualByComparingTo("250.00");
            }
        });
        assertThat(root.get("lots")).anyMatch(l -> "LOT-WARN".equals(l.get("lotCode").asText()) && "WARNING".equals(l.get("expirySemaphore").asText()));
        assertThat(root.get("lots")).anyMatch(l -> "LOT-EXP".equals(l.get("lotCode").asText()) && "EXPIRED".equals(l.get("expirySemaphore").asText()));
        assertThat(root.get("lots")).anyMatch(l -> "LOT-NOEXP".equals(l.get("lotCode").asText()) && "NO_EXPIRY".equals(l.get("expirySemaphore").asText()));

        // Filtro expiredOnly=true
        mockMvc.perform(get("/api/v1/reports/inventory-lots")
                .header("Authorization", authHeader)
                .param("branchId", branchAId.toString())
                .param("expiredOnly", "true"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.lots.length()").value(1))
            .andExpect(jsonPath("$.lots[0].lotCode").value("LOT-EXP"));

        // Filtro expiringWithinDays=15
        mockMvc.perform(get("/api/v1/reports/inventory-lots")
                .header("Authorization", authHeader)
                .param("branchId", branchAId.toString())
                .param("expiringWithinDays", "15"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.lots.length()").value(1))
            .andExpect(jsonPath("$.lots[0].lotCode").value("LOT-WARN"));
    }

    @Test
    @DisplayName("N3: /reports/inventory-movements consolida flujos valorizados (PURCHASE_IN, OPERATIONAL_CONSUMPTION, EXPIRED_WRITE_OFF) por rango local de sucursal")
    void shouldReportValuedMovementsAndTypedAdjustmentsByBranchTimezoneRange() throws Exception {
        UUID opsCatId = createInventoryCategory("80", "Suministros Mov Custom", null);
        UUID itemId = createItem("CLORO-M1", "Cloro Industrial", "LITER", "OPERATIONAL_SUPPLY", opsCatId, true, true, "FEFO", 15);

        // Compra: 10 vigentes + 1 vencido @ 20.00 = 220.00
        loadStock(branchAId, itemId, "10.0000", "20.0000", "LOT-CL1", LocalDate.now().plusDays(60));
        loadStock(branchAId, itemId, "1.0000", "20.0000", "LOT-CL-EXP", LocalDate.now().minusDays(2));

        // Consumo operativo interno: 2 @ 20.00 = 40.00
        mockMvc.perform(post("/api/v1/inventory/adjustments")
                .header("Authorization", authHeader)
                .param("branchId", branchAId.toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "inventoryItemId": "%s",
                        "reason": "OPERATIONAL_CONSUMPTION",
                        "quantity": 2.0000,
                        "notes": "Limpieza de vestuarios"
                    }
                    """, itemId)))
            .andExpect(status().isOk());

        // Baja por vencimiento: 1 @ 20.00 = 20.00
        mockMvc.perform(post("/api/v1/inventory/adjustments")
                .header("Authorization", authHeader)
                .param("branchId", branchAId.toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "inventoryItemId": "%s",
                        "reason": "EXPIRED_WRITE_OFF",
                        "quantity": 1.0000,
                        "notes": "Envase caducado"
                    }
                    """, itemId)))
            .andExpect(status().isOk());

        LocalDate today = LocalDate.now();
        MvcResult reportRes = mockMvc.perform(get("/api/v1/reports/inventory-movements")
                .header("Authorization", authHeader)
                .param("branchId", branchAId.toString())
                .param("from", today.minusDays(1).toString())
                .param("to", today.plusDays(1).toString())
                .param("itemNature", "OPERATIONAL_SUPPLY"))
            .andExpect(status().isOk())
            .andReturn();

        JsonNode report = objectMapper.readTree(reportRes.getResponse().getContentAsString());
        assertThat(report.get("purchasesTotalValue").decimalValue()).isEqualByComparingTo("220.00");
        assertThat(report.get("operationalConsumptionTotalValue").decimalValue()).isEqualByComparingTo("40.00");
        assertThat(report.get("wasteAndExpiredTotalValue").decimalValue()).isEqualByComparingTo("20.00");
        assertThat(report.get("movements").size()).isGreaterThanOrEqualTo(3);

        // Filtrar solo OPERATIONAL_CONSUMPTION
        mockMvc.perform(get("/api/v1/reports/inventory-movements")
                .header("Authorization", authHeader)
                .param("branchId", branchAId.toString())
                .param("from", today.minusDays(1).toString())
                .param("to", today.plusDays(1).toString())
                .param("movementReason", "OPERATIONAL_CONSUMPTION"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.movements.length()").value(1))
            .andExpect(jsonPath("$.movements[0].movementType").value("OPERATIONAL_CONSUMPTION"));
    }

    private UUID createInventoryCategory(String code, String name, UUID parentId) throws Exception {
        String parentJson = parentId != null ? "\"" + parentId + "\"" : "null";
        MvcResult res = mockMvc.perform(post("/api/v1/inventory/categories")
                .header("Authorization", authHeader)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "code": "%s",
                        "name": "%s",
                        "parentId": %s
                    }
                    """, code, name, parentJson)))
            .andExpect(status().isCreated())
            .andReturn();
        return UUID.fromString(objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asText());
    }

    private UUID createItem(
        String code, String name, String unit, String nature, UUID categoryId,
        boolean trackLots, boolean trackExp, String policy, Integer alertDays
    ) throws Exception {
        String alertJson = alertDays != null ? alertDays.toString() : "null";
        MvcResult res = mockMvc.perform(post("/api/v1/inventory/items")
                .header("Authorization", authHeader)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "categoryId": "%s",
                        "code": "%s",
                        "name": "%s",
                        "unit": "%s",
                        "itemNature": "%s",
                        "trackLots": %s,
                        "trackExpiration": %s,
                        "rotationPolicy": "%s",
                        "expiryAlertDays": %s,
                        "baseUnitCost": 0,
                        "currentStock": 0,
                        "minStock": 1
                    }
                    """, categoryId, code, name, unit, nature, trackLots, trackExp, policy, alertJson)))
            .andExpect(status().isCreated())
            .andReturn();
        return UUID.fromString(objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asText());
    }

    private void loadStock(UUID targetBranchId, UUID itemId, String qty, String unitCost, String lotCode, LocalDate expDate) throws Exception {
        String lotJson = lotCode != null ? "\"" + lotCode + "\"" : "null";
        String expJson = expDate != null ? "\"" + expDate + "\"" : "null";
        mockMvc.perform(post("/api/v1/inventory/batch-loads")
                .header("Authorization", authHeader)
                .param("branchId", targetBranchId.toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "documentType": "INVOICE",
                        "documentNumber": "FAC-%s",
                        "supplierName": "Proveedor Analytics",
                        "items": [
                            {
                                "inventoryItemId": "%s",
                                "quantity": %s,
                                "unitCost": %s,
                                "lotCode": %s,
                                "expirationDate": %s
                            }
                        ]
                    }
                    """, UUID.randomUUID().toString().substring(0, 5), itemId, qty, unitCost, lotJson, expJson)))
            .andExpect(status().isCreated());
    }
}
