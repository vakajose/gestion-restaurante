package com.restaurant.app.modules.catalog;

import com.restaurant.app.modules.inventory.internal.warehouse.application.WarehouseService;
import com.restaurant.app.modules.inventory.internal.warehouse.domain.WarehouseType;
import com.restaurant.app.modules.inventory.internal.countercount.application.CounterCountService;
import com.restaurant.app.support.CounterCounting;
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
import com.restaurant.app.modules.catalog.api.CourseType;
import com.restaurant.app.modules.catalog.api.CreateComboItemOptionRequest;
import com.restaurant.app.modules.catalog.api.CreateComboItemRequest;
import com.restaurant.app.modules.catalog.api.CreateComboRequest;
import com.restaurant.app.modules.catalog.api.CreateDailyMenuItemRequest;
import com.restaurant.app.modules.catalog.api.CreateDailyMenuRequest;
import com.restaurant.app.modules.catalog.api.CreateModifierGroupRequest;
import com.restaurant.app.modules.catalog.api.CreateModifierRequest;
import com.restaurant.app.modules.catalog.api.DailyMenuDto;
import com.restaurant.app.modules.catalog.api.DailyMenuPublicApi;
import com.restaurant.app.modules.catalog.api.DishPriceDto;
import com.restaurant.app.modules.catalog.api.ModifierGroupDto;
import com.restaurant.app.modules.catalog.api.PriceMode;
import com.restaurant.app.modules.catalog.api.SalesListRuleDto;
import com.restaurant.app.modules.catalog.api.SalesListSelectionMode;
import com.restaurant.app.modules.catalog.api.ShiftMenuDto;
import com.restaurant.app.modules.catalog.api.ShiftMenuItemDto;
import com.restaurant.app.modules.configuration.api.ConfigurationPublicApi;
import com.restaurant.app.modules.configuration.api.ParameterScope;
import com.restaurant.app.modules.configuration.api.SystemParameter;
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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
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

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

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
class DailyMenuAndServiceSessionIntegrationTests {

    @Autowired
    private WarehouseService warehouses;

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private BranchRepository branchRepository;

    @Autowired
    private DailyMenuPublicApi dailyMenuPublicApi;

    @Autowired
    private CatalogPublicApi catalogPublicApi;

    @Autowired
    private FinancePublicApi financePublicApi;

    @Autowired
    private PosPublicApi posPublicApi;

    @Autowired
    private InventoryPublicApi inventoryPublicApi;

    @Autowired
    private ConfigurationPublicApi configurationPublicApi;

    @Autowired
    private CounterCountService counterCounts;

    private MockMvc mockMvc;
    private String authToken;
    private UUID tenantId;
    private UUID baseBranchId;
    private UUID isolatedBranchId;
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

        Branch isolated = branchRepository.save(new Branch(tenantId, "Sucursal Jornada " + UUID.randomUUID().toString().substring(0, 8), "America/La_Paz"));
        this.isolatedBranchId = isolated.getId();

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

        TenantContextHolder.set(new TenantContext(tenantId, isolatedBranchId, adminUserId, "admin", "ADMIN_TENANT"));
    }

    @AfterEach
    void tearDown() {
        TenantContextHolder.clear();
    }

    @Test
    @DisplayName("TASK-634: Jornada de Sucursal bloquea si auto_open=false, auto-abre FULL_CATALOG si auto_open=true, y comparte pool entre 2 cajeros")
    void testBranchServiceSessionLifecycleAndSharedQuotaPool() {
        // 1. Con auto_open=false y sin sesión configurada -> bloquea apertura de caja
        configurationPublicApi.setOverride(
            SystemParameter.FINANCE_AUTO_OPEN_FULL_CATALOG_SESSION,
            ParameterScope.BRANCH,
            tenantId,
            isolatedBranchId,
            "false",
            adminUserId,
            "Test bloqueo sin sesión"
        );

        assertThatThrownBy(() -> financePublicApi.openShift(new OpenShiftRequest(isolatedBranchId, new BigDecimal("100.00"))))
            .isInstanceOf(BusinessRuleException.class)
            .hasMessageContaining("no ha configurado la jornada");

        // 2. En otra sucursal sin sesión con auto_open=true (default) -> crea sesión FULL_CATALOG automáticamente
        Branch autoBranch = branchRepository.save(new Branch(tenantId, "Sucursal Auto Full", "America/La_Paz"));
        CashShiftDto autoShift = financePublicApi.openShift(new OpenShiftRequest(autoBranch.getId(), new BigDecimal("50.00")));
        assertThat(autoShift.serviceSessionId()).isNotNull();
        BranchServiceSessionDto autoSession = dailyMenuPublicApi.getActiveServiceSession(tenantId, autoBranch.getId()).orElseThrow();
        assertThat(autoSession.menuMode()).isEqualTo("FULL_CATALOG");
        assertThat(autoSession.status()).isEqualTo("ACTIVE");

        // 3. Configurar modo INDIVIDUAL_PER_CASHIER + Jornada DAILY_MENU con 1 plato limitado (cupo=5) y 1 ilimitado
        configurationPublicApi.setOverride(
            SystemParameter.FINANCE_SHIFT_CONCURRENCY_MODE,
            ParameterScope.BRANCH,
            tenantId,
            isolatedBranchId,
            "INDIVIDUAL_PER_CASHIER",
            adminUserId,
            "Dos cajeros simultáneos"
        );

        List<DishPriceDto> dishes = catalogPublicApi.getActiveMenuForBranch(tenantId, isolatedBranchId);
        assertThat(dishes.size()).isGreaterThanOrEqualTo(2);
        UUID limitedDishId = dishes.get(0).dishId();
        UUID unlimitedDishId = dishes.get(1).dishId();

        DailyMenuDto menu = dailyMenuPublicApi.createMenu(tenantId, new CreateDailyMenuRequest(
            isolatedBranchId,
            "Almuerzo Compartido",
            "Pool único por sucursal",
            "WEDNESDAY",
            PriceMode.INDIVIDUAL_ITEMS,
            null,
            true,
            List.of(
                new CreateDailyMenuItemRequest(limitedDishId, CourseType.MAIN, 5, null, false, 1, true, false),
                new CreateDailyMenuItemRequest(unlimitedDishId, CourseType.BEVERAGE, 0, null, false, 2, true, true)
            ),
            List.of()
        ));

        BranchServiceSessionDto configuredSession = dailyMenuPublicApi.configureServiceSession(
            tenantId,
            adminUserId,
            new ConfigureServiceSessionRequest(
                isolatedBranchId,
                "DAILY_MENU",
                menu.id(),
                null,
                null,
                "Jornada preparada por admin"
            )
        );
        assertThat(configuredSession.status()).isEqualTo("CONFIGURED");

        // 4. Cajero 1 y Cajero 2 abren turno -> ambos quedan vinculados a la MISMA jornada
        warehouses.create(tenantId, isolatedBranchId, "Mostrador 2", WarehouseType.COUNTER);
        UUID cashier1 = UUID.randomUUID();
        TenantContextHolder.set(new TenantContext(tenantId, isolatedBranchId, cashier1, "cajero1", "CASHIER"));
        CashShiftDto shift1 = financePublicApi.openShift(new OpenShiftRequest(isolatedBranchId, new BigDecimal("100.00")));

        UUID cashier2 = UUID.randomUUID();
        TenantContextHolder.set(new TenantContext(tenantId, isolatedBranchId, cashier2, "cajero2", "CASHIER"));
        CashShiftDto shift2 = financePublicApi.openShift(new OpenShiftRequest(isolatedBranchId, new BigDecimal("100.00")));

        assertThat(shift1.serviceSessionId()).isEqualTo(configuredSession.id());
        assertThat(shift2.serviceSessionId()).isEqualTo(configuredSession.id());

        // Cajero 1 vende 3 raciones del limitado y 12 del ilimitado
        TenantContextHolder.set(new TenantContext(tenantId, isolatedBranchId, cashier1, "cajero1", "CASHIER"));
        posPublicApi.placeOrder(new CreateOrderRequest(
            UUID.randomUUID(),
            isolatedBranchId,
            shift1.id(),
            "CASH",
            "Venta cajero 1",
            List.of(
                new CreateOrderItemRequest(limitedDishId, 3, new BigDecimal("25.00"), null),
                new CreateOrderItemRequest(unlimitedDishId, 12, new BigDecimal("10.00"), null)
            )
        ));

        // Cajero 2 ve cupo restante = 2 en el limitado, e ilimitado nunca se agota
        TenantContextHolder.set(new TenantContext(tenantId, isolatedBranchId, cashier2, "cajero2", "CASHIER"));
        ShiftMenuDto menuForCashier2 = dailyMenuPublicApi.getShiftMenu(shift2.id()).orElseThrow();
        ShiftMenuItemDto limitedItemAfterC1 = menuForCashier2.items().stream()
            .filter(i -> i.dishId().equals(limitedDishId))
            .findFirst()
            .orElseThrow();
        ShiftMenuItemDto unlimitedItemAfterC1 = menuForCashier2.items().stream()
            .filter(i -> i.dishId().equals(unlimitedDishId))
            .findFirst()
            .orElseThrow();

        assertThat(limitedItemAfterC1.currentQuota()).isEqualTo(2);
        assertThat(limitedItemAfterC1.soldCount()).isEqualTo(3);
        assertThat(unlimitedItemAfterC1.isUnlimited()).isTrue();
        assertThat(unlimitedItemAfterC1.isSoldOut()).isFalse();
        assertThat(unlimitedItemAfterC1.soldCount()).isEqualTo(12);

        // Cajero 2 vende los 2 restantes del limitado -> queda SOLD OUT
        posPublicApi.placeOrder(new CreateOrderRequest(
            UUID.randomUUID(),
            isolatedBranchId,
            shift2.id(),
            "CARD",
            "Venta cajero 2",
            List.of(new CreateOrderItemRequest(limitedDishId, 2, new BigDecimal("25.00"), null))
        ));

        ShiftMenuItemDto limitedSoldOut = dailyMenuPublicApi.getShiftMenu(shift1.id()).orElseThrow()
            .items().stream().filter(i -> i.dishId().equals(limitedDishId)).findFirst().orElseThrow();
        assertThat(limitedSoldOut.currentQuota()).isEqualTo(0);
        assertThat(limitedSoldOut.isSoldOut()).isTrue();
    }

    @Test
    @DisplayName("TASK-634: Combo dinámico MENU_COURSE valida tiempos al vincular a menú, descuenta cupo y registra order_item_selections y Kardex")
    void testDynamicMenuCourseComboValidationAndOrderSelections() throws Exception {
        List<DishPriceDto> dishes = catalogPublicApi.getActiveMenuForBranch(tenantId, baseBranchId);
        // Encontrar platos con receta existente (demo: Hamburguesa Clásica y Refresco o Papas)
        DishPriceDto dish1 = dishes.get(0);
        DishPriceDto dish2 = dishes.get(1);

        // 1. Crear Combo Dinámico por tiempo de menú (STARTER + MAIN)
        CreateComboRequest dynamicComboReq = new CreateComboRequest(
            isolatedBranchId,
            dish1.categoryId(),
            "COMBO-ALM-DIN-" + UUID.randomUUID().toString().substring(0, 6),
            "Almuerzo Dinámico",
            "Sopa del menú + Segundo del menú",
            new BigDecimal("30.00"),
            List.of(
                new CreateComboItemRequest("Sopa a elección", "CHOICE", true, null, 1, 1, List.of(), "MENU_COURSE", CourseType.STARTER),
                new CreateComboItemRequest("Segundo a elección", "CHOICE", true, null, 1, 2, List.of(), "MENU_COURSE", CourseType.MAIN)
            )
        );
        MvcResult createComboRes = mockMvc.perform(post("/api/v1/catalog/combos")
                .header("Authorization", "Bearer " + authToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(dynamicComboReq)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.items[0].selectionSource").value("MENU_COURSE"))
            .andExpect(jsonPath("$.items[0].courseType").value("STARTER"))
            .andReturn();

        ComboDto createdCombo = objectMapper.readValue(createComboRes.getResponse().getContentAsString(), ComboDto.class);
        TenantContextHolder.set(new TenantContext(tenantId, isolatedBranchId, adminUserId, "admin", "ADMIN_TENANT"));

        // 2. Intentar crear Menú del Día sin platos STARTER pero con el combo -> DEBE FALLAR validación
        assertThatThrownBy(() -> dailyMenuPublicApi.createMenu(tenantId, new CreateDailyMenuRequest(
            isolatedBranchId,
            "Menú Inválido",
            null,
            "THURSDAY",
            PriceMode.FIXED_PACKAGE,
            new BigDecimal("30.00"),
            true,
            List.of(new CreateDailyMenuItemRequest(dish2.dishId(), CourseType.MAIN, 10, null, false, 1, false, false)),
            List.of(createdCombo.id())
        )))
            .isInstanceOf(BusinessRuleException.class)
            .hasMessageContaining("STARTER");

        // 3. Crear Menú del Día completo (STARTER + MAIN) con el combo vinculado y activar jornada
        DailyMenuDto validMenu = dailyMenuPublicApi.createMenu(tenantId, new CreateDailyMenuRequest(
            isolatedBranchId,
            "Menú Almuerzo Completo",
            null,
            "THURSDAY",
            PriceMode.FIXED_PACKAGE,
            new BigDecimal("30.00"),
            true,
            List.of(
                new CreateDailyMenuItemRequest(dish1.dishId(), CourseType.STARTER, 6, null, false, 1, false, false),
                new CreateDailyMenuItemRequest(dish2.dishId(), CourseType.MAIN, 8, null, false, 2, true, false)
            ),
            List.of(createdCombo.id())
        ));

        assertThat(validMenu.comboIds()).containsExactly(createdCombo.id());

        dailyMenuPublicApi.configureServiceSession(
            tenantId,
            adminUserId,
            new ConfigureServiceSessionRequest(isolatedBranchId, "DAILY_MENU", validMenu.id(), null, null, null)
        );
        CashShiftDto shift = financePublicApi.openShift(new OpenShiftRequest(isolatedBranchId, new BigDecimal("100.00")));

        // Verificar que ShiftMenu trae el combo habilitado y allowIndividualSale correctamente
        ShiftMenuDto shiftMenu = dailyMenuPublicApi.getShiftMenu(shift.id()).orElseThrow();
        assertThat(shiftMenu.combos()).extracting(ComboDto::id).contains(createdCombo.id());

        // Registrar stock inicial para los ingredientes de dish1 y dish2 en la sucursal aislada
        var recipe1 = catalogPublicApi.getRecipeByDishId(dish1.dishId());
        var recipe2 = catalogPublicApi.getRecipeByDishId(dish2.dishId());
        BigDecimal initialIngredientStock = null;
        UUID trackedIngredientId = null;
        if (recipe1.isPresent() && !recipe1.get().items().isEmpty()) {
            for (var ri : recipe1.get().items()) {
                inventoryPublicApi.adjustStock(
                    tenantId,
                    isolatedBranchId,
                    new StockAdjustmentRequest(ri.inventoryItemId(), new BigDecimal("500.00"), new BigDecimal("10.00"), "Stock inicial recipe1"),
                    adminUserId
                );
            }
            trackedIngredientId = recipe1.get().items().getFirst().inventoryItemId();
            initialIngredientStock = inventoryPublicApi.getAvailableStock(tenantId, isolatedBranchId, trackedIngredientId)
                .orElse(BigDecimal.ZERO);
        }
        if (recipe2.isPresent() && !recipe2.get().items().isEmpty()) {
            for (var ri : recipe2.get().items()) {
                inventoryPublicApi.adjustStock(
                    tenantId,
                    isolatedBranchId,
                    new StockAdjustmentRequest(ri.inventoryItemId(), new BigDecimal("500.00"), new BigDecimal("10.00"), "Stock inicial recipe2"),
                    adminUserId
                );
            }
        }

        // 4. Vender 2 Almuerzos Dinámicos enviando dishId=null y selections reales
        OrderDto order = posPublicApi.placeOrder(new CreateOrderRequest(
            UUID.randomUUID(),
            isolatedBranchId,
            shift.id(),
            "CASH",
            "Mesa 3",
            List.of(new CreateOrderItemRequest(
                null,
                2,
                new BigDecimal("30.00"),
                null,
                createdCombo.id(),
                List.of(),
                List.of(),
                validMenu.id(),
                List.of(
                    new OrderItemSelectionRequest("Sopa", dish1.dishId(), 1, BigDecimal.ZERO),
                    new OrderItemSelectionRequest("Segundo", dish2.dishId(), 1, new BigDecimal("5.00"))
                )
            ))
        ));

        assertThat(order.totalAmount()).isEqualByComparingTo(new BigDecimal("70.00"));
        assertThat(order.items()).hasSize(1);
        assertThat(order.items().getFirst().selections()).hasSize(2);
        assertThat(order.items().getFirst().dishName()).isEqualTo("Almuerzo Dinámico");

        // Verificar descuento de cupos reales en ambos platos elegidos (6-2=4, 8-2=6)
        ShiftMenuDto afterOrder = dailyMenuPublicApi.getShiftMenu(shift.id()).orElseThrow();
        ShiftMenuItemDto sItem = afterOrder.items().stream().filter(i -> i.dishId().equals(dish1.dishId())).findFirst().orElseThrow();
        ShiftMenuItemDto mItem = afterOrder.items().stream().filter(i -> i.dishId().equals(dish2.dishId())).findFirst().orElseThrow();
        assertThat(sItem.currentQuota()).isEqualTo(4);
        assertThat(mItem.currentQuota()).isEqualTo(6);

        // Verificar deducción real en Kardex por los ingredientes de dish1 elegido en selection
        if (trackedIngredientId != null && initialIngredientStock != null) {
            BigDecimal finalStock = initialIngredientStock;
            for (int i = 0; i < 30; i++) {
                finalStock = inventoryPublicApi.getAvailableStock(tenantId, isolatedBranchId, trackedIngredientId)
                    .orElse(BigDecimal.ZERO);
                if (finalStock.compareTo(initialIngredientStock) < 0) {
                    break;
                }
                try {
                    Thread.sleep(100);
                } catch (InterruptedException ignored) {}
            }
            assertThat(finalStock).isLessThan(initialIngredientStock);
        }
    }

    @Test
    @DisplayName("TASK-634: CRUD completo REST para Combos, ModifierGroups y asignación PUT a platos + Menús PUT/DELETE/Clone")
    void testComboModifierGroupAndMenuRestCrudEndpoints() throws Exception {
        List<DishPriceDto> dishes = catalogPublicApi.getActiveMenuForBranch(tenantId, baseBranchId);
        DishPriceDto dish = dishes.get(0);

        // 1. ModifierGroup POST -> PUT -> Asignar PUT a plato -> GET plato modifiers -> DELETE
        CreateModifierGroupRequest modReq = new CreateModifierGroupRequest(
            "Guarniciones Extra",
            0,
            2,
            false,
            List.of(new CreateModifierRequest("Huevo frito", new BigDecimal("4.00"), null, BigDecimal.ZERO, 1))
        );
        MvcResult modRes = mockMvc.perform(post("/api/v1/catalog/modifier-groups")
                .header("Authorization", "Bearer " + authToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(modReq)))
            .andExpect(status().isCreated())
            .andReturn();
        ModifierGroupDto modGroup = objectMapper.readValue(modRes.getResponse().getContentAsString(), ModifierGroupDto.class);

        CreateModifierGroupRequest modUpdate = new CreateModifierGroupRequest(
            "Guarniciones Premium",
            1,
            2,
            true,
            List.of(new CreateModifierRequest("Tocino crispy", new BigDecimal("7.00"), null, BigDecimal.ZERO, 1))
        );
        mockMvc.perform(put("/api/v1/catalog/modifier-groups/{id}", modGroup.id())
                .header("Authorization", "Bearer " + authToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(modUpdate)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("Guarniciones Premium"))
            .andExpect(jsonPath("$.modifiers[0].name").value("Tocino crispy"));

        mockMvc.perform(put("/api/v1/catalog/dishes/{dishId}/modifier-groups", dish.dishId())
                .header("Authorization", "Bearer " + authToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(List.of(modGroup.id()))))
            .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/catalog/dishes/{dishId}/modifier-groups", dish.dishId())
                .header("Authorization", "Bearer " + authToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].id").value(modGroup.id().toString()));

        mockMvc.perform(delete("/api/v1/catalog/modifier-groups/{id}", modGroup.id())
                .header("Authorization", "Bearer " + authToken))
            .andExpect(status().isNoContent());

        // 2. Combo POST -> PUT -> DELETE
        String uniqueComboCode = "COMBO-CRUD-" + UUID.randomUUID().toString().substring(0, 6);
        CreateComboRequest comboReq = new CreateComboRequest(
            isolatedBranchId,
            dish.categoryId(),
            uniqueComboCode,
            "Combo Crud",
            "Inicial",
            new BigDecimal("42.00"),
            List.of(new CreateComboItemRequest("Plato fijo", "FIXED", true, dish.dishId(), 1, 1, List.of(), "FIXED", null))
        );
        MvcResult comboRes = mockMvc.perform(post("/api/v1/catalog/combos")
                .header("Authorization", "Bearer " + authToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(comboReq)))
            .andExpect(status().isCreated())
            .andReturn();
        ComboDto combo = objectMapper.readValue(comboRes.getResponse().getContentAsString(), ComboDto.class);

        CreateComboRequest comboUpdate = new CreateComboRequest(
            isolatedBranchId,
            dish.categoryId(),
            uniqueComboCode,
            "Combo Crud Editado",
            "Actualizado",
            new BigDecimal("45.00"),
            List.of(new CreateComboItemRequest("Opciones", "CHOICE", true, dish.dishId(), 1, 1,
                List.of(new CreateComboItemOptionRequest(dish.dishId(), BigDecimal.ZERO, true)), "SPECIFIC_OPTIONS", null))
        );
        mockMvc.perform(put("/api/v1/catalog/combos/{id}", combo.id())
                .header("Authorization", "Bearer " + authToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(comboUpdate)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("Combo Crud Editado"))
            .andExpect(jsonPath("$.items[0].selectionSource").value("SPECIFIC_OPTIONS"));

        mockMvc.perform(delete("/api/v1/catalog/combos/{id}", combo.id())
                .header("Authorization", "Bearer " + authToken))
            .andExpect(status().isNoContent());

        // 3. DailyMenu PUT -> Clone -> DELETE (con múltiples días concatenados > 15 chars)
        CreateDailyMenuRequest menuReq = new CreateDailyMenuRequest(
            isolatedBranchId,
            "Menú CRUD",
            "Test",
            "LUNES,MARTES,MIERCOLES,JUEVES,VIERNES",
            PriceMode.INDIVIDUAL_ITEMS,
            null,
            true,
            List.of(new CreateDailyMenuItemRequest(dish.dishId(), CourseType.MAIN, 10, null, false, 1, true, false)),
            List.of()
        );
        MvcResult menuRes = mockMvc.perform(post("/api/v1/catalog/menus")
                .header("Authorization", "Bearer " + authToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(menuReq)))
            .andExpect(status().isCreated())
            .andReturn();
        DailyMenuDto menuDto = objectMapper.readValue(menuRes.getResponse().getContentAsString(), DailyMenuDto.class);

        CreateDailyMenuRequest menuUpdate = new CreateDailyMenuRequest(
            isolatedBranchId,
            "Menú CRUD Editado",
            "Test edit",
            "FRIDAY",
            PriceMode.INDIVIDUAL_ITEMS,
            null,
            true,
            List.of(new CreateDailyMenuItemRequest(dish.dishId(), CourseType.MAIN, 15, null, false, 1, false, true)),
            List.of()
        );
        mockMvc.perform(put("/api/v1/catalog/menus/{id}", menuDto.id())
                .header("Authorization", "Bearer " + authToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(menuUpdate)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("Menú CRUD Editado"))
            .andExpect(jsonPath("$.items[0].isUnlimited").value(true));

        MvcResult cloneRes = mockMvc.perform(post("/api/v1/catalog/menus/{id}/clone", menuDto.id())
                .header("Authorization", "Bearer " + authToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"newName\": \"Menú Clonado\"}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.name").value("Menú Clonado"))
            .andReturn();
        DailyMenuDto cloned = objectMapper.readValue(cloneRes.getResponse().getContentAsString(), DailyMenuDto.class);

        mockMvc.perform(delete("/api/v1/catalog/menus/{id}", cloned.id())
                .header("Authorization", "Bearer " + authToken))
            .andExpect(status().isNoContent());

        Optional<DailyMenuDto> remaining = Optional.ofNullable(dailyMenuPublicApi.getMenuById(menuDto.id()));
        assertThat(remaining).isPresent();
    }

    @Test
    @DisplayName("TASK-811: Onboarding EMPTY garantiza categoría General y bloquea eliminar la última categoría restante")
    void testEmptyOnboardingCreatesGeneralCategoryAndBlocksLastCategoryDelete() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String slug = "empty-biz-" + suffix;
        String nit = "991" + suffix.substring(0, 6);

        String onboardingPayload = """
            {
                "company": {
                    "legalName": "Negocio Vacio %s",
                    "slug": "%s",
                    "nitOrTaxId": "%s",
                    "logoUrl": ""
                },
                "branch": {
                    "name": "Sucursal Matriz",
                    "address": "Av. Central 100",
                    "phone": "+591 2 2110000",
                    "currency": "BOB"
                },
                "businessTemplate": "EMPTY",
                "includeDemoCatalog": false,
                "adminUser": {
                    "fullName": "Admin Vacio",
                    "username": "adminvacio%s",
                    "email": "admin-%s@empty.bo",
                    "password": "PasswordSegura123"
                }
            }
            """.formatted(suffix, slug, nit, suffix.substring(0, 4), suffix);

        MvcResult onboardRes = mockMvc.perform(post("/api/v1/auth/onboarding")
                .contentType(MediaType.APPLICATION_JSON)
                .content(onboardingPayload))
            .andExpect(status().isCreated())
            .andReturn();
        String newToken = objectMapper.readTree(onboardRes.getResponse().getContentAsString()).path("accessToken").asText();

        MvcResult catsRes = mockMvc.perform(get("/api/v1/catalog/categories")
                .header("Authorization", "Bearer " + newToken))
            .andExpect(status().isOk())
            .andReturn();
        JsonNode cats = objectMapper.readTree(catsRes.getResponse().getContentAsString());
        assertThat(cats.size()).isEqualTo(1);
        assertThat(cats.get(0).path("name").asText()).isEqualTo("General");
        String generalId = cats.get(0).path("id").asText();

        // Bloquea eliminar cuando solo queda 1 categoría
        mockMvc.perform(delete("/api/v1/catalog/categories/{id}", generalId)
                .header("Authorization", "Bearer " + newToken))
            .andExpect(status().is4xxClientError());

        // Crear una segunda categoría habilita eliminar General, pero la nueva última también queda protegida
        MvcResult cat2Res = mockMvc.perform(post("/api/v1/catalog/categories")
                .header("Authorization", "Bearer " + newToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name": "Bebidas", "icon": "cup", "sortOrder": 2, "codePrefix": "BEB"}
                    """))
            .andExpect(status().isCreated())
            .andReturn();
        String cat2Id = objectMapper.readTree(cat2Res.getResponse().getContentAsString()).path("id").asText();

        mockMvc.perform(delete("/api/v1/catalog/categories/{id}", generalId)
                .header("Authorization", "Bearer " + newToken))
            .andExpect(status().isNoContent());

        mockMvc.perform(delete("/api/v1/catalog/categories/{id}", cat2Id)
                .header("Authorization", "Bearer " + newToken))
            .andExpect(status().is4xxClientError());
    }

    @Test
    @DisplayName("TASK-811: Menús multi-día reemplazan conflictos si se solicita y Jornada multi-menú rechaza traslapes o agrega N menús compatibles")
    void testMultiDayDefaultsReplaceConflictsAndMultiMenuSessionValidation() throws Exception {
        List<DishPriceDto> dishes = catalogPublicApi.getActiveMenuForBranch(tenantId, baseBranchId);
        assertThat(dishes.size()).isGreaterThanOrEqualTo(2);
        UUID dish1Id = dishes.get(0).dishId();
        UUID dish2Id = dishes.get(1).dishId();

        // 1. Menú A para LUNES y MIÉRCOLES
        String menuAPayload = """
            {
                "branchId": "%s",
                "name": "Menú Ejecutivo A",
                "description": "Primer grupo de platos",
                "priceMode": "INDIVIDUAL_ITEMS",
                "isTemplate": true,
                "defaultDaysOfWeek": ["MONDAY", "WEDNESDAY"],
                "replaceDefaultDayConflicts": false,
                "items": [
                    {"dishId": "%s", "courseType": "MAIN", "suggestedQuota": 5, "overridePrice": null, "isMandatoryInPackage": false, "sortOrder": 1, "allowIndividualSale": true, "isUnlimited": false}
                ],
                "comboIds": []
            }
            """.formatted(isolatedBranchId, dish1Id);

        MvcResult menuARes = mockMvc.perform(post("/api/v1/catalog/menus")
                .header("Authorization", "Bearer " + authToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(menuAPayload))
            .andExpect(status().isCreated())
            .andReturn();
        JsonNode menuANode = objectMapper.readTree(menuARes.getResponse().getContentAsString());
        UUID menuAId = UUID.fromString(menuANode.path("id").asText());
        assertThat(menuANode.path("defaultDaysOfWeek")).hasSize(2);

        // 2. Menú B reclama MIÉRCOLES y VIERNES con replaceDefaultDayConflicts=true -> remueve WEDNESDAY de Menú A
        String menuBPayload = """
            {
                "branchId": "%s",
                "name": "Menú Especial B",
                "description": "Segundo grupo compatible",
                "priceMode": "INDIVIDUAL_ITEMS",
                "isTemplate": true,
                "defaultDaysOfWeek": ["WEDNESDAY", "FRIDAY"],
                "replaceDefaultDayConflicts": true,
                "items": [
                    {"dishId": "%s", "courseType": "MAIN", "suggestedQuota": 7, "overridePrice": null, "isMandatoryInPackage": false, "sortOrder": 1, "allowIndividualSale": true, "isUnlimited": false}
                ],
                "comboIds": []
            }
            """.formatted(isolatedBranchId, dish2Id);

        MvcResult menuBRes = mockMvc.perform(post("/api/v1/catalog/menus")
                .header("Authorization", "Bearer " + authToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(menuBPayload))
            .andExpect(status().isCreated())
            .andReturn();
        UUID menuBId = UUID.fromString(objectMapper.readTree(menuBRes.getResponse().getContentAsString()).path("id").asText());

        MvcResult menuARefresh = mockMvc.perform(get("/api/v1/catalog/menus/{id}", menuAId)
                .header("Authorization", "Bearer " + authToken))
            .andExpect(status().isOk())
            .andReturn();
        JsonNode menuADays = objectMapper.readTree(menuARefresh.getResponse().getContentAsString()).path("defaultDaysOfWeek");
        assertThat(menuADays).hasSize(1);
        assertThat(menuADays.get(0).asText()).isEqualTo("MONDAY");

        // 3. Menú C traslapa dish1Id -> abrir jornada combinando Menú A + Menú C debe fallar con "Menú incompatible"
        String menuConflictPayload = """
            {
                "branchId": "%s",
                "name": "Menú Traslapado",
                "priceMode": "INDIVIDUAL_ITEMS",
                "isTemplate": true,
                "defaultDaysOfWeek": [],
                "replaceDefaultDayConflicts": false,
                "items": [
                    {"dishId": "%s", "courseType": "MAIN", "suggestedQuota": 3, "overridePrice": null, "isMandatoryInPackage": false, "sortOrder": 1, "allowIndividualSale": true, "isUnlimited": false}
                ],
                "comboIds": []
            }
            """.formatted(isolatedBranchId, dish1Id);
        MvcResult menuConflictRes = mockMvc.perform(post("/api/v1/catalog/menus")
                .header("Authorization", "Bearer " + authToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(menuConflictPayload))
            .andExpect(status().isCreated())
            .andReturn();
        UUID menuConflictId = UUID.fromString(objectMapper.readTree(menuConflictRes.getResponse().getContentAsString()).path("id").asText());

        String invalidSessionPayload = """
            {
                "branchId": "%s",
                "menuMode": "DAILY_MENU",
                "dailyMenuId": "%s",
                "menuIds": ["%s", "%s"],
                "notes": "Intento inválido"
            }
            """.formatted(isolatedBranchId, menuAId, menuAId, menuConflictId);
        MvcResult invalidSessionRes = mockMvc.perform(post("/api/v1/finance/service-sessions/open")
                .header("Authorization", "Bearer " + authToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(invalidSessionPayload))
            .andExpect(status().is4xxClientError())
            .andReturn();
        assertThat(invalidSessionRes.getResponse().getContentAsString()).contains("Lista de ventas incompatible");

        // 4. Combinar Menú A + Menú B (disjuntos) funciona y expone ambos platos en ShiftMenu
        String validSessionPayload = """
            {
                "branchId": "%s",
                "menuMode": "DAILY_MENU",
                "dailyMenuId": "%s",
                "menuIds": ["%s", "%s"],
                "notes": "Jornada dual"
            }
            """.formatted(isolatedBranchId, menuAId, menuAId, menuBId);
        MvcResult validSessionRes = mockMvc.perform(post("/api/v1/finance/service-sessions/open")
                .header("Authorization", "Bearer " + authToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(validSessionPayload))
            .andExpect(status().isOk())
            .andReturn();
        JsonNode validSessionJson = objectMapper.readTree(validSessionRes.getResponse().getContentAsString());
        assertThat(validSessionJson.path("session").path("menuMode").asText()).isEqualTo("DAILY_MENU");
        assertThat(validSessionJson.path("session").path("menuIds")).hasSize(2);

        TenantContextHolder.set(new TenantContext(tenantId, isolatedBranchId, adminUserId, "admin", "ADMIN_TENANT"));
        CashShiftDto shift = financePublicApi.openShift(new OpenShiftRequest(isolatedBranchId, new BigDecimal("80.00")));
        ShiftMenuDto shiftMenu = dailyMenuPublicApi.getShiftMenu(shift.id()).orElseThrow();
        assertThat(shiftMenu.items()).extracting(ShiftMenuItemDto::dishId).containsExactlyInAnyOrder(dish1Id, dish2Id);
    }

    @Test
    @DisplayName("TASK-811 & TASK-812: Checkout POS aplica overridePrice del Menú y cierre de Jornada consolida totales bloqueando turnos OPEN")
    void testFinanceServiceSessionCloseGuardConsolidatedTotalsAndOrderOverridePrice() throws Exception {
        List<DishPriceDto> dishes = catalogPublicApi.getActiveMenuForBranch(tenantId, baseBranchId);
        DishPriceDto targetDish = dishes.get(0);
        BigDecimal clientOriginalPrice = targetDish.basePrice();
        BigDecimal specialMenuPrice = clientOriginalPrice.add(new BigDecimal("17.50")).setScale(2);

        String menuPayload = """
            {
                "branchId": "%s",
                "name": "Menú Precio Especial",
                "priceMode": "INDIVIDUAL_ITEMS",
                "isTemplate": true,
                "defaultDaysOfWeek": [],
                "replaceDefaultDayConflicts": false,
                "items": [
                    {"dishId": "%s", "courseType": "MAIN", "suggestedQuota": 10, "overridePrice": %s, "isMandatoryInPackage": false, "sortOrder": 1, "allowIndividualSale": true, "isUnlimited": true}
                ],
                "comboIds": []
            }
            """.formatted(isolatedBranchId, targetDish.dishId(), specialMenuPrice.toPlainString());
        MvcResult menuRes = mockMvc.perform(post("/api/v1/catalog/menus")
                .header("Authorization", "Bearer " + authToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(menuPayload))
            .andExpect(status().isCreated())
            .andReturn();
        UUID specialMenuId = UUID.fromString(objectMapper.readTree(menuRes.getResponse().getContentAsString()).path("id").asText());

        String openSessionPayload = """
            {
                "branchId": "%s",
                "menuMode": "DAILY_MENU",
                "dailyMenuId": "%s",
                "menuIds": ["%s"],
                "notes": "Jornada con overridePrice"
            }
            """.formatted(isolatedBranchId, specialMenuId, specialMenuId);
        MvcResult sessionRes = mockMvc.perform(post("/api/v1/finance/service-sessions/open")
                .header("Authorization", "Bearer " + authToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(openSessionPayload))
            .andExpect(status().isOk())
            .andReturn();
        String sessionId = objectMapper.readTree(sessionRes.getResponse().getContentAsString())
            .path("session").path("id").asText();

        TenantContextHolder.set(new TenantContext(tenantId, isolatedBranchId, adminUserId, "admin", "ADMIN_TENANT"));
        CashShiftDto shift = financePublicApi.openShift(new OpenShiftRequest(isolatedBranchId, new BigDecimal("100.00")));

        // Bloquear cierre de jornada mientras haya un turno OPEN
        MvcResult blockedClose = mockMvc.perform(post("/api/v1/finance/service-sessions/{id}/close", sessionId)
                .header("Authorization", "Bearer " + authToken))
            .andExpect(status().is4xxClientError())
            .andReturn();
        assertThat(blockedClose.getResponse().getContentAsString()).contains("turnos de caja abiertos");

        // Cobro enviando basePrice desde cliente -> OrderServiceImpl impone overridePrice del menú (2 unidades)
        TenantContextHolder.set(new TenantContext(tenantId, isolatedBranchId, adminUserId, "admin", "ADMIN_TENANT"));
        OrderDto order = posPublicApi.placeOrder(new CreateOrderRequest(
            UUID.randomUUID(),
            isolatedBranchId,
            shift.id(),
            "CASH",
            "Test override price",
            List.of(new CreateOrderItemRequest(targetDish.dishId(), 2, clientOriginalPrice, null))
        ));
        BigDecimal expectedSale = specialMenuPrice.multiply(new BigDecimal("2"));
        assertThat(order.items().getFirst().unitPrice()).isEqualByComparingTo(specialMenuPrice);
        assertThat(order.totalAmount()).isEqualByComparingTo(expectedSale);

        // Esperar listener asíncrono de OrderPaidEvent en Finance antes de cerrar turno
        BigDecimal recordedCashSales = BigDecimal.ZERO;
        for (int i = 0; i < 30; i++) {
            CashShiftDto current = financePublicApi.findActiveShift(tenantId, isolatedBranchId).orElseThrow();
            recordedCashSales = current.totalCashSales() != null ? current.totalCashSales() : BigDecimal.ZERO;
            if (recordedCashSales.compareTo(expectedSale) >= 0) {
                break;
            }
            try {
                Thread.sleep(100);
            } catch (InterruptedException ignored) {}
        }
        assertThat(recordedCashSales).isEqualByComparingTo(expectedSale);

        BigDecimal expectedCash = new BigDecimal("100.00").add(expectedSale);
        mockMvc.perform(post("/api/v1/finance/shifts/{id}/closing", shift.id())
                .header("Authorization", "Bearer " + authToken))
            .andExpect(status().isOk());
        CounterCounting.awaitSaleDeductions(jdbc, tenantId);
        CounterCounting.countAsRegistered(counterCounts, tenantId, shift.id());
        mockMvc.perform(post("/api/v1/finance/shifts/{id}/close", shift.id())
                .header("Authorization", "Bearer " + authToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"actualCash": %s, "notes": "Cierre exacto"}
                    """.formatted(expectedCash.toPlainString())))
            .andExpect(status().isOk());

        MvcResult closedSessionRes = mockMvc.perform(post("/api/v1/finance/service-sessions/{id}/close", sessionId)
                .header("Authorization", "Bearer " + authToken))
            .andExpect(status().isOk())
            .andReturn();
        JsonNode overview = objectMapper.readTree(closedSessionRes.getResponse().getContentAsString());
        assertThat(overview.path("session").path("status").asText()).isEqualTo("CLOSED");
        assertThat(overview.path("openShiftsCount").asInt()).isZero();
        assertThat(overview.path("closedShiftsCount").asInt()).isEqualTo(1);
        assertThat(new BigDecimal(overview.path("totalInitialCash").asText())).isEqualByComparingTo("100.00");
        assertThat(new BigDecimal(overview.path("totalCashSales").asText())).isEqualByComparingTo(expectedSale);
        assertThat(new BigDecimal(overview.path("totalExpectedCash").asText())).isEqualByComparingTo(expectedCash);
    }

    @Test
    @DisplayName("TASK-916: Listas de Venta declarativas (INCLUDE con reglas por categoría/tipado y EXCLUDE sin materializar catálogo completo)")
    void testDeclarativeSalesListsIncludeRulesAndExcludeMode() throws Exception {
        // 1. Crear dos categorías dedicadas y 3 vendibles (SERVICE, PHYSICAL_DIRECT, PHYSICAL_PREPARED)
        String catSuffix = UUID.randomUUID().toString().substring(0, 6);
        MvcResult catARes = mockMvc.perform(post("/api/v1/catalog/categories")
                .header("Authorization", "Bearer " + authToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name": "Cat Incluidos %s", "codePrefix": "I%s", "icon": "🏷️", "sortOrder": 10}
                    """.formatted(catSuffix, catSuffix.substring(0, 3).toUpperCase())))
            .andExpect(status().isCreated())
            .andReturn();
        UUID catAId = UUID.fromString(objectMapper.readTree(catARes.getResponse().getContentAsString()).path("id").asText());

        MvcResult catBRes = mockMvc.perform(post("/api/v1/catalog/categories")
                .header("Authorization", "Bearer " + authToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name": "Cat Excluidos %s", "codePrefix": "E%s", "icon": "🚫", "sortOrder": 11}
                    """.formatted(catSuffix, catSuffix.substring(0, 3).toUpperCase())))
            .andExpect(status().isCreated())
            .andReturn();
        UUID catBId = UUID.fromString(objectMapper.readTree(catBRes.getResponse().getContentAsString()).path("id").asText());

        MvcResult directDishRes = mockMvc.perform(post("/api/v1/catalog/dishes")
                .header("Authorization", "Bearer " + authToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "categoryId": "%s",
                        "branchId": "%s",
                        "code": "DIR-%s",
                        "name": "Bebida Directa",
                        "salePrice": 18.00,
                        "isActive": true,
                        "inventoryStrategy": "DISH_AS_INVENTORY_UNIT",
                        "itemType": "PHYSICAL_PRODUCT",
                        "syncToInventory": false
                    }
                    """.formatted(catAId, isolatedBranchId, catSuffix)))
            .andExpect(status().isCreated())
            .andReturn();
        UUID directDishId = UUID.fromString(objectMapper.readTree(directDishRes.getResponse().getContentAsString()).path("id").asText());

        MvcResult serviceDishRes = mockMvc.perform(post("/api/v1/catalog/dishes")
                .header("Authorization", "Bearer " + authToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "categoryId": "%s",
                        "branchId": "%s",
                        "code": "SRV-%s",
                        "name": "Pase Diario Gym",
                        "salePrice": 45.00,
                        "isActive": true,
                        "inventoryStrategy": "COMMERCIAL_NO_INVENTORY",
                        "itemType": "SERVICE"
                    }
                    """.formatted(catBId, isolatedBranchId, catSuffix)))
            .andExpect(status().isCreated())
            .andReturn();
        UUID serviceDishId = UUID.fromString(objectMapper.readTree(serviceDishRes.getResponse().getContentAsString()).path("id").asText());

        MvcResult prepDishRes = mockMvc.perform(post("/api/v1/catalog/dishes")
                .header("Authorization", "Bearer " + authToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "categoryId": "%s",
                        "branchId": "%s",
                        "code": "PRP-%s",
                        "name": "Bowl Proteico",
                        "salePrice": 35.00,
                        "isActive": true,
                        "inventoryStrategy": "RECIPE_BOM_STRICT",
                        "itemType": "PHYSICAL_PRODUCT"
                    }
                    """.formatted(catBId, isolatedBranchId, catSuffix)))
            .andExpect(status().isCreated())
            .andReturn();
        UUID prepDishId = UUID.fromString(objectMapper.readTree(prepDishRes.getResponse().getContentAsString()).path("id").asText());

        // 2. Modo INCLUDE: regla por categoría (catAId) + ítem explícito con overridePrice (serviceDishId)
        CreateDailyMenuRequest includeReq = new CreateDailyMenuRequest(
            isolatedBranchId,
            "Lista Inclusión " + catSuffix,
            "Incluye Cat A por regla y servicio con precio promo",
            "ALL",
            PriceMode.INDIVIDUAL_ITEMS,
            null,
            true,
            List.of(new CreateDailyMenuItemRequest(serviceDishId, null, 5, new BigDecimal("39.00"), false, 1, true, false)),
            List.of(),
            null,
            List.of(),
            false,
            SalesListSelectionMode.INCLUDE,
            List.of(new SalesListRuleDto("CATEGORY", catAId.toString()))
        );
        DailyMenuDto includeMenu = dailyMenuPublicApi.createMenu(tenantId, includeReq);
        assertThat(includeMenu.selectionMode()).isEqualTo(SalesListSelectionMode.INCLUDE);
        assertThat(includeMenu.rules()).hasSize(1);
        assertThat(includeMenu.items()).hasSize(1);
        assertThat(includeMenu.resolvedItemCount()).isGreaterThanOrEqualTo(2);

        // Herencia dinámica: al crear otro producto en catAId, resolvedItemCount sube sin editar la lista
        MvcResult newCatADishRes = mockMvc.perform(post("/api/v1/catalog/dishes")
                .header("Authorization", "Bearer " + authToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "categoryId": "%s",
                        "branchId": "%s",
                        "code": "DIR2-%s",
                        "name": "Agua Isotónica",
                        "salePrice": 12.00,
                        "isActive": true,
                        "inventoryStrategy": "DISH_AS_INVENTORY_UNIT",
                        "itemType": "PHYSICAL_PRODUCT",
                        "syncToInventory": false
                    }
                    """.formatted(catAId, isolatedBranchId, catSuffix)))
            .andExpect(status().isCreated())
            .andReturn();
        UUID newCatADishId = UUID.fromString(objectMapper.readTree(newCatADishRes.getResponse().getContentAsString()).path("id").asText());

        DailyMenuDto refreshedInclude = dailyMenuPublicApi.getMenuById(includeMenu.id());
        assertThat(refreshedInclude.resolvedItemCount()).isEqualTo(includeMenu.resolvedItemCount() + 1);

        // Abrir jornada con la lista INCLUDE y validar instanciación de regla + override + cupo
        BranchServiceSessionDto includeSession = dailyMenuPublicApi.configureServiceSession(
            tenantId,
            adminUserId,
            new ConfigureServiceSessionRequest(isolatedBranchId, "DAILY_MENU", refreshedInclude.id(), Map.of(), List.of(), "Sesión Include Declarativa", List.of(refreshedInclude.id()))
        );
        List<ShiftMenuItemDto> sessionItems = includeSession.shiftMenu().items();
        assertThat(sessionItems).extracting(ShiftMenuItemDto::dishId)
            .contains(directDishId, newCatADishId, serviceDishId)
            .doesNotContain(prepDishId);
        ShiftMenuItemDto serviceShiftItem = sessionItems.stream()
            .filter(i -> i.dishId().equals(serviceDishId))
            .findFirst().orElseThrow();
        assertThat(serviceShiftItem.effectivePrice()).isEqualByComparingTo("39.00");
        assertThat(serviceShiftItem.initialQuota()).isEqualTo(5);

        dailyMenuPublicApi.closeServiceSession(tenantId, includeSession.id());

        // 3. Modo EXCLUDE: rechaza overridePrice en exclusiones
        CreateDailyMenuRequest invalidExcludeReq = new CreateDailyMenuRequest(
            isolatedBranchId,
            "Lista Exclusión Inválida",
            null,
            "ALL",
            PriceMode.INDIVIDUAL_ITEMS,
            null,
            true,
            List.of(new CreateDailyMenuItemRequest(prepDishId, null, 0, new BigDecimal("10.00"), false, 1, true, true)),
            List.of(),
            null,
            List.of(),
            false,
            SalesListSelectionMode.EXCLUDE,
            List.of()
        );
        assertThatThrownBy(() -> dailyMenuPublicApi.createMenu(tenantId, invalidExcludeReq))
            .isInstanceOf(ValidationException.class);

        // 4. Modo EXCLUDE válido: excluye categoría B y excluye directDishId explícitamente sin materializar todo el catálogo
        CreateDailyMenuRequest excludeReq = new CreateDailyMenuRequest(
            isolatedBranchId,
            "Lista Exclusión " + catSuffix,
            "Todo activo excepto Cat B y Bebida Directa",
            "ALL",
            PriceMode.INDIVIDUAL_ITEMS,
            null,
            true,
            List.of(new CreateDailyMenuItemRequest(directDishId, null, 0, null, false, 1, true, true)),
            List.of(),
            null,
            List.of(),
            false,
            SalesListSelectionMode.EXCLUDE,
            List.of(new SalesListRuleDto("CATEGORY", catBId.toString()))
        );
        DailyMenuDto excludeMenu = dailyMenuPublicApi.createMenu(tenantId, excludeReq);
        assertThat(excludeMenu.selectionMode()).isEqualTo(SalesListSelectionMode.EXCLUDE);
        assertThat(excludeMenu.items()).hasSize(1);

        BranchServiceSessionDto excludeSession = dailyMenuPublicApi.configureServiceSession(
            tenantId,
            adminUserId,
            new ConfigureServiceSessionRequest(isolatedBranchId, "DAILY_MENU", excludeMenu.id(), Map.of(), List.of(), "Sesión Exclude Declarativa", List.of(excludeMenu.id()))
        );
        assertThat(excludeSession.shiftMenu().items())
            .extracting(ShiftMenuItemDto::dishId)
            .contains(newCatADishId)
            .doesNotContain(directDishId, serviceDishId, prepDishId);

        dailyMenuPublicApi.closeServiceSession(tenantId, excludeSession.id());
    }
}
