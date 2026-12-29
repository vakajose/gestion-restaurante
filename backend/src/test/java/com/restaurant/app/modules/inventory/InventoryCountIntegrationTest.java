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

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class InventoryCountIntegrationTest {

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

        Tenant tenant = tenantRepository.save(new Tenant("Count Tenant", "count-" + UUID.randomUUID()));
        tenantId = tenant.getId();
        Branch branch = branchRepository.save(new Branch(tenantId, "Sucursal Conteo", "America/La_Paz"));
        branchId = branch.getId();

        AppUser admin = new AppUser(
            tenantId,
            branchId,
            "admin_cnt_" + UUID.randomUUID().toString().substring(0, 6),
            "admin.cnt@test.com",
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
    @DisplayName("Preview calcula varianzas en DRAFT, apply ajusta atómicamente vía StockLedgerEngine y rechaza doble apply con 409")
    void shouldPreviewApplyAndRejectDoubleApplyOnPhysicalCount() throws Exception {
        // Item A: stock inicial 10 a costo 5.00
        MvcResult itemARes = mockMvc.perform(post("/api/v1/inventory/items")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "branchId": "%s",
                        "code": "CNT-A",
                        "name": "Carbón Vegetal",
                        "unit": "KG",
                        "itemNature": "OPERATIONAL_SUPPLY",
                        "baseUnitCost": 5.00,
                        "currentStock": 10
                    }
                    """, branchId)))
            .andExpect(status().isCreated())
            .andReturn();
        UUID itemAId = UUID.fromString(objectMapper.readTree(itemARes.getResponse().getContentAsString()).get("id").asText());

        // Item B: stock inicial 20 a costo 2.00
        MvcResult itemBRes = mockMvc.perform(post("/api/v1/inventory/items")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "branchId": "%s",
                        "code": "CNT-B",
                        "name": "Servilletas Paquete",
                        "unit": "UND",
                        "itemNature": "OPERATIONAL_SUPPLY",
                        "baseUnitCost": 2.00,
                        "currentStock": 20
                    }
                    """, branchId)))
            .andExpect(status().isCreated())
            .andReturn();
        UUID itemBId = UUID.fromString(objectMapper.readTree(itemBRes.getResponse().getContentAsString()).get("id").asText());

        // 1. Preview: Item A contado=7 (-3 -> -15.00), Item B contado=23 (+3 -> +6.00) -> varianza neta = -9.00
        MvcResult previewRes = mockMvc.perform(post("/api/v1/inventory/counts/preview")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "branchId": "%s",
                        "notes": "Conteo semanal parrilla",
                        "lines": [
                            { "inventoryItemId": "%s", "countedQuantity": 7, "notes": "Merma uso" },
                            { "inventoryItemId": "%s", "countedQuantity": 23, "notes": "Sobrante" }
                        ]
                    }
                    """, branchId, itemAId, itemBId)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("DRAFT"))
            .andExpect(jsonPath("$.sessionCode", startsWith("CNT-")))
            .andExpect(jsonPath("$.totalItemsCounted").value(2))
            .andExpect(jsonPath("$.totalVarianceValue").value(-9.0))
            .andExpect(jsonPath("$.lines", hasSize(2)))
            .andReturn();

        JsonNode previewJson = objectMapper.readTree(previewRes.getResponse().getContentAsString());
        UUID sessionId = UUID.fromString(previewJson.get("id").asText());

        // 2. Apply -> cambia a APPLIED y actualiza stock de A a 7 y de B a 23
        mockMvc.perform(post("/api/v1/inventory/counts/apply")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "sessionId": "%s"
                    }
                    """, sessionId)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("APPLIED"))
            .andExpect(jsonPath("$.lines[0].kardexMovementId").isNotEmpty())
            .andExpect(jsonPath("$.lines[1].kardexMovementId").isNotEmpty());

        mockMvc.perform(get("/api/v1/inventory/items/" + itemAId)
                .header("Authorization", adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.currentStock").value(7.0));

        mockMvc.perform(get("/api/v1/inventory/items/" + itemBId)
                .header("Authorization", adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.currentStock").value(23.0));

        // 3. Doble apply -> 409 Conflict
        mockMvc.perform(post("/api/v1/inventory/counts/apply")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "sessionId": "%s"
                    }
                    """, sessionId)))
            .andExpect(status().isConflict());

        // 4. Consultar historial GET /counts y detalle GET /counts/{id}
        mockMvc.perform(get("/api/v1/inventory/counts")
                .param("branchId", branchId.toString())
                .header("Authorization", adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content", hasSize(1)))
            .andExpect(jsonPath("$.content[0].id").value(sessionId.toString()));

        mockMvc.perform(get("/api/v1/inventory/counts/" + sessionId)
                .header("Authorization", adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("APPLIED"))
            .andExpect(jsonPath("$.lines", hasSize(2)));
    }
}
