package com.restaurant.app.modules.catalog.internal;

import com.restaurant.app.core.common.domain.Branch;
import com.restaurant.app.core.common.domain.Tenant;
import com.restaurant.app.core.common.repository.BranchRepository;
import com.restaurant.app.core.common.repository.TenantRepository;
import com.restaurant.app.core.lifecycle.api.LifecycleExecutionRequest;
import com.restaurant.app.core.lifecycle.api.LifecycleResolutionStrategy;
import com.restaurant.app.core.security.AppUser;
import com.restaurant.app.core.security.AppUserRepository;
import com.restaurant.app.core.security.JwtService;
import com.restaurant.app.core.security.TenantContext;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.catalog.api.CatalogItemType;
import com.restaurant.app.modules.catalog.api.CourseType;
import com.restaurant.app.modules.catalog.api.CreateCategoryRequest;
import com.restaurant.app.modules.catalog.api.CreateComboItemRequest;
import com.restaurant.app.modules.catalog.api.CreateComboRequest;
import com.restaurant.app.modules.catalog.api.CreateDailyMenuItemRequest;
import com.restaurant.app.modules.catalog.api.CreateDailyMenuRequest;
import com.restaurant.app.modules.catalog.api.CreateDishRequest;
import com.restaurant.app.modules.catalog.api.CreateIngredientRequest;
import com.restaurant.app.modules.catalog.api.CreateModifierGroupRequest;
import com.restaurant.app.modules.catalog.api.CreateModifierRequest;
import com.restaurant.app.modules.catalog.api.DailyMenuPublicApi;
import com.restaurant.app.modules.catalog.api.DishDto;
import com.restaurant.app.modules.catalog.api.DishRecipeItemRequest;
import com.restaurant.app.modules.catalog.api.InventoryStrategy;
import com.restaurant.app.modules.catalog.api.PriceMode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class Wave1LifecycleExecutionIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private CatalogServiceImpl catalogService;

    @Autowired
    private DailyMenuPublicApi dailyMenuPublicApi;

    @Autowired
    private DishRepository dishRepository;

    @Autowired
    private ComboRepository comboRepository;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private BranchRepository branchRepository;

    @Autowired
    private AppUserRepository appUserRepository;

    @Autowired
    private JwtService jwtService;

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

        Tenant tenant = tenantRepository.save(new Tenant("Exec Test Tenant", "exec-" + UUID.randomUUID()));
        tenantId = tenant.getId();
        Branch branch = branchRepository.save(new Branch(tenantId, "Sucursal Exec", "America/La_Paz"));
        branchId = branch.getId();

        username = "exec_admin_" + UUID.randomUUID();
        AppUser user = appUserRepository.save(new AppUser(
            tenantId, branchId, username, "exec@test.com", "hash", "ADMIN_TENANT"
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
    @DisplayName("TASK-1027: Soft delete de vendible con PAUSE_STRICT_DEPENDENTS, consulta de Archivados y Restauración en estado pausado")
    void shouldSoftDeleteDishPauseComboArchiveAndRestorePausedWithImmutableSku() throws Exception {
        var cat = catalogService.createCategory(new CreateCategoryRequest("Principales", "utensils", 1));
        DishDto dish = catalogService.createDish(new CreateDishRequest(
            cat.id(), branchId, "PRI-100", "Churrasco Especial", null, new BigDecimal("70.00"), true, List.of()
        ));
        var combo = catalogService.createCombo(new CreateComboRequest(
            branchId, cat.id(), "CMB-100", "Combo Parrillero", null, new BigDecimal("85.00"),
            List.of(new CreateComboItemRequest("Corte", "FIXED", true, dish.id(), 1, 0, List.of()))
        ));

        // 1. Soft delete del vendible pausando el combo obligatorio dependiente
        LifecycleExecutionRequest execReq = new LifecycleExecutionRequest(
            LifecycleResolutionStrategy.PAUSE_STRICT_DEPENDENTS, null, null, null
        );
        mockMvc.perform(delete("/api/v1/catalog/dishes/{id}", dish.id())
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(execReq)))
            .andExpect(status().isNoContent());

        // El vendible desaparece de /dishes incluso con includeInactive=true
        mockMvc.perform(get("/api/v1/catalog/dishes")
                .param("branchId", branchId.toString())
                .param("includeInactive", "true")
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[*].dishId").value(not(hasItem(dish.id().toString()))));

        // El combo quedó pausado (isActive=false, deletedAt=null)
        Combo updatedCombo = comboRepository.findByIdAndTenantId(combo.id(), tenantId).orElseThrow();
        assertThat(updatedCombo.isActive()).isFalse();
        assertThat(updatedCombo.isDeleted()).isFalse();

        // El SKU PRI-100 sigue reservado (inmutable)
        mockMvc.perform(post("/api/v1/catalog/dishes")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new CreateDishRequest(
                    cat.id(), branchId, "PRI-100", "Otro Nombre", null, new BigDecimal("20.00"), true, List.of()
                ))))
            .andExpect(status().isConflict());

        // 2. Aparece en /catalog/archived
        mockMvc.perform(get("/api/v1/catalog/archived")
                .param("type", "DISH")
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[*].id").value(hasItem(dish.id().toString())));

        // 3. Restaurar -> vuelve con deletedAt=null e isActive=false (pausado)
        mockMvc.perform(post("/api/v1/catalog/dishes/{id}/restore", dish.id())
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.isActive").value(false))
            .andExpect(jsonPath("$.code").value("PRI-100"));

        Dish restored = dishRepository.findByIdAndTenantId(dish.id(), tenantId).orElseThrow();
        assertThat(restored.isDeleted()).isFalse();
        assertThat(restored.isActive()).isFalse();

        // 4. Reactivar mediante PATCH /status
        mockMvc.perform(patch("/api/v1/catalog/dishes/{id}/status", dish.id())
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"isActive\": true}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.isActive").value(true));
    }

    @Test
    @DisplayName("TASK-1027: Reasignar vendibles al eliminar categoría con REASSIGN_TO y restaurar categoría")
    void shouldReassignDishesWhenSoftDeletingCategory() throws Exception {
        var sourceCat = catalogService.createCategory(new CreateCategoryRequest("Origen", "tag", 1));
        var targetCat = catalogService.createCategory(new CreateCategoryRequest("Destino", "box", 2));
        DishDto dish = catalogService.createDish(new CreateDishRequest(
            sourceCat.id(), branchId, "ORI-1", "Plato Origen", null, new BigDecimal("30.00"), true, List.of()
        ));

        LifecycleExecutionRequest execReq = new LifecycleExecutionRequest(
            LifecycleResolutionStrategy.REASSIGN_TO, targetCat.id(), null, null
        );
        mockMvc.perform(delete("/api/v1/catalog/categories/{id}", sourceCat.id())
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(execReq)))
            .andExpect(status().isNoContent());

        Dish moved = dishRepository.findByIdAndTenantId(dish.id(), tenantId).orElseThrow();
        assertThat(moved.getCategoryId()).isEqualTo(targetCat.id());

        mockMvc.perform(get("/api/v1/catalog/archived")
                .param("type", "CATEGORY")
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[*].id").value(hasItem(sourceCat.id().toString())));
    }

    @Test
    @DisplayName("TASK-1027: Soft delete de materia prima con DETACH_AND_CONTINUE y propagación opcional a inventario + restore")
    void shouldSoftDeleteIngredientPropagateToInventoryAndRestore() throws Exception {
        var cat = catalogService.createCategory(new CreateCategoryRequest("Panadería", "bread", 1));
        var ing = catalogService.createIngredient(new CreateIngredientRequest(
            "Levadura Fresca", "GRAM", new BigDecimal("100"), true, "RAW-LEV-1"
        ));
        DishDto bread = catalogService.createDish(new CreateDishRequest(
            cat.id(), branchId, "PAN-1", "Pan Artesanal", null, new BigDecimal("12.00"), true,
            List.of(), InventoryStrategy.RECIPE_BOM_STRICT, null, null, CatalogItemType.PHYSICAL_PRODUCT
        ));
        catalogService.setDishRecipe(bread.id(), List.of(new DishRecipeItemRequest(ing.id(), new BigDecimal("20"))));

        LifecycleExecutionRequest execReq = new LifecycleExecutionRequest(
            LifecycleResolutionStrategy.DETACH_AND_CONTINUE, null, null, true
        );
        mockMvc.perform(delete("/api/v1/catalog/ingredients/{id}", ing.id())
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(execReq)))
            .andExpect(status().isNoContent());

        // La receta quedó limpia (vía HTTP para no depender de ThreadLocal tras MockMvc)
        mockMvc.perform(get("/api/v1/catalog/dishes/{id}/recipe", bread.id())
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items").isEmpty());

        // El ítem de inventario vinculado quedó archivado
        mockMvc.perform(get("/api/v1/inventory/items/archived")
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[*].id").value(hasItem(ing.inventoryItemId().toString())));

        // Restaurar el ítem de inventario lo deja pausado (isActive=false)
        mockMvc.perform(post("/api/v1/inventory/items/{id}/restore", ing.inventoryItemId())
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.isActive").value(false));
    }

    @Test
    @DisplayName("TASK-1027: Soft delete de Combo, Lista de Ventas y Grupo de Modificadores aparecen en Archivados")
    void shouldArchiveComboMenuAndModifierGroup() throws Exception {
        var cat = catalogService.createCategory(new CreateCategoryRequest("General", "box", 1));
        DishDto d1 = catalogService.createDish(new CreateDishRequest(
            cat.id(), branchId, "GEN-1", "Producto 1", null, new BigDecimal("15.00"), true, List.of()
        ));
        var combo = catalogService.createCombo(new CreateComboRequest(
            branchId, cat.id(), "CMB-200", "Combo 200", null, new BigDecimal("25.00"),
            List.of(new CreateComboItemRequest("Item", "FIXED", true, d1.id(), 1, 0, List.of()))
        ));
        var menu = dailyMenuPublicApi.createMenu(tenantId, new CreateDailyMenuRequest(
            branchId, "Menú Especial", null, "TUESDAY", PriceMode.INDIVIDUAL_ITEMS, null, true,
            List.of(new CreateDailyMenuItemRequest(d1.id(), CourseType.MAIN, 10, null, false, 1))
        ));
        var modGroup = catalogService.createModifierGroup(tenantId, new CreateModifierGroupRequest(
            "Salsas", 0, 2, false, List.of(new CreateModifierRequest("Picante", BigDecimal.ZERO, null, null, 0))
        ));

        mockMvc.perform(delete("/api/v1/catalog/combos/{id}", combo.id()).header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/v1/catalog/menus/{id}", menu.id()).header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/v1/catalog/modifier-groups/{id}", modGroup.id()).header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/catalog/archived").header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[*].id").value(hasItem(combo.id().toString())))
            .andExpect(jsonPath("$[*].id").value(hasItem(menu.id().toString())))
            .andExpect(jsonPath("$[*].id").value(hasItem(modGroup.id().toString())));
    }

    @Test
    @DisplayName("TASK-1027: Pausar vendible vía PATCH /status mantiene registro visible con includeInactive=true y pausa combo estricto")
    void shouldPauseDishWithoutArchivingAndPauseStrictCombo() throws Exception {
        var cat = catalogService.createCategory(new CreateCategoryRequest("Pausables", "pause", 1));
        DishDto dish = catalogService.createDish(new CreateDishRequest(
            cat.id(), branchId, "PAU-1", "Plato Temporal", null, new BigDecimal("28.00"), true, List.of()
        ));
        var combo = catalogService.createCombo(new CreateComboRequest(
            branchId, cat.id(), "CMB-PAU-1", "Combo Temporal", null, new BigDecimal("35.00"),
            List.of(new CreateComboItemRequest("Base", "FIXED", true, dish.id(), 1, 0, List.of()))
        ));

        String body = objectMapper.writeValueAsString(java.util.Map.of(
            "isActive", false,
            "execution", new LifecycleExecutionRequest(LifecycleResolutionStrategy.PAUSE_STRICT_DEPENDENTS, null, null, null)
        ));

        mockMvc.perform(patch("/api/v1/catalog/dishes/{id}/status", dish.id())
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.isActive").value(false));

        // Sigue apareciendo en catálogo admin (includeInactive=true) con isActive=false, pero NO en Archivados
        mockMvc.perform(get("/api/v1/catalog/dishes")
                .param("branchId", branchId.toString())
                .param("includeInactive", "true")
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.dishId=='" + dish.id() + "')].isActive").value(hasItem(false)));

        mockMvc.perform(get("/api/v1/catalog/archived").header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[*].id").value(not(hasItem(dish.id().toString()))));

        Combo pausedCombo = comboRepository.findByIdAndTenantId(combo.id(), tenantId).orElseThrow();
        assertThat(pausedCombo.isActive()).isFalse();
        assertThat(pausedCombo.isDeleted()).isFalse();
    }
}
