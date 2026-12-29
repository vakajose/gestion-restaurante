package com.restaurant.app.modules.inventory;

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
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class InventoryCategoryIntegrationTest {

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

        Tenant tenant = tenantRepository.save(new Tenant("Inv Cat Tenant", "inv-cat-" + UUID.randomUUID()));
        tenantId = tenant.getId();
        Branch branch = branchRepository.save(new Branch(tenantId, "Sucursal Principal", "America/La_Paz"));
        branchId = branch.getId();

        AppUser admin = new AppUser(
            tenantId,
            branchId,
            "admin_cat_" + UUID.randomUUID().toString().substring(0, 6),
            "admin.cat@test.com",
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
    @DisplayName("Siembra idempotente de raíces 10/20/30, creación jerárquica, herencia y rechazo de ciclos/profundidad > 5")
    void shouldSeedDefaultsEnforceTreeDepthDetectCyclesAndInheritPolicies() throws Exception {
        // 1. Al consultar categorías por primera vez, el seeder crea 10, 20, 30 de forma idempotente
        MvcResult list1 = mockMvc.perform(get("/api/v1/inventory/categories")
                .header("Authorization", adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[*].code", hasItems("10", "20", "30")))
            .andReturn();

        JsonNode cats1 = objectMapper.readTree(list1.getResponse().getContentAsString());
        UUID root20Id = null;
        UUID root10Id = null;
        for (JsonNode n : cats1) {
            if ("20".equals(n.get("code").asText())) {
                root20Id = UUID.fromString(n.get("id").asText());
            } else if ("10".equals(n.get("code").asText())) {
                root10Id = UUID.fromString(n.get("id").asText());
            }
        }
        assertThat(root20Id).isNotNull();
        assertThat(root10Id).isNotNull();

        // Segunda consulta idempotente: no duplica raíces
        mockMvc.perform(get("/api/v1/inventory/categories")
                .header("Authorization", adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(cats1.size())));

        // 2. Crear subcategoría nivel 1 bajo 20 con políticas explícitas
        MvcResult childRes = mockMvc.perform(post("/api/v1/inventory/categories")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "parentId": "%s",
                        "code": "20-01",
                        "name": "Perecederos",
                        "defaultTrackLots": true,
                        "defaultTrackExpiration": true,
                        "defaultExpiryAlertDays": 10,
                        "skuPrefix": "PER"
                    }
                    """, root20Id)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.depth").value(1))
            .andExpect(jsonPath("$.effectiveItemNature").value("RAW_MATERIAL"))
            .andExpect(jsonPath("$.effectiveTrackLots").value(true))
            .andExpect(jsonPath("$.effectiveTrackExpiration").value(true))
            .andExpect(jsonPath("$.effectiveExpiryAlertDays").value(10))
            .andReturn();
        UUID childId = UUID.fromString(objectMapper.readTree(childRes.getResponse().getContentAsString()).get("id").asText());

        // 3. Crear subcategoría nivel 2 (Lácteos) heredando políticas de Perecederos
        MvcResult grandChildRes = mockMvc.perform(post("/api/v1/inventory/categories")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "parentId": "%s",
                        "code": "20-01-01",
                        "name": "Lácteos"
                    }
                    """, childId)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.depth").value(2))
            .andReturn();
        UUID grandChildId = UUID.fromString(objectMapper.readTree(grandChildRes.getResponse().getContentAsString()).get("id").asText());
        assertThat(objectMapper.readTree(grandChildRes.getResponse().getContentAsString()).get("materializedPath").asText())
            .isEqualTo("/" + root20Id + "/" + childId + "/" + grandChildId + "/");
        assertThat(objectMapper.readTree(grandChildRes.getResponse().getContentAsString()).get("effectiveTrackLots").asBoolean())
            .isTrue();
        assertThat(objectMapper.readTree(grandChildRes.getResponse().getContentAsString()).get("effectiveExpiryAlertDays").asInt())
            .isEqualTo(10);

        // 4. Profundidad hasta 5 permitida, profundidad 6 rechazada (400 Bad Request)
        UUID currentParent = grandChildId; // depth 2
        for (int depth = 3; depth <= 5; depth++) {
            MvcResult r = mockMvc.perform(post("/api/v1/inventory/categories")
                    .header("Authorization", adminToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(String.format("""
                        {
                            "parentId": "%s",
                            "code": "LVL-%d",
                            "name": "Nivel %d"
                        }
                        """, currentParent, depth, depth)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.depth").value(depth))
                .andReturn();
            currentParent = UUID.fromString(objectMapper.readTree(r.getResponse().getContentAsString()).get("id").asText());
        }

        mockMvc.perform(post("/api/v1/inventory/categories")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "parentId": "%s",
                        "code": "LVL-6",
                        "name": "Nivel 6 Excedido"
                    }
                    """, currentParent)))
            .andExpect(status().isBadRequest());

        // 5. Detección de ciclos: no se puede mover childId debajo de grandChildId -> 422
        mockMvc.perform(put("/api/v1/inventory/categories/" + childId)
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "parentId": "%s",
                        "code": "20-01",
                        "name": "Perecederos"
                    }
                    """, grandChildId)))
            .andExpect(status().isUnprocessableEntity());

        // 6. Mover Lácteos (grandChildId) directamente bajo root10Id actualiza su materializedPath y sus descendientes
        mockMvc.perform(put("/api/v1/inventory/categories/" + grandChildId)
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "parentId": "%s",
                        "code": "20-01-01",
                        "name": "Lácteos Reubicados"
                    }
                    """, root10Id)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.depth").value(1))
            .andExpect(jsonPath("$.materializedPath").value("/" + root10Id + "/" + grandChildId + "/"));
    }

    @Test
    @DisplayName("Filtrado por subárbol en /items?categoryId, ciclo de vida ADR-0039 (impacto, reasignación, Papelera y restauración)")
    void shouldFilterItemsBySubtreeAndSupportLifecycleReassignAndRecycleBin() throws Exception {
        MvcResult listRes = mockMvc.perform(get("/api/v1/inventory/categories")
                .header("Authorization", adminToken))
            .andExpect(status().isOk())
            .andReturn();
        UUID root20Id = null;
        for (JsonNode n : objectMapper.readTree(listRes.getResponse().getContentAsString())) {
            if ("20".equals(n.get("code").asText())) {
                root20Id = UUID.fromString(n.get("id").asText());
            }
        }
        assertThat(root20Id).isNotNull();

        // Crear 2 subcategorías hermanas bajo 20: Carnes y Alternativa
        MvcResult catARes = mockMvc.perform(post("/api/v1/inventory/categories")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "parentId": "%s",
                        "code": "CARNES",
                        "name": "Carnes"
                    }
                    """, root20Id)))
            .andExpect(status().isCreated())
            .andReturn();
        UUID carnesId = UUID.fromString(objectMapper.readTree(catARes.getResponse().getContentAsString()).get("id").asText());

        MvcResult catBRes = mockMvc.perform(post("/api/v1/inventory/categories")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "parentId": "%s",
                        "code": "PROTEINAS",
                        "name": "Proteínas"
                    }
                    """, root20Id)))
            .andExpect(status().isCreated())
            .andReturn();
        UUID proteinasId = UUID.fromString(objectMapper.readTree(catBRes.getResponse().getContentAsString()).get("id").asText());

        // Subcategoría hija de Carnes
        MvcResult subCatRes = mockMvc.perform(post("/api/v1/inventory/categories")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "parentId": "%s",
                        "code": "RES",
                        "name": "Cortes de Res"
                    }
                    """, carnesId)))
            .andExpect(status().isCreated())
            .andReturn();
        UUID resId = UUID.fromString(objectMapper.readTree(subCatRes.getResponse().getContentAsString()).get("id").asText());

        // Crear artículo en subcategoría RES
        MvcResult itemRes = mockMvc.perform(post("/api/v1/inventory/items")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "branchId": "%s",
                        "categoryId": "%s",
                        "code": "LOMO-01",
                        "name": "Lomo Fino",
                        "unit": "KG",
                        "baseUnitCost": 45.00
                    }
                    """, branchId, resId)))
            .andExpect(status().isCreated())
            .andReturn();
        UUID itemId = UUID.fromString(objectMapper.readTree(itemRes.getResponse().getContentAsString()).get("id").asText());

        // Filtrar ítems por categoría padre (Carnes) debe incluir el ítem de su hija (RES)
        mockMvc.perform(get("/api/v1/inventory/items")
                .param("categoryId", carnesId.toString())
                .header("Authorization", adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[*].id", hasItem(itemId.toString())));

        // Evaluar impacto de eliminar Carnes -> reporta subcategoría hija RES como dependiente estricto
        mockMvc.perform(get("/api/v1/inventory/categories/" + carnesId + "/lifecycle-impact")
                .header("Authorization", adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.strictDependents", hasSize(1)));

        // Eliminar sin resolución falla (422)
        mockMvc.perform(delete("/api/v1/inventory/categories/" + carnesId)
                .header("Authorization", adminToken))
            .andExpect(status().isUnprocessableEntity());

        // Eliminar reasignando hacia Proteínas
        mockMvc.perform(delete("/api/v1/inventory/categories/" + carnesId)
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "resolution": "REASSIGN_TO",
                        "targetCategoryId": "%s"
                    }
                    """, proteinasId)))
            .andExpect(status().isNoContent());

        // Subcategoría RES ahora cuelga de Proteínas
        mockMvc.perform(get("/api/v1/inventory/items")
                .param("categoryId", proteinasId.toString())
                .header("Authorization", adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[*].id", hasItem(itemId.toString())));

        // Carnes aparece en Papelera Centralizada bajo INVENTORY_CATEGORY
        mockMvc.perform(get("/api/v1/company/recycle-bin")
                .param("entityType", "INVENTORY_CATEGORY")
                .header("Authorization", adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[*].id", hasItem(carnesId.toString())));

        // Restaurar desde Papelera Centralizada -> regresa en estado pausado (isActive = false)
        mockMvc.perform(post("/api/v1/company/recycle-bin/INVENTORY_CATEGORY/{id}/restore", carnesId)
                .header("Authorization", adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.restored").value(true));

        mockMvc.perform(get("/api/v1/inventory/categories/" + carnesId)
                .header("Authorization", adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.isActive").value(false));
    }
}
