package com.restaurant.app.modules.catalog;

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
import com.restaurant.app.modules.catalog.api.CatalogPublicApi;
import com.restaurant.app.modules.catalog.api.CreateCategoryRequest;
import com.restaurant.app.modules.catalog.api.CreateDishRequest;
import com.restaurant.app.modules.catalog.api.CreateModifierGroupRequest;
import com.restaurant.app.modules.catalog.api.CreateModifierRequest;
import com.restaurant.app.modules.catalog.api.DishDto;
import com.restaurant.app.modules.catalog.api.DishRecipeItemRequest;
import com.restaurant.app.modules.catalog.api.InventoryStrategy;
import com.restaurant.app.modules.catalog.api.ModifierGroupDto;
import com.restaurant.app.modules.catalog.api.CatalogItemType;
import com.restaurant.app.modules.finance.api.FinancePublicApi;
import com.restaurant.app.modules.finance.api.OpenShiftRequest;
import com.restaurant.app.modules.inventory.api.InventoryPublicApi;
import com.restaurant.app.modules.inventory.api.KardexMovementDto;
import com.restaurant.app.modules.inventory.api.StockBalanceDto;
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
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class DirectSellableAndBomInventoryIntegrationTest {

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
    private CatalogPublicApi catalogPublicApi;

    @Autowired
    private InventoryPublicApi inventoryPublicApi;

    @Autowired
    private FinancePublicApi financePublicApi;

    private MockMvc mockMvc;
    private String authHeader;
    private UUID tenantId;
    private UUID branchId;
    private UUID adminUserId;
    private UUID categoryId;

    @BeforeEach
    void setUp() throws Exception {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();

        String suffix = UUID.randomUUID().toString().substring(0, 6);
        Tenant tenant = tenantRepository.save(new Tenant("Gym Direct BOM " + suffix, "NIT-DBOM-" + suffix));
        this.tenantId = tenant.getId();
        Branch branch = branchRepository.save(new Branch(tenantId, "Sede Central", "America/La_Paz"));
        this.branchId = branch.getId();

        AppUser admin = userRepository.save(new AppUser(
            tenantId, branchId, "admin_dbom_" + suffix, "admin_dbom_" + suffix + "@test.local",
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

        financePublicApi.openShift(new OpenShiftRequest(branchId, new BigDecimal("100.00")));

        MvcResult catRes = mockMvc.perform(post("/api/v1/catalog/categories")
                .header("Authorization", authHeader)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "name": "Bebidas Gym",
                        "icon": "🥤",
                        "sortOrder": 1,
                        "codePrefix": "BEB"
                    }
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
    @DisplayName("N3: Vendible DIRECT_UNIT 1-clic (1:1) y Pack x 6 comparten el mismo InventoryItem y descuentan con inventory_item_id")
    void shouldDeductUnifiedInventoryItemForSingleUnitAndMultipackSellables() throws Exception {
        String code = "AGUA-" + UUID.randomUUID().toString().substring(0, 5).toUpperCase();

        // 1. Crear vendible directo 1-clic (syncToInventory=true -> crea InventoryItem y enlaza 1:1)
        MvcResult unitRes = mockMvc.perform(post("/api/v1/catalog/dishes")
                .header("Authorization", authHeader)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "categoryId": "%s",
                        "branchId": "%s",
                        "code": "%s",
                        "name": "Agua Mineral 500ml",
                        "salePrice": 10.00,
                        "isActive": true,
                        "inventoryStrategy": "DISH_AS_INVENTORY_UNIT",
                        "itemType": "PHYSICAL_PRODUCT",
                        "syncToInventory": true,
                        "inventoryUnit": "UNIT",
                        "initialStock": 20.0000,
                        "minStock": 5.0000,
                        "baseUnitCost": 4.0000
                    }
                    """, categoryId, branchId, code)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.inventoryItemId").isNotEmpty())
            .andExpect(jsonPath("$.inventoryQtyPerSale").value(1.0))
            .andReturn();

        JsonNode unitJson = objectMapper.readTree(unitRes.getResponse().getContentAsString());
        UUID unitDishId = UUID.fromString(unitJson.get("id").asText());
        UUID sharedItemId = UUID.fromString(unitJson.get("inventoryItemId").asText());

        // 2. Crear segundo vendible ("Pack x 6 Agua") enlazado al MISMO InventoryItem con multiplicador = 6
        String packCode = "PACK-" + UUID.randomUUID().toString().substring(0, 5).toUpperCase();
        MvcResult packRes = mockMvc.perform(post("/api/v1/catalog/dishes")
                .header("Authorization", authHeader)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "categoryId": "%s",
                        "branchId": "%s",
                        "code": "%s",
                        "name": "Pack x 6 Agua Mineral",
                        "salePrice": 54.00,
                        "isActive": true,
                        "inventoryStrategy": "DISH_AS_INVENTORY_UNIT",
                        "itemType": "PHYSICAL_PRODUCT",
                        "inventoryItemId": "%s",
                        "inventoryQtyPerSale": 6.0000
                    }
                    """, categoryId, branchId, packCode, sharedItemId)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.inventoryItemId").value(sharedItemId.toString()))
            .andExpect(jsonPath("$.inventoryQtyPerSale").value(6.0))
            .andReturn();
        UUID packDishId = UUID.fromString(objectMapper.readTree(packRes.getResponse().getContentAsString()).get("id").asText());

        // 3. Vender 2 unidades sueltas + 1 pack x 6 => total descontado = 2 + 6 = 8 unidades base (20 -> 12)
        String orderBody = String.format("""
            {
                "clientTransactionId": "%s",
                "branchId": "%s",
                "paymentMethod": "CASH",
                "items": [
                    { "dishId": "%s", "quantity": 2, "unitPrice": 10.00 },
                    { "dishId": "%s", "quantity": 1, "unitPrice": 54.00 }
                ]
            }
            """, UUID.randomUUID(), branchId, unitDishId, packDishId);

        mockMvc.perform(post("/api/v1/pos/orders")
                .header("Authorization", authHeader)
                .contentType(MediaType.APPLICATION_JSON)
                .content(orderBody))
            .andExpect(status().isCreated());

        // Esperar listener asíncrono
        BigDecimal finalQty = new BigDecimal("20.0000");
        for (int i = 0; i < 40; i++) {
            List<StockBalanceDto> stock = inventoryPublicApi.getBranchStockSummary(tenantId, branchId);
            finalQty = stock.stream()
                .filter(s -> sharedItemId.equals(s.inventoryItemId()))
                .map(StockBalanceDto::currentQuantity)
                .findFirst()
                .orElse(finalQty);
            if (finalQty.compareTo(new BigDecimal("12.0000")) == 0) {
                break;
            }
            Thread.sleep(100);
        }

        assertThat(finalQty).isEqualByComparingTo(new BigDecimal("12.0000"));
        List<KardexMovementDto> movements = inventoryPublicApi.getKardexMovements(tenantId, branchId, sharedItemId);
        assertThat(movements).allMatch(m -> sharedItemId.equals(m.inventoryItemId()));
        assertThat(movements).anyMatch(m -> "SALE_OUT".equals(m.movementType()));
    }

    @Test
    @DisplayName("N3: Receta BOM y Modificadores usan inventoryItemId directo y descuentan ambos en POS; /catalog/ingredients retorna 404/405")
    void shouldDeductBomAndModifierItemsDirectlyAndRejectLegacyIngredientsEndpoints() throws Exception {
        // 1. Verificar eliminación cero-legacy de /api/v1/catalog/ingredients
        mockMvc.perform(get("/api/v1/catalog/ingredients")
                .header("Authorization", authHeader))
            .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/v1/catalog/ingredients")
                .header("Authorization", authHeader)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    { "name": "Legacy", "unitOfMeasure": "KG" }
                    """))
            .andExpect(status().is(org.hamcrest.Matchers.anyOf(
                org.hamcrest.Matchers.is(404), org.hamcrest.Matchers.is(405)
            )));

        // 2. Crear 2 artículos en el Maestro Único (Proteína base + Scoop extra)
        UUID wheyId = createStockItem("WHEY-" + UUID.randomUUID().toString().substring(0, 4).toUpperCase(),
            "Proteína Whey Base", "GRAM", new BigDecimal("500.0000"), new BigDecimal("0.4000"));
        UUID bananaId = createStockItem("BAN-" + UUID.randomUUID().toString().substring(0, 4).toUpperCase(),
            "Banana Congelada", "UNIT", new BigDecimal("50.0000"), new BigDecimal("1.5000"));

        // 3. Crear grupo de modificador vinculado a bananaId
        ModifierGroupDto modGroup = catalogPublicApi.createModifierGroup(tenantId, new CreateModifierGroupRequest(
            "Frutas Extra", 0, 2, false,
            List.of(new CreateModifierRequest("Extra Banana", new BigDecimal("5.00"), bananaId, new BigDecimal("1.0000"), 1))
        ));
        UUID modId = modGroup.modifiers().getFirst().id();

        // 4. Crear vendible BOM con receta (30g de Whey) y asociar modificador
        MvcResult dishRes = mockMvc.perform(post("/api/v1/catalog/dishes")
                .header("Authorization", authHeader)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "categoryId": "%s",
                        "branchId": "%s",
                        "code": "SHAKE-%s",
                        "name": "Batido Proteico",
                        "salePrice": 28.00,
                        "isActive": true,
                        "inventoryStrategy": "RECIPE_BOM_STRICT",
                        "itemType": "PHYSICAL_PRODUCT",
                        "recipeItems": [
                            { "inventoryItemId": "%s", "quantity": 30.0000 }
                        ]
                    }
                    """, categoryId, branchId, UUID.randomUUID().toString().substring(0, 4).toUpperCase(), wheyId)))
            .andExpect(status().isCreated())
            .andReturn();
        UUID shakeDishId = UUID.fromString(objectMapper.readTree(dishRes.getResponse().getContentAsString()).get("id").asText());

        // Verificar contrato GET /recipe con campos unificados
        mockMvc.perform(get("/api/v1/catalog/dishes/{id}/recipe", shakeDishId)
                .header("Authorization", authHeader))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[0].inventoryItemId").value(wheyId.toString()))
            .andExpect(jsonPath("$.items[0].itemName").value("Proteína Whey Base"))
            .andExpect(jsonPath("$.items[0].unitOfMeasure").value("GRAM"))
            .andExpect(jsonPath("$.items[0].quantity").value(30.0));

        // 5. Vender 2 batidos con Extra Banana => -60g Whey y -2 Banana
        String orderBody = String.format("""
            {
                "clientTransactionId": "%s",
                "branchId": "%s",
                "paymentMethod": "CASH",
                "items": [
                    {
                        "dishId": "%s",
                        "quantity": 2,
                        "unitPrice": 28.00,
                        "selectedModifiers": [
                            {
                                "modifierId": "%s",
                                "name": "Extra Banana",
                                "additionalPrice": 5.00,
                                "inventoryItemId": "%s",
                                "quantityConsumed": 1.0000
                            }
                        ]
                    }
                ]
            }
            """, UUID.randomUUID(), branchId, shakeDishId, modId, bananaId);

        mockMvc.perform(post("/api/v1/pos/orders")
                .header("Authorization", authHeader)
                .contentType(MediaType.APPLICATION_JSON)
                .content(orderBody))
            .andExpect(status().isCreated());

        BigDecimal wheyAfter = new BigDecimal("500.0000");
        BigDecimal bananaAfter = new BigDecimal("50.0000");
        for (int i = 0; i < 40; i++) {
            wheyAfter = inventoryPublicApi.getAvailableStock(tenantId, branchId, wheyId).orElse(wheyAfter);
            bananaAfter = inventoryPublicApi.getAvailableStock(tenantId, branchId, bananaId).orElse(bananaAfter);
            if (wheyAfter.compareTo(new BigDecimal("440.0000")) == 0
                && bananaAfter.compareTo(new BigDecimal("48.0000")) == 0) {
                break;
            }
            Thread.sleep(100);
        }

        assertThat(wheyAfter).isEqualByComparingTo(new BigDecimal("440.0000"));
        assertThat(bananaAfter).isEqualByComparingTo(new BigDecimal("48.0000"));
    }

    private UUID createStockItem(String code, String name, String unit, BigDecimal initialStock, BigDecimal unitCost) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/inventory/items")
                .header("Authorization", authHeader)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "branchId": "%s",
                        "code": "%s",
                        "name": "%s",
                        "unit": "%s",
                        "itemNature": "RAW_MATERIAL",
                        "baseUnitCost": %s,
                        "currentStock": %s,
                        "minStock": 1.0000
                    }
                    """, branchId, code, name, unit, unitCost.toPlainString(), initialStock.toPlainString())))
            .andExpect(status().isCreated())
            .andReturn();
        return UUID.fromString(objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asText());
    }
}
