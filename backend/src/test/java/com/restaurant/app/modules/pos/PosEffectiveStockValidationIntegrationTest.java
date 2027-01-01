package com.restaurant.app.modules.pos;

import java.util.stream.Collectors;
import java.util.Arrays;
import com.restaurant.app.modules.catalog.api.DailyMenuPublicApi;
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
import com.restaurant.app.modules.configuration.api.ConfigurationPublicApi;
import com.restaurant.app.modules.configuration.api.ParameterScope;
import com.restaurant.app.modules.configuration.api.SystemParameter;
import com.restaurant.app.modules.finance.api.FinancePublicApi;
import com.restaurant.app.modules.finance.api.OpenShiftRequest;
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
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class PosEffectiveStockValidationIntegrationTest {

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
    private ConfigurationPublicApi configurationPublicApi;

    @Autowired
    private FinancePublicApi financePublicApi;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private MockMvc mockMvc;
    private String authHeader;
    private UUID tenantId;
    private UUID branchId;
    private UUID adminUserId;
    private UUID shiftId;

    @Autowired
    private DailyMenuPublicApi dailyMenuPublicApi;
    private UUID categoryId;

    @BeforeEach
    void setUp() throws Exception {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();

        String suffix = UUID.randomUUID().toString().substring(0, 6);
        Tenant tenant = tenantRepository.save(new Tenant("Gym Stock Guard " + suffix, "NIT-PSG-" + suffix));
        this.tenantId = tenant.getId();
        Branch branch = branchRepository.save(new Branch(tenantId, "Sede Principal", "America/La_Paz"));
        this.branchId = branch.getId();

        AppUser admin = userRepository.save(new AppUser(
            tenantId, branchId, "admin_psg_" + suffix, "admin_psg_" + suffix + "@test.local",
            "hashed", "ADMIN_TENANT"
        ));
        this.adminUserId = admin.getId();

        String token = jwtService.generateToken(
            admin, tenant.getSlug(), SystemPermissions.ALL_PERMISSIONS, Set.of(branchId)
        );
        this.authHeader = "Bearer " + token;

        TenantContextHolder.set(new TenantContext(
            tenantId, branchId, adminUserId, admin.getUsername(), "ADMIN_TENANT",
            tenant.getSlug(), SystemPermissions.ALL_PERMISSIONS, Set.of(branchId)
        ));

        configurationPublicApi.setOverride(
            SystemParameter.INVENTORY_EXPIRED_LOT_POLICY, ParameterScope.TENANT, tenantId, null,
            "BLOCK_AUTO_DISPATCH", adminUserId, "Test expired lot block"
        );
        configurationPublicApi.setOverride(
            SystemParameter.INVENTORY_STOCKOUT_POLICY, ParameterScope.TENANT, tenantId, null,
            "BLOCK", adminUserId, "Test blocking policy"
        );

        this.shiftId = financePublicApi.openShift(new OpenShiftRequest(branchId, new BigDecimal("50.00"))).id();

        MvcResult catRes = mockMvc.perform(post("/api/v1/catalog/categories")
                .header("Authorization", authHeader)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    { "name": "Suplementos", "icon": "💊", "sortOrder": 1, "codePrefix": "SUP" }
                    """))
            .andExpect(status().isCreated())
            .andReturn();
        this.categoryId = UUID.fromString(objectMapper.readTree(catRes.getResponse().getContentAsString()).get("id").asText());
    }

    @AfterEach
    void tearDown() {
        TenantContextHolder.clear();
    }

    @Test
    @DisplayName("N3: BLOCK_AUTO_DISPATCH bloquea venta con 409 cuando solo existen lotes vencidos o stock vigente insuficiente; WARN_ONLY permite vender")
    void shouldBlockExpiredOnlyAndInsufficientNonExpiredStockBeforeOrderCreation() throws Exception {
        String sku = "BAR-" + UUID.randomUUID().toString().substring(0, 5).toUpperCase();

        // 1. Crear artículo con lotes + vencimiento FEFO
        MvcResult itemRes = mockMvc.perform(post("/api/v1/inventory/items")
                .header("Authorization", authHeader)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "branchId": "%s",
                        "code": "%s",
                        "name": "Barra Proteica FEFO",
                        "unit": "UNIT",
                        "itemNature": "MERCHANDISE",
                        "trackLots": true,
                        "trackExpiration": true,
                        "rotationPolicy": "FEFO",
                        "baseUnitCost": 10.0000,
                        "currentStock": 0,
                        "minStock": 2
                    }
                    """, branchId, sku)))
            .andExpect(status().isCreated())
            .andReturn();
        UUID itemId = UUID.fromString(objectMapper.readTree(itemRes.getResponse().getContentAsString()).get("id").asText());

        // 2. Recibir únicamente un lote VENCIDO (qty = 5, expiró hace 5 días)
        LocalDate expiredDate = LocalDate.now().minusDays(5);
        mockMvc.perform(post("/api/v1/inventory/batch-loads")
                .header("Authorization", authHeader)
                .param("branchId", branchId.toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "documentType": "INVOICE",
                        "documentNumber": "FAC-EXP-1",
                        "supplierName": "Proveedor Test",
                        "items": [
                            {
                                "inventoryItemId": "%s",
                                "quantity": 5.0000,
                                "unitCost": 10.0000,
                                "lotCode": "LOT-EXPIRED",
                                "expirationDate": "%s"
                            }
                        ]
                    }
                    """, itemId, expiredDate)))
            .andExpect(status().isCreated());

        // 3. Crear vendible DIRECT_UNIT enlazado
        MvcResult dishRes = mockMvc.perform(post("/api/v1/catalog/dishes")
                .header("Authorization", authHeader)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "categoryId": "%s",
                        "branchId": "%s",
                        "code": "%s",
                        "name": "Barra Proteica FEFO",
                        "salePrice": 20.00,
                        "isActive": true,
                        "inventoryStrategy": "DISH_AS_INVENTORY_UNIT",
                        "itemType": "PHYSICAL_PRODUCT",
                        "inventoryItemId": "%s",
                        "inventoryQtyPerSale": 1.0000
                    }
                    """, categoryId, branchId, sku, itemId)))
            .andExpect(status().isCreated())
            .andReturn();
        UUID dishId = UUID.fromString(objectMapper.readTree(dishRes.getResponse().getContentAsString()).get("id").asText());

        long ordersBefore = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM orders WHERE tenant_id = ?", Long.class, tenantId
        );

        // 4. Intentar vender 1 unidad con solo lote vencido -> 409 Conflict y CERO órdenes creadas
        mockMvc.perform(post("/api/v1/pos/orders")
                .header("Authorization", authHeader)
                .contentType(MediaType.APPLICATION_JSON)
                .content(buildOrderJson(dishId, 1, "20.00")))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.errorCode").value("INSUFFICIENT_STOCK_ERROR"));

        long ordersAfterBlock = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM orders WHERE tenant_id = ?", Long.class, tenantId
        );
        assertThat(ordersAfterBlock).isEqualTo(ordersBefore);

        // 5. Ingresar lote VIGENTE con qty = 3 (stock total = 8, pero vigente = 3)
        LocalDate freshDate = LocalDate.now().plusDays(90);
        mockMvc.perform(post("/api/v1/inventory/batch-loads")
                .header("Authorization", authHeader)
                .param("branchId", branchId.toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "documentType": "INVOICE",
                        "documentNumber": "FAC-FRESH-1",
                        "supplierName": "Proveedor Test",
                        "items": [
                            {
                                "inventoryItemId": "%s",
                                "quantity": 3.0000,
                                "unitCost": 12.0000,
                                "lotCode": "LOT-FRESH",
                                "expirationDate": "%s"
                            }
                        ]
                    }
                    """, itemId, freshDate)))
            .andExpect(status().isCreated());

        // 6. Vender 4 unidades falla con 409 (solo hay 3 vigentes)
        mockMvc.perform(post("/api/v1/pos/orders")
                .header("Authorization", authHeader)
                .contentType(MediaType.APPLICATION_JSON)
                .content(buildOrderJson(dishId, 4, "20.00")))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.errorCode").value("INSUFFICIENT_STOCK_ERROR"));

        // 7. Vender 3 unidades (exactamente lo vigente) tiene éxito -> 201 Created
        mockMvc.perform(post("/api/v1/pos/orders")
                .header("Authorization", authHeader)
                .contentType(MediaType.APPLICATION_JSON)
                .content(buildOrderJson(dishId, 3, "20.00")))
            .andExpect(status().isCreated());

        // 8. Cambiar a WARN_ONLY permite vender usando el stock total (incluye el lote vencido)
        configurationPublicApi.setOverride(
            SystemParameter.INVENTORY_EXPIRED_LOT_POLICY, ParameterScope.TENANT, tenantId, null,
            "WARN_ONLY", adminUserId, "Allow warn-only dispatch"
        );
        mockMvc.perform(post("/api/v1/pos/orders")
                .header("Authorization", authHeader)
                .contentType(MediaType.APPLICATION_JSON)
                .content(buildOrderJson(dishId, 1, "20.00")))
            .andExpect(status().isCreated());

        // 9. Avisar y permitir vende por encima del stock, pero lo vencido lo sigue gobernando su política
        configurationPublicApi.setOverride(
            SystemParameter.INVENTORY_EXPIRED_LOT_POLICY, ParameterScope.TENANT, tenantId, null,
            "BLOCK_AUTO_DISPATCH", adminUserId, "Restore block"
        );
        configurationPublicApi.setOverride(
            SystemParameter.INVENTORY_STOCKOUT_POLICY, ParameterScope.TENANT, tenantId, null,
            "WARN_ALLOW", adminUserId, "Warn and allow"
        );
        mockMvc.perform(post("/api/v1/pos/orders")
                .header("Authorization", authHeader)
                .contentType(MediaType.APPLICATION_JSON)
                .content(buildOrderJson(dishId, 10, "20.00")))
            .andExpect(status().isConflict());
        configurationPublicApi.setOverride(
            SystemParameter.INVENTORY_EXPIRED_LOT_POLICY, ParameterScope.TENANT, tenantId, null,
            "WARN_ONLY", adminUserId, "Allow expired"
        );
        mockMvc.perform(post("/api/v1/pos/orders")
                .header("Authorization", authHeader)
                .contentType(MediaType.APPLICATION_JSON)
                .content(buildOrderJson(dishId, 10, "20.00")))
            .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("N3: Vendibles COMMERCIAL_NO_INVENTORY y No controlar omiten validación de stock y se venden con 0 inventario")
    void shouldSkipStockCheckForCommercialAndManualIsolatedSellables() throws Exception {
        MvcResult commRes = mockMvc.perform(post("/api/v1/catalog/dishes")
                .header("Authorization", authHeader)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "categoryId": "%s",
                        "branchId": "%s",
                        "code": "PASE-%s",
                        "name": "Pase Diario Libre",
                        "salePrice": 35.00,
                        "isActive": true,
                        "inventoryStrategy": "COMMERCIAL_NO_INVENTORY",
                        "itemType": "SERVICE"
                    }
                    """, categoryId, branchId, UUID.randomUUID().toString().substring(0, 4).toUpperCase())))
            .andExpect(status().isCreated())
            .andReturn();
        UUID commDishId = UUID.fromString(objectMapper.readTree(commRes.getResponse().getContentAsString()).get("id").asText());

        mockMvc.perform(post("/api/v1/pos/orders")
                .header("Authorization", authHeader)
                .contentType(MediaType.APPLICATION_JSON)
                .content(buildOrderJson(commDishId, 5, "35.00")))
            .andExpect(status().isCreated());

        // MANUAL_ISOLATED en modo global omite chequeo incluso para DIRECT_UNIT sin stock
        String sku = "MAN-" + UUID.randomUUID().toString().substring(0, 4).toUpperCase();
        MvcResult itemRes = mockMvc.perform(post("/api/v1/inventory/items")
                .header("Authorization", authHeader)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "branchId": "%s",
                        "code": "%s",
                        "name": "Toalla Gym Sin Stock",
                        "unit": "UNIT",
                        "itemNature": "MERCHANDISE",
                        "currentStock": 0
                    }
                    """, branchId, sku)))
            .andExpect(status().isCreated())
            .andReturn();
        UUID itemId = UUID.fromString(objectMapper.readTree(itemRes.getResponse().getContentAsString()).get("id").asText());

        MvcResult manualDishRes = mockMvc.perform(post("/api/v1/catalog/dishes")
                .header("Authorization", authHeader)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "categoryId": "%s",
                        "branchId": "%s",
                        "code": "%s",
                        "name": "Toalla Gym Sin Stock",
                        "salePrice": 25.00,
                        "isActive": true,
                        "inventoryStrategy": "DISH_AS_INVENTORY_UNIT",
                        "itemType": "PHYSICAL_PRODUCT",
                        "inventoryItemId": "%s",
                        "inventoryQtyPerSale": 1.0000
                    }
                    """, categoryId, branchId, sku, itemId)))
            .andExpect(status().isCreated())
            .andReturn();
        UUID manualDishId = UUID.fromString(objectMapper.readTree(manualDishRes.getResponse().getContentAsString()).get("id").asText());

        configurationPublicApi.setOverride(
            SystemParameter.INVENTORY_STOCKOUT_POLICY, ParameterScope.TENANT, tenantId, null,
            "NOT_CONTROLLED", adminUserId, "Skip POS stock validation"
        );
        mockMvc.perform(post("/api/v1/pos/orders")
                .header("Authorization", authHeader)
                .contentType(MediaType.APPLICATION_JSON)
                .content(buildOrderJson(manualDishId, 2, "25.00")))
            .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("N3: la sucursal ajusta la política de la empresa y el producto gana a ambas (ADR-0045 §4.3)")
    void shouldResolveStockOutPolicyFromProductThenBranchThenCompany() throws Exception {
        UUID itemId = createMerchandiseWithoutStock();
        UUID inherits = createDirectDish(itemId, null);
        UUID alwaysAllowed = createDirectDish(itemId, true);
        UUID alwaysBlocked = createDirectDish(itemId, false);
        configurationPublicApi.setOverride(
            SystemParameter.INVENTORY_STOCKOUT_POLICY, ParameterScope.TENANT, tenantId, null,
            "WARN_ALLOW", adminUserId, "Company"
        );
        configurationPublicApi.setOverride(
            SystemParameter.INVENTORY_STOCKOUT_POLICY, ParameterScope.BRANCH, tenantId, branchId,
            "BLOCK", adminUserId, "Branch"
        );

        sell(inherits).andExpect(status().isConflict());
        sell(alwaysAllowed).andExpect(status().isCreated());

        configurationPublicApi.setOverride(
            SystemParameter.INVENTORY_STOCKOUT_POLICY, ParameterScope.BRANCH, tenantId, branchId,
            "NOT_CONTROLLED", adminUserId, "Branch"
        );
        sell(inherits).andExpect(status().isCreated());
        sell(alwaysBlocked).andExpect(status().isConflict());
    }

    @Test
    @DisplayName("N3: el ajuste del producto se consulta en el menú y se puede quitar para heredar (ADR-0045 §4.3)")
    void shouldReadAndRemoveTheProductStockOutAdjustment() throws Exception {
        UUID dishId = createDirectDish(createMerchandiseWithoutStock(), null);
        configurationPublicApi.setOverride(
            SystemParameter.INVENTORY_STOCKOUT_POLICY, ParameterScope.TENANT, tenantId, null,
            "WARN_ALLOW", adminUserId, "Company"
        );

        adjustProduct(dishId, "false");
        sell(dishId).andExpect(status().isConflict());
        mockMvc.perform(get("/api/v1/catalog/dishes").param("branchId", branchId.toString()).param("activeMenuOnly", "true").header("Authorization", authHeader))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.dishId == '" + dishId + "')].allowNegativeStockOverride").value(false));

        adjustProduct(dishId, "null");
        sell(dishId).andExpect(status().isCreated());
    }

    @Test
    @DisplayName("N3: el cupo de un producto de venta directa no supera lo que hay en el mostrador (ADR-0045 §4.2)")
    void shouldCapTheQuotaOfDirectProductsToTheCounter() throws Exception {
        configurationPublicApi.setOverride(
            SystemParameter.INVENTORY_STOCKOUT_POLICY, ParameterScope.TENANT, tenantId, null,
            "WARN_ALLOW", adminUserId, "El tope no depende de bloquear"
        );
        UUID soda = createDirectDish(createMerchandise(3), null);
        UUID soldOut = createDirectDish(createMerchandise(0), null);
        UUID prepared = createRecipeDish(createMerchandise(0));
        openSessionWithQuota(20, soda, soldOut, prepared);

        assertThat(quotaOf(soda)).isEqualTo(3);
        assertThat(quotaOf(soldOut)).isZero();
        assertThat(quotaOf(prepared)).isEqualTo(20);

        sell(soda, 4).andExpect(status().isConflict());
        sell(soda, 3).andExpect(status().isCreated());
    }

    @Test
    @DisplayName("N3: sin control de stock el cupo queda como se definió")
    void shouldKeepTheQuotaWhenStockIsNotControlled() throws Exception {
        configurationPublicApi.setOverride(
            SystemParameter.INVENTORY_STOCKOUT_POLICY, ParameterScope.TENANT, tenantId, null,
            "NOT_CONTROLLED", adminUserId, "Sin control"
        );
        UUID soda = createDirectDish(createMerchandise(3), null);
        openSessionWithQuota(20, soda);

        assertThat(quotaOf(soda)).isEqualTo(20);
        sell(soda, 4).andExpect(status().isCreated());
    }

    @Test
    @DisplayName("N3: una venta hecha sin conexión se registra aunque el mostrador ya no alcance")
    void shouldAcceptOfflineSalesBeyondTheCounter() throws Exception {
        configurationPublicApi.setOverride(
            SystemParameter.INVENTORY_STOCKOUT_POLICY, ParameterScope.TENANT, tenantId, null,
            "WARN_ALLOW", adminUserId, "Vender sin conexión"
        );
        UUID soda = createDirectDish(createMerchandise(1), null);
        openSessionWithQuota(20, soda);

        mockMvc.perform(post("/api/v1/pos/orders/sync")
                .header("Authorization", authHeader)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"orders\":[" + buildOrderJson(soda, 2, "25.00") + "]}"))
            .andExpect(status().is2xxSuccessful());
    }

    private void openSessionWithQuota(int quota, UUID... dishIds) throws Exception {
        String items = Arrays.stream(dishIds)
            .map(dishId -> """
                {"dishId": "%s", "courseType": "MAIN", "suggestedQuota": %d, "sortOrder": 1,
                 "isMandatoryInPackage": false, "allowIndividualSale": true, "isUnlimited": false}
                """.formatted(dishId, quota))
            .collect(Collectors.joining(","));
        MvcResult menu = mockMvc.perform(post("/api/v1/catalog/menus")
                .header("Authorization", authHeader)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"branchId": "%s", "name": "Lista %s", "priceMode": "INDIVIDUAL_ITEMS", "isTemplate": true,
                     "defaultDaysOfWeek": [], "items": [%s], "comboIds": []}
                    """.formatted(branchId, UUID.randomUUID().toString().substring(0, 6), items)))
            .andExpect(status().isCreated())
            .andReturn();
        String menuId = objectMapper.readTree(menu.getResponse().getContentAsString()).get("id").asText();
        mockMvc.perform(post("/api/v1/finance/service-sessions/open")
                .header("Authorization", authHeader)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"branchId": "%s", "menuMode": "DAILY_MENU", "dailyMenuId": "%s", "menuIds": ["%s"]}
                    """.formatted(branchId, menuId, menuId)))
            .andExpect(status().isOk());
    }

    private int quotaOf(UUID dishId) {
        return dailyMenuPublicApi.getShiftMenu(shiftId).orElseThrow().items().stream()
            .filter(item -> item.dishId().equals(dishId))
            .findFirst().orElseThrow()
            .currentQuota();
    }

    private ResultActions sell(UUID dishId, int quantity) throws Exception {
        return mockMvc.perform(post("/api/v1/pos/orders")
            .header("Authorization", authHeader)
            .contentType(MediaType.APPLICATION_JSON)
            .content(buildOrderJson(dishId, quantity, "25.00")));
    }

    private UUID createRecipeDish(UUID ingredientId) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/catalog/dishes")
                .header("Authorization", authHeader)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"categoryId": "%s", "branchId": "%s", "code": "RC-%s", "name": "Plato con receta",
                     "salePrice": 25.00, "active": true, "inventoryStrategy": "RECIPE_BOM_STRICT",
                     "recipeItems": [{"inventoryItemId": "%s", "quantity": 1}]}
                    """.formatted(categoryId, branchId, UUID.randomUUID().toString().substring(0, 6), ingredientId)))
            .andExpect(status().isCreated())
            .andReturn();
        return UUID.fromString(objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asText());
    }

    private UUID createMerchandise(int stock) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/inventory/items")
                .header("Authorization", authHeader)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"branchId": "%s", "code": "SOD-%s", "name": "Gaseosa", "unit": "UNIT",
                     "itemNature": "MERCHANDISE", "baseUnitCost": 2, "currentStock": %d, "minStock": 0}
                    """.formatted(branchId, UUID.randomUUID().toString().substring(0, 6), stock)))
            .andExpect(status().isCreated())
            .andReturn();
        return UUID.fromString(objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asText());
    }

    private void adjustProduct(UUID dishId, String allowNegativeStock) throws Exception {
        mockMvc.perform(put("/api/v1/catalog/dishes/{id}/stockout-override", dishId)
                .header("Authorization", authHeader)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"allowNegativeStock\": " + allowNegativeStock + "}"))
            .andExpect(status().isOk());
    }

    private ResultActions sell(UUID dishId) throws Exception {
        return mockMvc.perform(post("/api/v1/pos/orders")
            .header("Authorization", authHeader)
            .contentType(MediaType.APPLICATION_JSON)
            .content(buildOrderJson(dishId, 1, "25.00")));
    }

    private UUID createMerchandiseWithoutStock() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/inventory/items")
                .header("Authorization", authHeader)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {"branchId": "%s", "code": "AGT-%s", "name": "Agua sin stock", "unit": "UNIT",
                     "itemNature": "MERCHANDISE", "baseUnitCost": 2, "currentStock": 0, "minStock": 0}
                    """, branchId, UUID.randomUUID().toString().substring(0, 6))))
            .andExpect(status().isCreated())
            .andReturn();
        return UUID.fromString(objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asText());
    }

    private UUID createDirectDish(UUID itemId, Boolean allowNegativeStockOverride) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/catalog/dishes")
                .header("Authorization", authHeader)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {"categoryId": "%s", "branchId": "%s", "code": "AG-%s", "name": "Agua %s", "salePrice": 25.00,
                     "active": true, "inventoryStrategy": "DISH_AS_INVENTORY_UNIT", "itemType": "PHYSICAL_PRODUCT",
                     "inventoryItemId": "%s", "inventoryQtyPerSale": 1, "allowNegativeStockOverride": %s}
                    """, categoryId, branchId, UUID.randomUUID().toString().substring(0, 6),
                    allowNegativeStockOverride, itemId, allowNegativeStockOverride)))
            .andExpect(status().isCreated())
            .andReturn();
        return UUID.fromString(objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asText());
    }

    private String buildOrderJson(UUID dishId, int qty, String unitPrice) {
        return String.format("""
            {
                "clientTransactionId": "%s",
                "branchId": "%s",
                "paymentMethod": "CASH",
                "items": [
                    { "dishId": "%s", "quantity": %d, "unitPrice": %s }
                ]
            }
            """, UUID.randomUUID(), branchId, dishId, qty, unitPrice);
    }
}
