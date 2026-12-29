package com.restaurant.app.modules.company.internal;

import com.restaurant.app.core.common.domain.Branch;
import com.restaurant.app.core.common.domain.Tenant;
import com.restaurant.app.core.common.repository.BranchRepository;
import com.restaurant.app.core.common.repository.TenantRepository;
import com.restaurant.app.core.security.AppUser;
import com.restaurant.app.core.security.AppUserRepository;
import com.restaurant.app.core.security.JwtService;
import com.restaurant.app.core.security.SystemPermissions;
import com.restaurant.app.modules.catalog.api.CreateCategoryRequest;
import com.restaurant.app.modules.catalog.api.CreateDishRequest;
import com.restaurant.app.modules.inventory.api.CreateInventoryItemRequest;
import com.restaurant.app.modules.inventory.api.InventoryItemType;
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

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CentralRecycleBinAndRbacIntegrationTest {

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

    private MockMvc mockMvc;
    private UUID tenantId;
    private UUID branchId;
    private String adminToken;
    private String branchManagerToken;
    private String delegatedDeleteToken;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
            .webAppContextSetup(context)
            .apply(springSecurity())
            .build();

        Tenant tenant = tenantRepository.save(new Tenant("Recycle Bin Tenant", "recycle-" + UUID.randomUUID()));
        tenantId = tenant.getId();
        Branch branch = branchRepository.save(new Branch(tenantId, "Sucursal Papelera", "America/La_Paz"));
        branchId = branch.getId();

        AppUser admin = new AppUser(
            tenantId,
            branchId,
            "admin_papelera_" + UUID.randomUUID().toString().substring(0, 6),
            "admin.papelera@test.com",
            "hash",
            "ADMIN_TENANT"
        );
        admin.setFullName("Elena Admin");
        admin = appUserRepository.save(admin);
        adminToken = "Bearer " + jwtService.generateToken(
            admin.getId(),
            admin.getUsername(),
            "ADMIN_TENANT",
            tenantId,
            branchId,
            tenant.getSlug(),
            List.copyOf(SystemPermissions.ALL_PERMISSIONS)
        );

        branchManagerToken = "Bearer " + jwtService.generateToken(
            UUID.randomUUID(),
            "gerente_sin_delete",
            "BRANCH_MANAGER",
            tenantId,
            branchId,
            tenant.getSlug(),
            List.copyOf(SystemPermissions.getDefaultPermissionsForRole("BRANCH_MANAGER"))
        );

        delegatedDeleteToken = "Bearer " + jwtService.generateToken(
            UUID.randomUUID(),
            "supervisor_delegado",
            "CUSTOM_SUPERVISOR",
            tenantId,
            branchId,
            tenant.getSlug(),
            List.of(SystemPermissions.CATALOG_READ, SystemPermissions.CATALOG_WRITE, SystemPermissions.CATALOG_DELETE)
        );
    }

    @Test
    @DisplayName("TASK-1044: Permisos *:delete y company:recycle_bin solo pertenecen por defecto a ADMIN_TENANT / SUPERADMIN")
    void granularDeletePermissionsShouldOnlyBeAssignedToAdminsByDefault() {
        Set<String> expectedDeletePerms = Set.of(
            SystemPermissions.CATALOG_DELETE,
            SystemPermissions.INVENTORY_DELETE,
            SystemPermissions.CUSTOMERS_DELETE,
            SystemPermissions.SUBSCRIPTIONS_DELETE,
            SystemPermissions.STAFF_DELETE,
            SystemPermissions.SCHEDULING_DELETE,
            SystemPermissions.COMPENSATION_APPROVE,
            SystemPermissions.PRICING_DELETE,
            SystemPermissions.USERS_DELETE,
            SystemPermissions.ROLES_DELETE,
            SystemPermissions.REPORTING_DELETE,
            SystemPermissions.COMPANY_RECYCLE_BIN
        );

        assertThat(SystemPermissions.getDefaultPermissionsForRole("ADMIN_TENANT")).containsAll(expectedDeletePerms);
        assertThat(SystemPermissions.getDefaultPermissionsForRole("SUPERADMIN")).containsAll(expectedDeletePerms);
        assertThat(SystemPermissions.getDefaultPermissionsForRole("BRANCH_MANAGER")).doesNotContainAnyElementsOf(expectedDeletePerms);
        assertThat(SystemPermissions.getDefaultPermissionsForRole("CASHIER")).doesNotContainAnyElementsOf(expectedDeletePerms);
        assertThat(SystemPermissions.getDefaultPermissionsForRole("KITCHEN")).doesNotContainAnyElementsOf(expectedDeletePerms);
    }

    @Test
    @DisplayName("TASK-1044: BRANCH_MANAGER sin delegación recibe 403 al archivar o acceder a Papelera; rol con catalog:delete delegado puede archivar pero no ver Papelera")
    void shouldEnforceGranularDeleteAndRecycleBinPermissions() throws Exception {
        UUID categoryId = createCategory("Platos Fuertes", "PLF");
        UUID dishId = createDish(categoryId, "PLF-001", "Lomo Saltado");
        UUID itemId = createInventoryItem("INS-001", "Arroz Grano Largo");

        // 1. BRANCH_MANAGER sin permisos delegados -> 403 en DELETE y en /company/recycle-bin
        mockMvc.perform(delete("/api/v1/catalog/dishes/{id}", dishId)
                .header("Authorization", branchManagerToken))
            .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/v1/inventory/items/{id}", itemId)
                .header("Authorization", branchManagerToken))
            .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/company/recycle-bin")
                .header("Authorization", branchManagerToken))
            .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/company/recycle-bin/DISH/{id}/restore", dishId)
                .header("Authorization", branchManagerToken))
            .andExpect(status().isForbidden());

        // 2. Rol con catalog:delete delegado puede archivar vendible, pero sin company:recycle_bin recibe 403 en Papelera
        mockMvc.perform(delete("/api/v1/catalog/dishes/{id}", dishId)
                .header("Authorization", delegatedDeleteToken))
            .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/company/recycle-bin")
                .header("Authorization", delegatedDeleteToken))
            .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("TASK-1044: Papelera Centralizada lista registros archivados por módulo/búsqueda con autor y restaura en estado pausado")
    void shouldListCentralRecycleBinFilterByModuleAndRestorePaused() throws Exception {
        UUID categoryId = createCategory("Cafetería", "CAF");
        UUID dishId = createDish(categoryId, "CAF-010", "Capuchino Especial");
        UUID itemId = createInventoryItem("INV-200", "Café en Grano Arábica");

        mockMvc.perform(delete("/api/v1/catalog/dishes/{id}", dishId)
                .header("Authorization", adminToken))
            .andExpect(status().isNoContent());

        mockMvc.perform(delete("/api/v1/inventory/items/{id}", itemId)
                .header("Authorization", adminToken))
            .andExpect(status().isNoContent());

        // Listado completo centralizado
        mockMvc.perform(get("/api/v1/company/recycle-bin")
                .header("Authorization", adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[*].module", hasItem("CATALOG")))
            .andExpect(jsonPath("$[*].module", hasItem("INVENTORY")))
            .andExpect(jsonPath("$[*].deletedByName", hasItem("Elena Admin")))
            .andExpect(jsonPath("$[*].restorable", hasItem(true)));

        // Filtro por módulo y búsqueda textual
        mockMvc.perform(get("/api/v1/company/recycle-bin")
                .param("module", "CATALOG")
                .param("q", "Capuchino")
                .header("Authorization", adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].id").value(dishId.toString()))
            .andExpect(jsonPath("$[0].entityType").value("DISH"))
            .andExpect(jsonPath("$[0].moduleLabel").value("Catálogo"));

        // Restaurar desde la Papelera Centralizada -> regresa en estado pausado (isActive = false)
        mockMvc.perform(post("/api/v1/company/recycle-bin/DISH/{id}/restore", dishId)
                .header("Authorization", adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.restored").value(true))
            .andExpect(jsonPath("$.entityType").value("DISH"))
            .andExpect(jsonPath("$.id").value(dishId.toString()));

        mockMvc.perform(get("/api/v1/catalog/dishes/{id}", dishId)
                .header("Authorization", adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.isActive").value(false));

        // Ya no aparece en la Papelera (solo queda el ítem de Inventario)
        mockMvc.perform(get("/api/v1/company/recycle-bin")
                .header("Authorization", adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].id").value(itemId.toString()));
    }

    @Test
    @DisplayName("TASK-1044: Bloquea restauración desde Papelera con 409 Conflict si ya existe un registro activo con la misma clave única externa (prefijo de categoría)")
    void shouldBlockRestoreWhenExternalUniqueKeyCollidesWithNewActiveRecord() throws Exception {
        createCategory("Principal", "PRI");
        UUID archivedCatId = createCategory("Bebidas Original", "BEB");

        // Archivar categoría original
        mockMvc.perform(delete("/api/v1/catalog/categories/{id}", archivedCatId)
                .header("Authorization", adminToken))
            .andExpect(status().isNoContent());

        // Crear nueva categoría activa reutilizando el mismo prefijo externo "BEB"
        createCategory("Bebidas Nuevas", "BEB");

        // En Papelera debe reflejarse el conflicto de restauración
        mockMvc.perform(get("/api/v1/company/recycle-bin")
                .param("entityType", "CATEGORY")
                .header("Authorization", adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].id").value(archivedCatId.toString()))
            .andExpect(jsonPath("$[0].restorable").value(false))
            .andExpect(jsonPath("$[0].restoreConflictReason", containsString("BEB")));

        // Intentar restaurar rechaza con 409 Conflict
        mockMvc.perform(post("/api/v1/company/recycle-bin/CATEGORY/{id}/restore", archivedCatId)
                .header("Authorization", adminToken))
            .andExpect(status().isConflict());
    }

    private UUID createCategory(String name, String prefix) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/catalog/categories")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new CreateCategoryRequest(name, "tag", 1, prefix))))
            .andExpect(status().isCreated())
            .andReturn();
        JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
        return UUID.fromString(node.get("id").asString());
    }

    private UUID createDish(UUID categoryId, String code, String name) throws Exception {
        CreateDishRequest req = new CreateDishRequest(
            categoryId,
            branchId,
            code,
            name,
            null,
            new BigDecimal("35.00"),
            true,
            List.of()
        );
        MvcResult result = mockMvc.perform(post("/api/v1/catalog/dishes")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
            .andExpect(status().isCreated())
            .andReturn();
        JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
        return UUID.fromString(node.get("id").asString());
    }

    private UUID createInventoryItem(String code, String name) throws Exception {
        CreateInventoryItemRequest req = new CreateInventoryItemRequest(
            branchId,
            code,
            name,
            "kg",
            InventoryItemType.RAW,
            new BigDecimal("10.00"),
            new BigDecimal("5.00"),
            new BigDecimal("1.00"),
            true,
            null,
            null,
            null
        );
        MvcResult result = mockMvc.perform(post("/api/v1/inventory/items")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
            .andExpect(status().isCreated())
            .andReturn();
        JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
        return UUID.fromString(node.get("id").asString());
    }
}
