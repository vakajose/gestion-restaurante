package com.restaurant.app.modules.catalog;

import com.restaurant.app.core.common.domain.Branch;
import com.restaurant.app.core.common.domain.Tenant;
import com.restaurant.app.core.common.repository.BranchRepository;
import com.restaurant.app.core.common.repository.TenantRepository;
import com.restaurant.app.core.security.AppUser;
import com.restaurant.app.core.security.AppUserRepository;
import com.restaurant.app.core.security.JwtService;
import com.restaurant.app.core.security.SystemPermissions;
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

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class InventoryCatalogSyncIntegrationTest {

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

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
            .webAppContextSetup(context)
            .apply(springSecurity())
            .build();

        Tenant tenant = tenantRepository.save(new Tenant("Sync Tenant", "sync-" + UUID.randomUUID()));
        tenantId = tenant.getId();
        Branch branch = branchRepository.save(new Branch(tenantId, "Sucursal Sync", "America/La_Paz"));
        branchId = branch.getId();

        AppUser admin = new AppUser(
            tenantId,
            branchId,
            "admin_sync_" + UUID.randomUUID().toString().substring(0, 6),
            "admin.sync@test.com",
            "hash",
            "ADMIN_TENANT"
        );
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
    }

    @Test
    @DisplayName("Publicación masiva Inventario -> Catálogo es idempotente y exige precio > 0")
    void shouldPublishUnlinkedInventoryToCatalogIdempotently() throws Exception {
        // Crear categoría POS (menor sortOrder)
        MvcResult catRes = mockMvc.perform(post("/api/v1/catalog/categories")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"Bebidas","icon":"cup-hot","sortOrder":0,"codePrefix":"BEB"}
                    """))
            .andExpect(status().isCreated())
            .andReturn();
        String categoryId = objectMapper.readTree(catRes.getResponse().getContentAsString()).get("id").asText();

        // Crear artículo en Inventario sin publicar
        MvcResult invRes = mockMvc.perform(post("/api/v1/inventory/items")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "code":"AGUA-500",
                      "name":"Agua Mineral 500ml",
                      "unit":"UNIT",
                      "itemNature":"MERCHANDISE",
                      "initialStock":20,
                      "unitCost":3.5,
                      "catalogTarget":"INVENTORY_ONLY"
                    }
                    """))
            .andExpect(status().isCreated())
            .andReturn();
        String inventoryItemId = objectMapper.readTree(invRes.getResponse().getContentAsString()).get("id").asText();

        // Debe aparecer en unlinked-inventory
        mockMvc.perform(get("/api/v1/catalog/sync/unlinked-inventory")
                .header("Authorization", adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].inventoryItemId").value(inventoryItemId))
            .andExpect(jsonPath("$[0].code").value("AGUA-500"));

        // Rechaza línea con precio 0
        mockMvc.perform(post("/api/v1/catalog/sync/publish-from-inventory")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"branchId":"%s","items":[{"inventoryItemId":"%s","categoryId":"%s","salePrice":0}]}
                    """.formatted(branchId, inventoryItemId, categoryId)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.created").value(0))
            .andExpect(jsonPath("$.errors.length()").value(1));

        // Publica correctamente
        mockMvc.perform(post("/api/v1/catalog/sync/publish-from-inventory")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"branchId":"%s","items":[{"inventoryItemId":"%s","categoryId":"%s","salePrice":8.0}]}
                    """.formatted(branchId, inventoryItemId, categoryId)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.created").value(1))
            .andExpect(jsonPath("$.skipped").value(0))
            .andExpect(jsonPath("$.errors.length()").value(0));

        // Repetir la llamada es idempotente
        mockMvc.perform(post("/api/v1/catalog/sync/publish-from-inventory")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"branchId":"%s","items":[{"inventoryItemId":"%s","categoryId":"%s","salePrice":8.0}]}
                    """.formatted(branchId, inventoryItemId, categoryId)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.created").value(0))
            .andExpect(jsonPath("$.skipped").value(1));

        // Ya no aparece en unlinked-inventory
        mockMvc.perform(get("/api/v1/catalog/sync/unlinked-inventory")
                .header("Authorization", adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    @DisplayName("Vinculación masiva Catálogo -> Inventario excluye SERVICE y enlaza PHYSICAL_PRODUCT")
    void shouldLinkUnlinkedPhysicalCatalogItemsToInventory() throws Exception {
        MvcResult catRes = mockMvc.perform(post("/api/v1/catalog/categories")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"General","icon":"tag","sortOrder":0,"codePrefix":"GEN"}
                    """))
            .andExpect(status().isCreated())
            .andReturn();
        String categoryId = objectMapper.readTree(catRes.getResponse().getContentAsString()).get("id").asText();

        // Crear producto físico sin vínculo de inventario
        MvcResult dishRes = mockMvc.perform(post("/api/v1/catalog/dishes")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "categoryId":"%s",
                      "code":"PROT-01",
                      "name":"Proteína Barra",
                      "salePrice":15.0,
                      "itemType":"PHYSICAL_PRODUCT",
                      "inventoryStrategy":"COMMERCIAL_NO_INVENTORY"
                    }
                    """.formatted(categoryId)))
            .andExpect(status().isCreated())
            .andReturn();
        String dishId = objectMapper.readTree(dishRes.getResponse().getContentAsString()).get("id").asText();

        // Crear servicio (NO debe aparecer en unlinked-catalog)
        mockMvc.perform(post("/api/v1/catalog/dishes")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "categoryId":"%s",
                      "code":"PLAN-MENSUAL",
                      "name":"Plan Mensual",
                      "salePrice":200.0,
                      "itemType":"SERVICE",
                      "inventoryStrategy":"COMMERCIAL_NO_INVENTORY"
                    }
                    """.formatted(categoryId)))
            .andExpect(status().isCreated());

        // Verificar que solo aparece PROT-01
        MvcResult listRes = mockMvc.perform(get("/api/v1/catalog/sync/unlinked-catalog")
                .header("Authorization", adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].dishId").value(dishId))
            .andReturn();
        assertThat(listRes.getResponse().getContentAsString()).doesNotContain("PLAN-MENSUAL");

        // Enlazar a Inventario
        mockMvc.perform(post("/api/v1/catalog/sync/link-to-inventory")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"branchId":"%s","items":[{"dishId":"%s","unit":"UNIT","initialStock":5,"unitCost":9.0}]}
                    """.formatted(branchId, dishId)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.created").value(1))
            .andExpect(jsonPath("$.errors.length()").value(0));

        // Ya no aparece en unlinked-catalog
        mockMvc.perform(get("/api/v1/catalog/sync/unlinked-catalog")
                .header("Authorization", adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    @DisplayName("Alta masiva con publishToCatalog exige precio > 0 y publica en Catálogo al confirmar")
    void shouldValidateAndPublishBulkOnboardingToCatalog() throws Exception {
        mockMvc.perform(post("/api/v1/catalog/categories")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"Snacks","icon":"tag","sortOrder":0,"codePrefix":"SNK"}
                    """))
            .andExpect(status().isCreated());

        // Validación falla si publishToCatalog=true sin precio > 0
        mockMvc.perform(post("/api/v1/inventory/bulk-onboarding/validate")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "branchId":"%s",
                      "rows":[{
                        "rowNumber":1,
                        "code":"SNK-ZERO",
                        "name":"Barra Sin Precio",
                        "itemNature":"MERCHANDISE",
                        "unit":"UNIT",
                        "publishToCatalog":true,
                        "catalogSalePrice":0
                      }]
                    }
                    """.formatted(branchId)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.canCommit").value(false))
            .andExpect(jsonPath("$.rows[0].valid").value(false));

        // Commit exitoso con precio > 0 publica automáticamente en Catálogo
        String batchId = UUID.randomUUID().toString();
        mockMvc.perform(post("/api/v1/inventory/bulk-onboarding/commit")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "clientBatchId":"%s",
                      "branchId":"%s",
                      "rows":[{
                        "rowNumber":1,
                        "code":"SNK-OK",
                        "name":"Barra Energética",
                        "itemNature":"MERCHANDISE",
                        "unit":"UNIT",
                        "initialStock":10,
                        "unitCost":4.0,
                        "publishToCatalog":true,
                        "catalogCategory":"Snacks",
                        "catalogSalePrice":10.5
                      }]
                    }
                    """.formatted(batchId, branchId)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.createdItemsCount").value(1));

        // Ya está vinculado en Catálogo
        MvcResult dishesRes = mockMvc.perform(get("/api/v1/catalog/dishes")
                .header("Authorization", adminToken))
            .andExpect(status().isOk())
            .andReturn();
        JsonNode dishes = objectMapper.readTree(dishesRes.getResponse().getContentAsString());
        assertThat(dishes.toString()).contains("SNK-OK");
    }
}
