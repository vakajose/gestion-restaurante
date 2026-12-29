package com.restaurant.app.modules.catalog;

import com.restaurant.app.core.common.domain.Branch;
import com.restaurant.app.core.common.domain.Tenant;
import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.core.common.repository.BranchRepository;
import com.restaurant.app.core.common.repository.TenantRepository;
import com.restaurant.app.core.security.TenantContext;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.catalog.api.BranchServiceSessionDto;
import com.restaurant.app.modules.catalog.api.CatalogPublicApi;
import com.restaurant.app.modules.catalog.api.ComboDto;
import com.restaurant.app.modules.catalog.api.ConfigureServiceSessionRequest;
import com.restaurant.app.modules.catalog.api.CreateComboItemRequest;
import com.restaurant.app.modules.catalog.api.CreateComboRequest;
import com.restaurant.app.modules.catalog.api.CreateDailyMenuItemRequest;
import com.restaurant.app.modules.catalog.api.CreateDailyMenuRequest;
import com.restaurant.app.modules.catalog.api.CreateModifierGroupRequest;
import com.restaurant.app.modules.catalog.api.CreateModifierRequest;
import com.restaurant.app.modules.catalog.api.DailyMenuDto;
import com.restaurant.app.modules.catalog.api.DailyMenuPublicApi;
import com.restaurant.app.modules.catalog.api.DishDto;
import com.restaurant.app.modules.catalog.api.DishPriceDto;
import com.restaurant.app.modules.inventory.api.StockBalanceDto;
import com.restaurant.app.modules.catalog.api.ModifierGroupDto;
import com.restaurant.app.modules.catalog.api.PriceMode;
import com.restaurant.app.modules.catalog.api.ShiftMenuDto;
import com.restaurant.app.modules.catalog.api.ShiftMenuItemDto;
import com.restaurant.app.modules.finance.api.CashShiftDto;
import com.restaurant.app.modules.finance.api.FinancePublicApi;
import com.restaurant.app.modules.finance.api.OpenShiftRequest;
import com.restaurant.app.modules.inventory.api.InventoryPublicApi;
import com.restaurant.app.modules.inventory.api.StockAdjustmentRequest;
import com.restaurant.app.modules.pos.api.CreateOrderItemRequest;
import com.restaurant.app.modules.pos.api.CreateOrderRequest;
import com.restaurant.app.modules.pos.api.OrderDto;
import com.restaurant.app.modules.pos.api.OrderItemSelectionRequest;
import com.restaurant.app.modules.pos.api.PosPublicApi;
import com.restaurant.app.modules.pos.api.SelectedModifierRequest;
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
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class DynamicComboCategoryAndFullMenuIntegrationTests {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private BranchRepository branchRepository;

    @Autowired
    private CatalogPublicApi catalogPublicApi;

    @Autowired
    private DailyMenuPublicApi dailyMenuPublicApi;

    @Autowired
    private FinancePublicApi financePublicApi;

    @Autowired
    private PosPublicApi posPublicApi;

    @Autowired
    private InventoryPublicApi inventoryPublicApi;

    private MockMvc mockMvc;
    private String authToken;
    private UUID tenantId;
    private UUID baseBranchId;
    private UUID adminUserId;

    @BeforeEach
    void setUp() throws Exception {
        this.mockMvc = MockMvcBuilders
            .webAppContextSetup(context)
            .apply(springSecurity())
            .build();

        Tenant tenant = tenantRepository.findByNitOrTaxId("12345678").orElseThrow();
        this.tenantId = tenant.getId();
        this.baseBranchId = branchRepository.findByTenantId(tenantId).getFirst().getId();

        String loginJson = """
            {
                "tenantIdentifier": "demo-restaurant",
                "login": "admin",
                "password": "admin123"
            }
            """;

        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(loginJson))
            .andExpect(status().isOk())
            .andReturn();

        JsonNode root = objectMapper.readTree(result.getResponse().getContentAsString());
        this.authToken = root.path("token").asText();
        this.adminUserId = UUID.fromString(root.path("user").path("id").asText());

        TenantContextHolder.set(new TenantContext(tenantId, baseBranchId, adminUserId, "admin", "ADMIN_TENANT"));
    }

    @AfterEach
    void tearDown() {
        TenantContextHolder.clear();
    }

    private void setTenantContext(UUID branchId) {
        TenantContextHolder.set(new TenantContext(tenantId, branchId, adminUserId, "admin", "ADMIN_TENANT"));
    }

    @Test
    @DisplayName("TASK-708 (a): Combo dinámico con CATEGORY (0..*) + modifierGroups, next-code unificado, validación en POS y deducción en Kardex")
    void testDynamicCategoryComboWithModifierGroupsAndPosValidation() throws Exception {
        Branch branch = branchRepository.save(new Branch(tenantId, "Sucursal Combo Cat " + UUID.randomUUID().toString().substring(0, 6), "America/La_Paz"));
        UUID branchId = branch.getId();
        TenantContextHolder.set(new TenantContext(tenantId, branchId, adminUserId, "admin", "ADMIN_TENANT"));

        // 1. Obtener categorías reales existentes (Hamburguesas, Bebidas, Acompañamientos) y sus platos
        List<DishPriceDto> catalogDishes = catalogPublicApi.getActiveMenuForBranch(tenantId, baseBranchId);
        DishPriceDto burger = catalogDishes.stream().filter(d -> d.name().contains("Hamburguesa")).findFirst().orElseThrow();
        DishPriceDto fries = catalogDishes.stream().filter(d -> d.name().contains("Papas")).findFirst().orElseThrow();
        DishPriceDto coke = catalogDishes.stream().filter(d -> d.name().contains("Coca Cola")).findFirst().orElseThrow();

        // Crear un segundo acompañamiento real en la misma categoría de Papas para poder elegir 2
        String sidePrefixRes = mockMvc.perform(get("/api/v1/catalog/dishes/next-code")
                .param("categoryId", fries.categoryId().toString())
                .header("Authorization", "Bearer " + authToken))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        JsonNode sideNextNode = objectMapper.readTree(sidePrefixRes);
        String sideCode = sideNextNode.get("nextCode").asText();
        String prefix = sideNextNode.get("prefix").asText();
        int seq = sideNextNode.get("suggestedSequence").asInt();

        String newSideJson = String.format("""
            {
                "categoryId": "%s",
                "branchId": "%s",
                "code": "%s",
                "name": "Aros de Cebolla",
                "description": "Aros crocantes",
                "salePrice": 18.00,
                "isActive": true
            }
            """, fries.categoryId(), branchId, sideCode);
        MvcResult sideRes = mockMvc.perform(post("/api/v1/catalog/dishes")
                .header("Authorization", "Bearer " + authToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(newSideJson))
            .andExpect(status().isCreated())
            .andReturn();
        DishDto onionRings = objectMapper.readValue(sideRes.getResponse().getContentAsString(), DishDto.class);

        // Verificar que GET /api/v1/catalog/combos/next-code comparte secuencia MAX+1 de Category
        mockMvc.perform(get("/api/v1/catalog/combos/next-code")
                .param("categoryId", fries.categoryId().toString())
                .header("Authorization", "Bearer " + authToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.prefix").value(prefix))
            .andExpect(jsonPath("$.suggestedSequence").value(seq + 1))
            .andExpect(jsonPath("$.nextCode").value(prefix + "-" + (seq + 1)));

        // 2. Crear grupo de modificadores con artículo de inventario para asociar al combo
        setTenantContext(branchId);
        StockBalanceDto ing = inventoryPublicApi.getBranchStockSummary(tenantId, branchId).getFirst();
        inventoryPublicApi.adjustStock(
            tenantId,
            branchId,
            new StockAdjustmentRequest(ing.inventoryItemId(), new BigDecimal("100.00"), new BigDecimal("10.00"), "Stock inicial combo cat"),
            adminUserId
        );
        // Asegurar stock para artículos de recetas del burger y papas en esta sucursal
        for (var dId : List.of(burger.dishId(), fries.dishId(), coke.dishId())) {
            catalogPublicApi.getRecipeByDishId(dId).ifPresent(recipe -> {
                for (var ri : recipe.items()) {
                    inventoryPublicApi.adjustStock(
                        tenantId,
                        branchId,
                        new StockAdjustmentRequest(ri.inventoryItemId(), new BigDecimal("100.00"), new BigDecimal("5.00"), "Stock receta combo"),
                        adminUserId
                    );
                }
            });
        }
        BigDecimal stockBeforeMod = inventoryPublicApi.getAvailableStock(tenantId, branchId, ing.inventoryItemId()).orElse(BigDecimal.ZERO);

        ModifierGroupDto comboModGroup = catalogPublicApi.createModifierGroup(tenantId, new CreateModifierGroupRequest(
            "Salsas de Combo",
            0,
            2,
            false,
            List.of(new CreateModifierRequest("Salsa Ahumada Extra", new BigDecimal("4.50"), ing.inventoryItemId(), new BigDecimal("0.2500"), 1))
        ));

        // 3. Validar rechazo si CATEGORY no envía categoryId o max < min
        CreateComboRequest missingCatCombo = new CreateComboRequest(
            branchId,
            burger.categoryId(),
            "CMB-ERR-1-" + UUID.randomUUID().toString().substring(0, 4),
            "Combo Inválido",
            null,
            new BigDecimal("45.00"),
            List.of(new CreateComboItemRequest("Bloque sin cat", "CHOICE", true, null, 1, 1, List.of(), "CATEGORY", null, null, 1, 2)),
            List.of()
        );
        mockMvc.perform(post("/api/v1/catalog/combos")
                .header("Authorization", "Bearer " + authToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(missingCatCombo)))
            .andExpect(status().isBadRequest());

        CreateComboRequest badRangeCombo = new CreateComboRequest(
            branchId,
            burger.categoryId(),
            "CMB-ERR-2-" + UUID.randomUUID().toString().substring(0, 4),
            "Combo Rango Inválido",
            null,
            new BigDecimal("45.00"),
            List.of(new CreateComboItemRequest("Bloque rango", "CHOICE", true, null, 1, 1, List.of(), "CATEGORY", null, fries.categoryId(), 3, 1)),
            List.of()
        );
        mockMvc.perform(post("/api/v1/catalog/combos")
                .header("Authorization", "Bearer " + authToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(badRangeCombo)))
            .andExpect(status().isBadRequest());

        // 4. Crear Combo Dinámico válido: FIXED (Burger) + CATEGORY (Guarnición 1..2) + CATEGORY opcional (Bebida 0..2) + modifierGroupIds
        String comboCode = "CMB-CAT-" + UUID.randomUUID().toString().substring(0, 6);
        CreateComboRequest validComboReq = new CreateComboRequest(
            branchId,
            burger.categoryId(),
            comboCode,
            "Combo Armable Categorías",
            "Burger fija + 1..2 guarniciones + 0..2 bebidas",
            new BigDecimal("55.00"),
            List.of(
                new CreateComboItemRequest("Burger Base", "FIXED", true, burger.dishId(), 1, 1, List.of(), "FIXED", null, null, 1, 1),
                new CreateComboItemRequest("Guarniciones", "CHOICE", true, null, 1, 2, List.of(), "CATEGORY", null, fries.categoryId(), 1, 2),
                new CreateComboItemRequest("Bebida Opcional", "CHOICE", false, null, 1, 3, List.of(), "CATEGORY", null, coke.categoryId(), 0, 2)
            ),
            List.of(comboModGroup.id())
        );

        MvcResult comboRes = mockMvc.perform(post("/api/v1/catalog/combos")
                .header("Authorization", "Bearer " + authToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(validComboReq)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.items[1].selectionSource").value("CATEGORY"))
            .andExpect(jsonPath("$.items[1].categoryId").value(fries.categoryId().toString()))
            .andExpect(jsonPath("$.items[1].categoryName").isNotEmpty())
            .andExpect(jsonPath("$.items[1].minSelections").value(1))
            .andExpect(jsonPath("$.items[1].maxSelections").value(2))
            .andExpect(jsonPath("$.items[2].minSelections").value(0))
            .andExpect(jsonPath("$.items[2].isRequired").value(false))
            .andExpect(jsonPath("$.modifierGroups.length()").value(1))
            .andExpect(jsonPath("$.modifierGroups[0].id").value(comboModGroup.id().toString()))
            .andReturn();

        ComboDto createdCombo = objectMapper.readValue(comboRes.getResponse().getContentAsString(), ComboDto.class);

        // Abrir turno (auto-crea sesión FULL_CATALOG)
        setTenantContext(branchId);
        CashShiftDto shift = financePublicApi.openShift(new OpenShiftRequest(branchId, new BigDecimal("100.00")));
        var mod = comboModGroup.modifiers().getFirst();

        // 5. Orden POS válida: 0 bebidas (opcional min=0!), 2 guarniciones (max=2) + 1 modificador del combo
        OrderDto validOrder = posPublicApi.placeOrder(new CreateOrderRequest(
            UUID.randomUUID(),
            branchId,
            shift.id(),
            "CASH",
            "Combo opcional bebida=0 con 2 guarniciones y salsa",
            List.of(new CreateOrderItemRequest(
                null,
                1,
                createdCombo.basePrice(),
                null,
                createdCombo.id(),
                List.of(),
                List.of(new SelectedModifierRequest(mod.id(), mod.name(), mod.additionalPrice(), mod.inventoryItemId(), mod.quantityConsumed())),
                null,
                List.of(
                    new OrderItemSelectionRequest("Guarniciones", fries.dishId(), 1, BigDecimal.ZERO),
                    new OrderItemSelectionRequest("Guarniciones", onionRings.id(), 1, new BigDecimal("3.00"))
                )
            ))
        ));

        // Precio: 55.00 + 4.50 (modificador) + 3.00 (ajuste guarnición) = 62.50
        assertThat(validOrder.totalAmount()).isEqualByComparingTo(new BigDecimal("62.50"));
        assertThat(validOrder.items().getFirst().modifiers()).hasSize(1);
        assertThat(validOrder.items().getFirst().selections()).hasSize(2);

        // Esperar deducción asíncrona del modificador del combo en Kardex
        BigDecimal stockAfterMod = stockBeforeMod;
        for (int i = 0; i < 30; i++) {
            stockAfterMod = inventoryPublicApi.getAvailableStock(tenantId, branchId, ing.inventoryItemId()).orElse(stockBeforeMod);
            if (stockAfterMod.compareTo(stockBeforeMod) < 0) {
                break;
            }
            Thread.sleep(100);
        }
        assertThat(stockAfterMod).isLessThan(stockBeforeMod);

        // 6. Orden POS inválida: viola minSelections=1 en Guarniciones (0 seleccionadas)
        assertThatThrownBy(() -> posPublicApi.placeOrder(new CreateOrderRequest(
            UUID.randomUUID(),
            branchId,
            shift.id(),
            "CASH",
            null,
            List.of(new CreateOrderItemRequest(
                null, 1, createdCombo.basePrice(), null, createdCombo.id(),
                List.of(), List.of(), null, List.of()
            ))
        ))).isInstanceOf(ValidationException.class)
          .hasMessageContaining("al menos 1");

        // 7. Orden POS inválida: viola maxSelections=2 en Guarniciones (3 seleccionadas)
        assertThatThrownBy(() -> posPublicApi.placeOrder(new CreateOrderRequest(
            UUID.randomUUID(),
            branchId,
            shift.id(),
            "CASH",
            null,
            List.of(new CreateOrderItemRequest(
                null, 1, createdCombo.basePrice(), null, createdCombo.id(),
                List.of(), List.of(), null,
                List.of(new OrderItemSelectionRequest("Guarniciones", fries.dishId(), 3, BigDecimal.ZERO))
            ))
        ))).isInstanceOf(ValidationException.class)
          .hasMessageContaining("como máximo 2");

        // 8. Orden POS inválida: plato de categoría incorrecta en bloque Guarniciones (ej. Coca Cola en lugar de Acompañamientos)
        assertThatThrownBy(() -> posPublicApi.placeOrder(new CreateOrderRequest(
            UUID.randomUUID(),
            branchId,
            shift.id(),
            "CASH",
            null,
            List.of(new CreateOrderItemRequest(
                null, 1, createdCombo.basePrice(), null, createdCombo.id(),
                List.of(), List.of(), null,
                List.of(new OrderItemSelectionRequest("Guarniciones", coke.dishId(), 1, BigDecimal.ZERO))
            ))
        ))).isInstanceOf(ValidationException.class)
          .hasMessageContaining("no pertenece a la categoría");
    }

    @Test
    @DisplayName("TASK-708 (b): Alta de plato/combo en sesión FULL_CATALOG proyecta automáticamente vs aislamiento estricto en DAILY_MENU")
    void testFullCatalogAutoProjectionVsSpecificDailyMenuIsolation() throws Exception {
        // Parte 1: Sucursal con sesión FULL_CATALOG abierta
        Branch fullBranch = branchRepository.save(new Branch(tenantId, "Sucursal Full " + UUID.randomUUID().toString().substring(0, 6), "America/La_Paz"));
        UUID fullBranchId = fullBranch.getId();
        TenantContextHolder.set(new TenantContext(tenantId, fullBranchId, adminUserId, "admin", "ADMIN_TENANT"));

        // Auto-asegurar Catálogo Completo y configurar sesión FULL_CATALOG
        DailyMenuDto cartaCompleta = dailyMenuPublicApi.ensureFullCatalogMenu(tenantId, fullBranchId);
        assertThat(cartaCompleta.isFullCatalog()).isTrue();
        assertThat(cartaCompleta.name()).isEqualTo("Catálogo Completo");

        // No se puede eliminar Carta Completa
        assertThatThrownBy(() -> dailyMenuPublicApi.deleteMenu(tenantId, cartaCompleta.id()))
            .isInstanceOf(BusinessRuleException.class);

        BranchServiceSessionDto fullSession = dailyMenuPublicApi.configureServiceSession(
            tenantId, adminUserId, new ConfigureServiceSessionRequest(fullBranchId, "FULL_CATALOG", null, null, null, null)
        );
        assertThat(fullSession.dailyMenuId()).isEqualTo(cartaCompleta.id());
        CashShiftDto fullShift = financePublicApi.openShift(new OpenShiftRequest(fullBranchId, new BigDecimal("100.00")));

        List<DishPriceDto> baseDishes = catalogPublicApi.getActiveMenuForBranch(tenantId, baseBranchId);
        UUID categoryId = baseDishes.getFirst().categoryId();

        // Crear un plato nuevo mientras FULL_CATALOG está abierto
        String newFullDishJson = String.format("""
            {
                "categoryId": "%s",
                "branchId": "%s",
                "code": "FULL-D-%s",
                "name": "Plato Recién Creado Full",
                "salePrice": 44.00,
                "isActive": true
            }
            """, categoryId, fullBranchId, UUID.randomUUID().toString().substring(0, 5));
        MvcResult fullDishRes = mockMvc.perform(post("/api/v1/catalog/dishes")
                .header("Authorization", "Bearer " + authToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(newFullDishJson))
            .andExpect(status().isCreated())
            .andReturn();
        DishDto createdFullDish = objectMapper.readValue(fullDishRes.getResponse().getContentAsString(), DishDto.class);

        // Crear un combo nuevo mientras FULL_CATALOG está abierto
        CreateComboRequest newFullComboReq = new CreateComboRequest(
            fullBranchId,
            categoryId,
            "FULL-C-" + UUID.randomUUID().toString().substring(0, 5),
            "Combo Recién Creado Full",
            null,
            new BigDecimal("49.00"),
            List.of(new CreateComboItemRequest("Plato", "FIXED", true, createdFullDish.id(), 1, 1, List.of()))
        );
        MvcResult fullComboRes = mockMvc.perform(post("/api/v1/catalog/combos")
                .header("Authorization", "Bearer " + authToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(newFullComboReq)))
            .andExpect(status().isCreated())
            .andReturn();
        ComboDto createdFullCombo = objectMapper.readValue(fullComboRes.getResponse().getContentAsString(), ComboDto.class);

        // Verificar proyección automática inmediata en ShiftMenu de FULL_CATALOG
        setTenantContext(fullBranchId);
        ShiftMenuDto fullShiftMenu = dailyMenuPublicApi.getShiftMenu(fullShift.id()).orElseThrow();
        assertThat(fullShiftMenu.items())
            .anySatisfy(i -> {
                assertThat(i.dishId()).isEqualTo(createdFullDish.id());
                assertThat(i.isUnlimited()).isTrue();
                assertThat(i.isSoldOut()).isFalse();
            });
        assertThat(fullShiftMenu.combos()).extracting(ComboDto::id).contains(createdFullCombo.id());

        // Parte 2: Sucursal con DAILY_MENU específico distinto (isFullCatalog = false) -> Aislamiento estricto!
        Branch menuBranch = branchRepository.save(new Branch(tenantId, "Sucursal Menu Esp " + UUID.randomUUID().toString().substring(0, 6), "America/La_Paz"));
        UUID menuBranchId = menuBranch.getId();
        TenantContextHolder.set(new TenantContext(tenantId, menuBranchId, adminUserId, "admin", "ADMIN_TENANT"));

        DishPriceDto includedDish = baseDishes.get(0);

        DailyMenuDto specificMenu = dailyMenuPublicApi.createMenu(tenantId, new CreateDailyMenuRequest(
            menuBranchId,
            "Menú Específico Cerrado",
            null,
            null,
            PriceMode.INDIVIDUAL_ITEMS,
            null,
            true,
            List.of(new CreateDailyMenuItemRequest(includedDish.dishId(), null, 15, new BigDecimal("29.00"), false, 1)),
            List.of(),
            null
        ));

        dailyMenuPublicApi.configureServiceSession(
            tenantId, adminUserId, new ConfigureServiceSessionRequest(menuBranchId, "DAILY_MENU", specificMenu.id(), null, null, null)
        );
        CashShiftDto specificShift = financePublicApi.openShift(new OpenShiftRequest(menuBranchId, new BigDecimal("100.00")));

        // Crear nuevo plato y nuevo combo en la misma categoría mientras la sesión DAILY_MENU está abierta
        String isolatedDishJson = String.format("""
            {
                "categoryId": "%s",
                "branchId": "%s",
                "code": "ESP-D-%s",
                "name": "Plato Fuera de Menú Específico",
                "salePrice": 50.00,
                "isActive": true
            }
            """, includedDish.categoryId(), menuBranchId, UUID.randomUUID().toString().substring(0, 5));
        MvcResult isoDishRes = mockMvc.perform(post("/api/v1/catalog/dishes")
                .header("Authorization", "Bearer " + authToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(isolatedDishJson))
            .andExpect(status().isCreated())
            .andReturn();
        DishDto isolatedDish = objectMapper.readValue(isoDishRes.getResponse().getContentAsString(), DishDto.class);

        CreateComboRequest isoComboReq = new CreateComboRequest(
            menuBranchId,
            includedDish.categoryId(),
            "ESP-C-" + UUID.randomUUID().toString().substring(0, 5),
            "Combo Fuera de Menú Específico",
            null,
            new BigDecimal("60.00"),
            List.of(new CreateComboItemRequest("Bloque Cat", "CHOICE", true, null, 1, 1, List.of(), "CATEGORY", null, includedDish.categoryId(), 1, 1))
        );
        MvcResult isoComboRes = mockMvc.perform(post("/api/v1/catalog/combos")
                .header("Authorization", "Bearer " + authToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(isoComboReq)))
            .andExpect(status().isCreated())
            .andReturn();
        ComboDto isolatedCombo = objectMapper.readValue(isoComboRes.getResponse().getContentAsString(), ComboDto.class);

        // Regla estricta: NO aparecen en ShiftMenu ni en getActiveMenuForBranch!
        setTenantContext(menuBranchId);
        ShiftMenuDto specificShiftMenu = dailyMenuPublicApi.getShiftMenu(specificShift.id()).orElseThrow();
        assertThat(specificShiftMenu.items()).extracting(ShiftMenuItemDto::dishId)
            .containsExactly(includedDish.dishId())
            .doesNotContain(isolatedDish.id());
        assertThat(specificShiftMenu.combos()).extracting(ComboDto::id).doesNotContain(isolatedCombo.id());
        assertThat(catalogPublicApi.getActiveMenuForBranch(tenantId, menuBranchId))
            .extracting(DishPriceDto::dishId)
            .containsExactly(includedDish.dishId())
            .doesNotContain(isolatedDish.id());

        // Tampoco se permite seleccionar el plato aislado dentro de un combo CATEGORY mientras rige DAILY_MENU
        assertThatThrownBy(() -> posPublicApi.placeOrder(new CreateOrderRequest(
            UUID.randomUUID(),
            menuBranchId,
            specificShift.id(),
            "CASH",
            null,
            List.of(new CreateOrderItemRequest(
                null,
                1,
                isolatedCombo.basePrice(),
                null,
                isolatedCombo.id(),
                List.of(),
                List.of(),
                specificMenu.id(),
                List.of(new OrderItemSelectionRequest("Bloque Cat", isolatedDish.id(), 1, BigDecimal.ZERO))
            ))
        ))).isInstanceOf(BusinessRuleException.class)
          .hasMessageContaining("menú activo");

        // Cuando el administrador lo añade explícitamente editando el menú específico, ahora sí aparece en POS
        dailyMenuPublicApi.updateMenu(tenantId, specificMenu.id(), new CreateDailyMenuRequest(
            menuBranchId,
            specificMenu.name(),
            specificMenu.description(),
            null,
            PriceMode.INDIVIDUAL_ITEMS,
            null,
            true,
            List.of(
                new CreateDailyMenuItemRequest(includedDish.dishId(), null, 15, new BigDecimal("29.00"), false, 1),
                new CreateDailyMenuItemRequest(isolatedDish.id(), null, 10, new BigDecimal("45.00"), false, 2)
            ),
            List.of(isolatedCombo.id()),
            null
        ));

        ShiftMenuDto updatedShiftMenu = dailyMenuPublicApi.getShiftMenu(specificShift.id()).orElseThrow();
        assertThat(updatedShiftMenu.items()).extracting(ShiftMenuItemDto::dishId)
            .containsExactlyInAnyOrder(includedDish.dishId(), isolatedDish.id());
        assertThat(updatedShiftMenu.combos()).extracting(ComboDto::id).contains(isolatedCombo.id());
    }

    @Test
    @DisplayName("TASK-710 (c): overridePrice por menú en ShiftMenuItem, unicidad defaultDayOfWeek (409), sugerencia hoy y /duplicate")
    void testMenuOverridePriceDefaultDayUniquenessSuggestionAndDuplicate() throws Exception {
        Branch branch = branchRepository.save(new Branch(tenantId, "Sucursal Menus 710 " + UUID.randomUUID().toString().substring(0, 6), "America/La_Paz"));
        Branch otherBranch = branchRepository.save(new Branch(tenantId, "Otra Sucursal 710 " + UUID.randomUUID().toString().substring(0, 6), "America/La_Paz"));
        UUID branchId = branch.getId();
        TenantContextHolder.set(new TenantContext(tenantId, branchId, adminUserId, "admin", "ADMIN_TENANT"));

        List<DishPriceDto> dishes = catalogPublicApi.getActiveMenuForBranch(tenantId, baseBranchId);
        DishPriceDto dish1 = dishes.get(0);
        DishPriceDto dish2 = dishes.get(1);
        ComboDto combo = catalogPublicApi.getActiveCombosForBranch(tenantId, baseBranchId).getFirst();

        DayOfWeek todayInLaPaz = LocalDate.now(ZoneId.of("America/La_Paz")).getDayOfWeek();
        String todayName = todayInLaPaz.name();

        // 1. Crear menú con courseType=null, overridePrice=19.75 y defaultDayOfWeek=hoy
        CreateDailyMenuRequest menuReq = new CreateDailyMenuRequest(
            branchId,
            "Menú Especial Hoy",
            "Precios promocionales del menú",
            todayName,
            PriceMode.INDIVIDUAL_ITEMS,
            null,
            true,
            List.of(
                new CreateDailyMenuItemRequest(dish1.dishId(), null, 20, new BigDecimal("19.75"), false, 1, true, false),
                new CreateDailyMenuItemRequest(dish2.dishId(), null, 0, null, false, 2, true, true)
            ),
            List.of(combo.id()),
            todayName
        );

        MvcResult createRes = mockMvc.perform(post("/api/v1/catalog/menus")
                .header("Authorization", "Bearer " + authToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(menuReq)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.defaultDayOfWeek").value(todayName))
            .andExpect(jsonPath("$.isDefaultForToday").value(true))
            .andExpect(jsonPath("$.items[0].overridePrice").value(19.75))
            .andExpect(jsonPath("$.items[0].courseType").doesNotExist())
            .andReturn();
        DailyMenuDto createdMenu = objectMapper.readValue(createRes.getResponse().getContentAsString(), DailyMenuDto.class);

        // 2. Validar unicidad de defaultDayOfWeek en la misma sucursal -> 409 Conflict
        CreateDailyMenuRequest duplicateDayReq = new CreateDailyMenuRequest(
            branchId,
            "Otro Menú Mismo Día",
            null,
            todayName,
            PriceMode.INDIVIDUAL_ITEMS,
            null,
            true,
            List.of(new CreateDailyMenuItemRequest(dish1.dishId(), null, 10, null, false, 1)),
            List.of(),
            todayName
        );
        mockMvc.perform(post("/api/v1/catalog/menus")
                .header("Authorization", "Bearer " + authToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(duplicateDayReq)))
            .andExpect(status().isConflict());

        // En otra sucursal distinta sí se permite el mismo defaultDayOfWeek
        DailyMenuDto otherBranchMenu = dailyMenuPublicApi.createMenu(tenantId, new CreateDailyMenuRequest(
            otherBranch.getId(),
            "Menú Hoy Otra Sucursal",
            null,
            todayName,
            PriceMode.INDIVIDUAL_ITEMS,
            null,
            true,
            List.of(new CreateDailyMenuItemRequest(dish1.dishId(), null, 10, null, false, 1)),
            List.of(),
            todayName
        ));
        assertThat(otherBranchMenu.defaultDayOfWeek()).isEqualTo(todayName);

        // 3. Consultar sugerencia de menú por defecto del día actual en endpoint REST
        mockMvc.perform(get("/api/v1/catalog/menus/suggested")
                .param("branchId", branchId.toString())
                .header("Authorization", "Bearer " + authToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.branchId").value(branchId.toString()))
            .andExpect(jsonPath("$.branchTimezone").value("America/La_Paz"))
            .andExpect(jsonPath("$.dayOfWeek").value(todayName))
            .andExpect(jsonPath("$.hasDefaultForToday").value(true))
            .andExpect(jsonPath("$.suggestedMenu.id").value(createdMenu.id().toString()))
            .andExpect(jsonPath("$.fallbackFullCatalogMenu.isFullCatalog").value(true));

        // 4. Duplicar plantilla vía POST /api/v1/catalog/menus/{id}/duplicate (copia ítems, cupos, overridePrice, combos y limpia defaultDayOfWeek)
        MvcResult dupRes = mockMvc.perform(post("/api/v1/catalog/menus/{id}/duplicate", createdMenu.id())
                .header("Authorization", "Bearer " + authToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"newName\": \"Menú Especial Duplicado\"}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.name").value("Menú Especial Duplicado"))
            .andExpect(jsonPath("$.isFullCatalog").value(false))
            .andExpect(jsonPath("$.defaultDayOfWeek").doesNotExist())
            .andExpect(jsonPath("$.items.length()").value(2))
            .andExpect(jsonPath("$.items[0].suggestedQuota").value(20))
            .andExpect(jsonPath("$.items[0].overridePrice").value(19.75))
            .andExpect(jsonPath("$.comboIds[0]").value(combo.id().toString()))
            .andReturn();
        DailyMenuDto duplicated = objectMapper.readValue(dupRes.getResponse().getContentAsString(), DailyMenuDto.class);
        assertThat(duplicated.id()).isNotEqualTo(createdMenu.id());

        // 5. Verificar que overridePrice se materializa en ShiftMenuItem.effectivePrice y en getActiveMenuForBranch al abrir jornada/turno
        setTenantContext(branchId);
        dailyMenuPublicApi.configureServiceSession(
            tenantId, adminUserId, new ConfigureServiceSessionRequest(branchId, "DAILY_MENU", createdMenu.id(), null, null, null)
        );
        CashShiftDto shift = financePublicApi.openShift(new OpenShiftRequest(branchId, new BigDecimal("100.00")));
        ShiftMenuDto shiftMenu = dailyMenuPublicApi.getShiftMenu(shift.id()).orElseThrow();
        ShiftMenuItemDto itemWithOverride = shiftMenu.items().stream()
            .filter(i -> i.dishId().equals(dish1.dishId()))
            .findFirst()
            .orElseThrow();
        assertThat(itemWithOverride.effectivePrice()).isEqualByComparingTo(new BigDecimal("19.75"));

        DishPriceDto activeDish1 = catalogPublicApi.getActiveMenuForBranch(tenantId, branchId).stream()
            .filter(d -> d.dishId().equals(dish1.dishId()))
            .findFirst()
            .orElseThrow();
        assertThat(activeDish1.effectivePrice()).isEqualByComparingTo(new BigDecimal("19.75"));
        assertThat(activeDish1.hasOverride()).isTrue();

        // 6. Al desactivar el menú original, el día queda libre para asignarse a otro menú (ej. el duplicado)
        mockMvc.perform(delete("/api/v1/catalog/menus/{id}", createdMenu.id())
                .header("Authorization", "Bearer " + authToken))
            .andExpect(status().isNoContent());

        CreateDailyMenuRequest reassignDayReq = new CreateDailyMenuRequest(
            branchId,
            "Menú Especial Duplicado",
            null,
            todayName,
            PriceMode.INDIVIDUAL_ITEMS,
            null,
            true,
            List.of(new CreateDailyMenuItemRequest(dish1.dishId(), null, 20, new BigDecimal("19.75"), false, 1)),
            List.of(),
            todayName
        );
        mockMvc.perform(put("/api/v1/catalog/menus/{id}", duplicated.id())
                .header("Authorization", "Bearer " + authToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(reassignDayReq)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.defaultDayOfWeek").value(todayName));
    }

    @Test
    @DisplayName("BUG-902: ensureFullCatalogMenu y findMenus no deben duplicar 'Carta Completa'")
    void shouldNeverDuplicateFullCatalogMenuAcrossTenantAndBranchCalls() {
        dailyMenuPublicApi.ensureFullCatalogMenu(tenantId, null);
        dailyMenuPublicApi.ensureFullCatalogMenu(tenantId, baseBranchId);
        dailyMenuPublicApi.ensureFullCatalogMenu(tenantId, baseBranchId);

        List<DailyMenuDto> menusForBranch = dailyMenuPublicApi.findMenus(tenantId, baseBranchId, null);
        long fullCount = menusForBranch.stream().filter(DailyMenuDto::isFullCatalog).count();
        assertThat(fullCount).isEqualTo(1);
    }

    @Test
    @DisplayName("Concurrency: llamadas paralelas a findMenus, suggested-today y ensureFullCatalogMenu no deben fallar ni duplicar")
    void shouldHandleConcurrentFullCatalogInitializationWithoutDuplicateOrTxAbort() throws Exception {
        Branch concurrentBranch = branchRepository.save(
            new Branch(tenantId, "Sucursal Concurrent " + UUID.randomUUID().toString().substring(0, 6), "America/La_Paz")
        );
        UUID concurrentBranchId = concurrentBranch.getId();

        int workers = 6;
        CountDownLatch ready = new CountDownLatch(workers);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<UUID>> futures;

        try (ExecutorService pool = Executors.newFixedThreadPool(workers)) {
            futures = new java.util.ArrayList<>(workers);
            for (int i = 0; i < workers; i++) {
                final int workerIndex = i;
                futures.add(pool.submit(() -> {
                    TenantContextHolder.set(new TenantContext(tenantId, concurrentBranchId, adminUserId, "admin", "ADMIN_TENANT"));
                    ready.countDown();
                    if (!start.await(5, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("Timeout esperando barrera de concurrencia");
                    }
                    try {
                        if (workerIndex % 3 == 0) {
                            return dailyMenuPublicApi.findMenus(tenantId, concurrentBranchId, null).stream()
                                .filter(DailyMenuDto::isFullCatalog)
                                .map(DailyMenuDto::id)
                                .findFirst()
                                .orElseThrow();
                        }
                        if (workerIndex % 3 == 1) {
                            return dailyMenuPublicApi.getSuggestedMenuForToday(tenantId, concurrentBranchId)
                                .fallbackFullCatalogMenu()
                                .id();
                        }
                        return dailyMenuPublicApi.ensureFullCatalogMenu(tenantId, concurrentBranchId).id();
                    } finally {
                        TenantContextHolder.clear();
                    }
                }));
            }

            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();

            Set<UUID> returnedIds = new java.util.HashSet<>();
            for (Future<UUID> f : futures) {
                returnedIds.add(f.get(15, TimeUnit.SECONDS));
            }
            assertThat(returnedIds).hasSize(1);
        }

        List<DailyMenuDto> menus = dailyMenuPublicApi.findMenus(tenantId, concurrentBranchId, null);
        assertThat(menus.stream().filter(DailyMenuDto::isFullCatalog).collect(Collectors.toList())).hasSize(1);
    }
}
