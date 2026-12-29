package com.restaurant.app.modules.staff;

import com.restaurant.app.core.common.domain.Branch;
import com.restaurant.app.core.common.domain.Tenant;
import com.restaurant.app.core.common.repository.BranchRepository;
import com.restaurant.app.core.common.repository.TenantRepository;
import com.restaurant.app.core.security.SystemPermissions;
import com.restaurant.app.core.security.TenantContext;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.core.security.api.UserPublicApi;
import com.restaurant.app.core.security.api.UserSummaryDto;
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

import java.util.Set;
import java.util.UUID;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class StaffMemberIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private BranchRepository branchRepository;

    @Autowired
    private UserPublicApi userPublicApi;

    private MockMvc mockMvc;
    private String jwtToken;
    private UUID tenantId;
    private UUID branchId;
    private UUID adminUserId;

    @BeforeEach
    void setUp() throws Exception {
        this.mockMvc = MockMvcBuilders
            .webAppContextSetup(context)
            .apply(springSecurity())
            .build();

        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "login": "admin",
                        "password": "admin123"
                    }
                    """))
            .andExpect(status().isOk())
            .andReturn();

        this.jwtToken = objectMapper.readTree(loginResult.getResponse().getContentAsString()).get("token").asText();
        Tenant tenant = tenantRepository.findByNitOrTaxId("12345678").orElseThrow();
        this.tenantId = tenant.getId();
        Branch branch = branchRepository.findByTenantId(tenantId).getFirst();
        this.branchId = branch.getId();
        UserSummaryDto adminUser = userPublicApi.findByTenantIdAndUsername(tenantId, "admin").orElseThrow();
        this.adminUserId = adminUser.id();

        TenantContextHolder.set(new TenantContext(
            tenantId,
            branchId,
            adminUserId,
            "admin",
            "ADMIN_TENANT",
            tenant.getSlug(),
            SystemPermissions.ALL_PERMISSIONS,
            Set.of(branchId)
        ));
    }

    @AfterEach
    void tearDown() {
        TenantContextHolder.clear();
    }

    @Test
    @DisplayName("N3: CRUD Personal multi-vertical, filtros, unicidad CI/usuario, soft delete y colisión 409 en Papelera")
    void endToEndStaffLifecycleAndRecycleBin() throws Exception {
        String uniqueSuffix = UUID.randomUUID().toString().substring(0, 6);
        String ciCoach = "CI-STF-" + uniqueSuffix;

        // 1. Alta de Coach interno sin usuario ERP vinculado
        MvcResult createRes = mockMvc.perform(post("/api/v1/staff")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "branchId": "%s",
                        "fullName": "Lucía Fernández",
                        "documentNumber": "%s",
                        "phone": "70112233",
                        "email": "lucia@gym.bo",
                        "staffCategory": "COACH",
                        "engagementType": "INTERNAL",
                        "specialtySummary": "Musculación y Funcional"
                    }
                    """.formatted(branchId, ciCoach)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.fullName").value("Lucía Fernández"))
            .andExpect(jsonPath("$.staffCategoryLabel").value("Instructor / Coach"))
            .andExpect(jsonPath("$.engagementTypeLabel").value("Personal interno"))
            .andExpect(jsonPath("$.statusLabel").value("Activo"))
            .andReturn();
        String luciaId = objectMapper.readTree(createRes.getResponse().getContentAsString()).get("id").asText();

        // 2. Alta de prestador externo de limpieza vinculado opcionalmente a usuario admin
        MvcResult extRes = mockMvc.perform(post("/api/v1/staff")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "branchId": "%s",
                        "userId": "%s",
                        "fullName": "Servicio Limpieza Norte",
                        "documentNumber": "NIT-EXT-%s",
                        "staffCategory": "CLEANING",
                        "engagementType": "EXTERNAL_CONTRACTOR",
                        "specialtySummary": "Turno nocturno"
                    }
                    """.formatted(branchId, adminUserId, uniqueSuffix)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.linkedUsername").value("admin"))
            .andExpect(jsonPath("$.engagementTypeLabel").value("Externo / Tercerizado"))
            .andReturn();
        String extId = objectMapper.readTree(extRes.getResponse().getContentAsString()).get("id").asText();

        // 3. Bloqueo de CI duplicado en activos
        mockMvc.perform(post("/api/v1/staff")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "branchId": "%s",
                        "fullName": "Duplicado CI",
                        "documentNumber": " %s ",
                        "staffCategory": "COACH",
                        "engagementType": "INTERNAL"
                    }
                    """.formatted(branchId, ciCoach.toLowerCase())))
            .andExpect(status().isConflict());

        // 4. Filtro por categoría y vínculo
        mockMvc.perform(get("/api/v1/staff")
                .header("Authorization", "Bearer " + jwtToken)
                .param("category", "CLEANING")
                .param("engagementType", "EXTERNAL_CONTRACTOR"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[*].id", hasItem(extId)))
            .andExpect(jsonPath("$[*].id", not(hasItem(luciaId))));

        // 5. Edición e inactivación
        mockMvc.perform(put("/api/v1/staff/{id}", luciaId)
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "branchId": "%s",
                        "fullName": "Lucía Fernández Rojas",
                        "documentNumber": "%s",
                        "staffCategory": "COACH",
                        "engagementType": "INTERNAL",
                        "specialtySummary": "Spinning y Musculación"
                    }
                    """.formatted(branchId, ciCoach)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.fullName").value("Lucía Fernández Rojas"));

        mockMvc.perform(patch("/api/v1/staff/{id}/status", luciaId)
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    { "status": "INACTIVE" }
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.statusLabel").value("Inactivo"));

        // 6. Evaluación pre-vuelo y archivo suave (soft delete)
        mockMvc.perform(get("/api/v1/staff/{id}/lifecycle-impact", luciaId)
                .header("Authorization", "Bearer " + jwtToken)
                .param("action", "DELETE"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.canProceed").value(true));

        mockMvc.perform(delete("/api/v1/staff/{id}", luciaId)
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isNoContent());

        // Ya no aparece en el listado activo
        mockMvc.perform(get("/api/v1/staff")
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[*].id", not(hasItem(luciaId))));

        // 7. Reutilizar el CI de la colaboradora archivada en un nuevo colaborador activo
        MvcResult replacementRes = mockMvc.perform(post("/api/v1/staff")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "branchId": "%s",
                        "fullName": "Nueva Coach Reemplazo",
                        "documentNumber": "%s",
                        "staffCategory": "COACH",
                        "engagementType": "INTERNAL"
                    }
                    """.formatted(branchId, ciCoach)))
            .andExpect(status().isCreated())
            .andReturn();
        String replacementId = objectMapper.readTree(replacementRes.getResponse().getContentAsString()).get("id").asText();

        // 8. En Papelera muestra el ítem con bloqueo por colisión de CI y falla 409 al intentar restaurar
        MvcResult trashRes = mockMvc.perform(get("/api/v1/company/recycle-bin")
                .header("Authorization", "Bearer " + jwtToken)
                .param("module", "STAFF"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.id=='%s')].restorable", luciaId).value(hasItem(false)))
            .andReturn();
        JsonNode trashItems = objectMapper.readTree(trashRes.getResponse().getContentAsString());
        assert !trashItems.isEmpty();

        mockMvc.perform(post("/api/v1/company/recycle-bin/STAFF_MEMBER/{id}/restore", luciaId)
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isConflict());

        // 9. Al archivar el reemplazo, ya se puede restaurar a Lucía (queda en estado INACTIVE)
        mockMvc.perform(delete("/api/v1/staff/{id}", replacementId)
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/v1/company/recycle-bin/STAFF_MEMBER/{id}/restore", luciaId)
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/staff")
                .header("Authorization", "Bearer " + jwtToken)
                .param("status", "INACTIVE"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[*].id", hasItem(luciaId)));
    }
}
