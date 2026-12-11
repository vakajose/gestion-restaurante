package com.restaurant.app.modules.catalog.internal;

import com.restaurant.app.core.common.domain.Branch;
import com.restaurant.app.core.common.domain.Tenant;
import com.restaurant.app.core.common.repository.BranchRepository;
import com.restaurant.app.core.common.repository.TenantRepository;
import com.restaurant.app.core.security.AppUser;
import com.restaurant.app.core.security.AppUserRepository;
import com.restaurant.app.core.security.JwtService;
import com.restaurant.app.core.security.TenantContext;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.catalog.api.CatalogItemType;
import com.restaurant.app.modules.catalog.api.CreateCategoryRequest;
import com.restaurant.app.modules.catalog.api.CreateComboItemOptionRequest;
import com.restaurant.app.modules.catalog.api.CreateComboItemRequest;
import com.restaurant.app.modules.catalog.api.CreateComboRequest;
import com.restaurant.app.modules.catalog.api.CreateDishRequest;
import com.restaurant.app.modules.catalog.api.CreateIngredientRequest;
import com.restaurant.app.modules.catalog.api.CreateModifierGroupRequest;
import com.restaurant.app.modules.catalog.api.CreateModifierRequest;
import com.restaurant.app.modules.catalog.api.DailyMenuPublicApi;
import com.restaurant.app.modules.catalog.api.DishDto;
import com.restaurant.app.modules.catalog.api.DishRecipeItemRequest;
import com.restaurant.app.modules.catalog.api.InventoryStrategy;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class Wave1LifecycleImpactTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private CatalogServiceImpl catalogService;

    @Autowired
    private DailyMenuPublicApi dailyMenuPublicApi;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private BranchRepository branchRepository;

    @Autowired
    private AppUserRepository appUserRepository;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private EntityManager entityManager;

    private MockMvc mockMvc;
    private UUID tenantId;
    private UUID branchId;
    private UUID userId;
    private String username;
    private String jwtToken;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
            .webAppContextSetup(context)
            .apply(springSecurity())
            .build();

        Tenant tenant = tenantRepository.save(new Tenant("Impact Test Tenant", "imp-" + UUID.randomUUID()));
        tenantId = tenant.getId();
        Branch branch = branchRepository.save(new Branch(tenantId, "Sucursal Impacto", "America/La_Paz"));
        branchId = branch.getId();

        username = "imp_admin_" + UUID.randomUUID();
        AppUser user = appUserRepository.save(new AppUser(
            tenantId, branchId, username, "imp@test.com", "hash", "ADMIN_TENANT"
        ));
        userId = user.getId();
        jwtToken = jwtService.generateToken(user);
        TenantContextHolder.set(new TenantContext(tenantId, branchId, userId, username, "ADMIN_TENANT"));
    }

    @AfterEach
    void tearDown() {
        TenantContextHolder.clear();
    }

    @Test
    @DisplayName("TASK-1026: Evaluar impacto de vendible sobre Combo FIXED (STRICT), Combo CHOICE (COMPATIBLE), Promoción y Trigger Gym")
    void shouldEvaluateDishImpactAcrossCombosPromotionsAndSubscriptions() throws Exception {
        var cat = catalogService.createCategory(new CreateCategoryRequest("Principales", "utensils", 1));
        DishDto d1 = catalogService.createDish(new CreateDishRequest(
            cat.id(), branchId, "PRI-1", "Burger Clásica", null, new BigDecimal("35.00"), true, List.of()
        ));
        DishDto d2 = catalogService.createDish(new CreateDishRequest(
            cat.id(), branchId, "PRI-2", "Burger Pollo", null, new BigDecimal("32.00"), true, List.of()
        ));
        DishDto d3 = catalogService.createDish(new CreateDishRequest(
            cat.id(), branchId, "PRI-3", "Papas Fritas", null, new BigDecimal("15.00"), true, List.of()
        ));

        // Combo 1: FIXED obligatorio con d1 -> STRICT
        var fixedCombo = catalogService.createCombo(new CreateComboRequest(
            branchId, cat.id(), "CMB-1", "Combo Clásico Fijo", null, new BigDecimal("45.00"),
            List.of(new CreateComboItemRequest("Principal", "FIXED", true, d1.id(), 1, 0, List.of()))
        ));

        // Combo 2: CHOICE con d1 y d2 (minSelections=1) -> COMPATIBLE (queda d2)
        var choiceCombo = catalogService.createCombo(new CreateComboRequest(
            branchId, cat.id(), "CMB-2", "Combo Elección", null, new BigDecimal("48.00"),
            List.of(new CreateComboItemRequest(
                "Elige Burger", "CHOICE", true, null, 1, 0,
                List.of(
                    new CreateComboItemOptionRequest(d1.id(), BigDecimal.ZERO, true),
                    new CreateComboItemOptionRequest(d2.id(), BigDecimal.ZERO, false)
                ),
                "SPECIFIC_OPTIONS", null, null, 1, 1
            ))
        ));

        // Promoción target d1 -> COMPATIBLE
        UUID promoId = UUID.randomUUID();
        jdbcTemplate.update(
            "INSERT INTO promotions (id, tenant_id, name, discount_type, discount_value, scope, target_dish_id, application_mode, is_active, created_at, version) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
            promoId, tenantId, "Promo Burger", "PERCENTAGE", new BigDecimal("10.00"), "DISH", d1.id(), "AUTOMATIC", true, Instant.now(), 0L
        );

        // Plan Gym + Trigger d1 -> STRICT
        UUID planId = UUID.randomUUID();
        jdbcTemplate.update(
            "INSERT INTO membership_plans (id, tenant_id, name, plan_mode, branch_scope, allowed_days_mask, allow_freeze, max_freeze_days, selection_priority, is_active, created_at, updated_at, version) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
            planId, tenantId, "Plan VIP Burger", "DURATION", "ALL_BRANCHES", "MON,TUE,WED,THU,FRI,SAT,SUN", false, 0, 10, true, Instant.now(), Instant.now(), 0L
        );
        jdbcTemplate.update(
            "INSERT INTO membership_plan_triggers (id, tenant_id, plan_id, trigger_source, catalog_item_id, catalog_item_kind, quantity_multiplier, is_active, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
            UUID.randomUUID(), tenantId, planId, "CATALOG_ITEM", d1.id(), "DISH", 1, true, Instant.now()
        );

        mockMvc.perform(get("/api/v1/catalog/dishes/{id}/lifecycle-impact", d1.id())
                .param("action", "DELETE")
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.canProceed").value(true))
            .andExpect(jsonPath("$.strictDependents[*].entityName").value(hasItem(fixedCombo.name())))
            .andExpect(jsonPath("$.strictDependents[*].entityName").value(hasItem("Plan VIP Burger")))
            .andExpect(jsonPath("$.compatibleDependents[*].entityName").value(hasItem(choiceCombo.name())))
            .andExpect(jsonPath("$.compatibleDependents[*].entityName").value(hasItem("Promo Burger")))
            .andExpect(jsonPath("$.availableResolutions[*].strategy").value(hasItem("PAUSE_STRICT_DEPENDENTS")));
    }

    @Test
    @DisplayName("TASK-1026: Evaluar grupo de modificadores obligatorio vs opcional")
    void shouldDistinguishRequiredVsOptionalModifierGroups() throws Exception {
        var cat = catalogService.createCategory(new CreateCategoryRequest("Cafés", "coffee", 1));
        DishDto coffee = catalogService.createDish(new CreateDishRequest(
            cat.id(), branchId, "CAF-1", "Latte", null, new BigDecimal("18.00"), true, List.of()
        ));

        var reqGroup = catalogService.createModifierGroup(tenantId, new CreateModifierGroupRequest(
            "Tipo de Leche", 1, 1, true, List.of(new CreateModifierRequest("Entera", BigDecimal.ZERO, null, null, 0))
        ));
        var optGroup = catalogService.createModifierGroup(tenantId, new CreateModifierGroupRequest(
            "Siropes", 0, 2, false, List.of(new CreateModifierRequest("Vainilla", new BigDecimal("4.00"), null, null, 0))
        ));
        catalogService.assignModifierGroupsToDish(tenantId, coffee.id(), List.of(reqGroup.id(), optGroup.id()));

        mockMvc.perform(get("/api/v1/catalog/modifier-groups/{id}/lifecycle-impact", reqGroup.id())
                .param("action", "DELETE")
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.strictDependents[*].entityName").value(hasItem("Latte")));

        mockMvc.perform(get("/api/v1/catalog/modifier-groups/{id}/lifecycle-impact", optGroup.id())
                .param("action", "DELETE")
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.strictDependents", hasSize(0)))
            .andExpect(jsonPath("$.compatibleDependents[*].entityName").value(hasItem("Latte")));
    }

    @Test
    @DisplayName("TASK-1026: Evaluar última categoría bloqueada y categoría con vendibles con REASSIGN_TO")
    void shouldBlockLastCategoryAndOfferReassignForPopulatedCategory() throws Exception {
        var cat1 = catalogService.createCategory(new CreateCategoryRequest("Única", "tag", 1));

        mockMvc.perform(get("/api/v1/catalog/categories/{id}/lifecycle-impact", cat1.id())
                .param("action", "DELETE")
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.canProceed").value(false))
            .andExpect(jsonPath("$.blockers", hasSize(1)));

        TenantContextHolder.set(new TenantContext(tenantId, branchId, userId, username, "ADMIN_TENANT"));
        catalogService.createCategory(new CreateCategoryRequest("Destino", "box", 2));
        catalogService.createDish(new CreateDishRequest(
            cat1.id(), branchId, "UNI-1", "Item 1", null, new BigDecimal("10.00"), true, List.of()
        ));

        mockMvc.perform(get("/api/v1/catalog/categories/{id}/lifecycle-impact", cat1.id())
                .param("action", "DELETE")
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.canProceed").value(true))
            .andExpect(jsonPath("$.strictDependents[*].entityName").value(hasItem("Item 1")))
            .andExpect(jsonPath("$.availableResolutions[*].strategy").value(hasItem("REASSIGN_TO")));
    }

    @Test
    @DisplayName("TASK-1026: Evaluar relación bidireccional Ingredient <-> InventoryItem con stock y receta BOM")
    void shouldEvaluateBidirectionalIngredientAndInventoryItemImpact() throws Exception {
        var cat = catalogService.createCategory(new CreateCategoryRequest("Elaborados", "chef", 1));
        var ing = catalogService.createIngredient(new CreateIngredientRequest(
            "Harina 000", "KG", new BigDecimal("5.00"), true, "RAW-HAR-1"
        ));
        DishDto pizza = catalogService.createDish(new CreateDishRequest(
            cat.id(), branchId, "PIZ-1", "Pizza Masa Madre", null, new BigDecimal("65.00"), true,
            List.of(), InventoryStrategy.RECIPE_BOM_STRICT, null, null, CatalogItemType.PHYSICAL_PRODUCT
        ));
        catalogService.setDishRecipe(pizza.id(), List.of(new DishRecipeItemRequest(ing.id(), new BigDecimal("0.35"))));

        // Ajustar stock en branch_stock para el inventoryItem vinculado (si no existe fila aún, insertarla)
        int updatedRows = jdbcTemplate.update(
            "UPDATE branch_stock SET current_quantity = ?, inventory_item_id = ? WHERE tenant_id = ? AND branch_id = ? AND ingredient_id = ?",
            new BigDecimal("12.0000"), ing.inventoryItemId(), tenantId, branchId, ing.id()
        );
        if (updatedRows == 0) {
            jdbcTemplate.update(
                "INSERT INTO branch_stock (id, tenant_id, branch_id, ingredient_id, inventory_item_id, current_quantity, average_unit_cost, last_updated, version) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                UUID.randomUUID(), tenantId, branchId, ing.id(), ing.inventoryItemId(), new BigDecimal("12.0000"), new BigDecimal("8.5000"), Instant.now(), 0L
            );
        }
        entityManager.flush();
        entityManager.clear();

        mockMvc.perform(get("/api/v1/catalog/ingredients/{id}/lifecycle-impact", ing.id())
                .param("action", "DELETE")
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.hasLinkedInventory").value(true))
            .andExpect(jsonPath("$.strictDependents[*].entityName").value(hasItem("Pizza Masa Madre")))
            .andExpect(jsonPath("$.warnings", hasSize(1)));

        mockMvc.perform(get("/api/v1/inventory/items/{id}/lifecycle-impact", ing.inventoryItemId())
                .param("action", "DELETE")
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.strictDependents[*].entityName").value(hasItem("Pizza Masa Madre")))
            .andExpect(jsonPath("$.warnings", hasSize(1)));
    }

    @Test
    @DisplayName("TASK-1026: Evaluar bloqueo en lista Catálogo Completo")
    void shouldBlockFullCatalogDailyMenuDeletion() throws Exception {
        var fullMenu = dailyMenuPublicApi.ensureFullCatalogMenu(tenantId, branchId);

        mockMvc.perform(get("/api/v1/catalog/menus/{id}/lifecycle-impact", fullMenu.id())
                .param("action", "DELETE")
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.canProceed").value(false))
            .andExpect(jsonPath("$.blockers", hasSize(1)));
    }
}
