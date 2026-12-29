package com.restaurant.app.modules.scheduling;

import com.restaurant.app.core.common.domain.Branch;
import com.restaurant.app.core.common.domain.Tenant;
import com.restaurant.app.core.common.repository.BranchRepository;
import com.restaurant.app.core.common.repository.TenantRepository;
import com.restaurant.app.core.security.SystemPermissions;
import com.restaurant.app.core.security.TenantContext;
import com.restaurant.app.core.security.TenantContextHolder;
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
import tools.jackson.databind.ObjectMapper;

import java.util.Set;
import java.util.UUID;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class SchedulingIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private BranchRepository branchRepository;

    private MockMvc mockMvc;
    private String jwtToken;
    private UUID tenantId;
    private UUID branchId;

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

        TenantContextHolder.set(new TenantContext(
            tenantId,
            branchId,
            UUID.randomUUID(),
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
    @DisplayName("N3: CRUD Disciplinas/Salones/Plantillas, Calendario híbrido con suplencias, guarda StaffArchiveGuard y Papelera SCHEDULING")
    void endToEndSchedulingAndGuards() throws Exception {
        // 1. Crear dos colaboradores
        MvcResult anaRes = mockMvc.perform(post("/api/v1/staff")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "branchId": "%s",
                        "fullName": "Ana Titular",
                        "staffCategory": "COACH",
                        "engagementType": "INTERNAL"
                    }
                    """.formatted(branchId)))
            .andExpect(status().isCreated())
            .andReturn();
        String anaId = objectMapper.readTree(anaRes.getResponse().getContentAsString()).get("id").asText();

        MvcResult luisRes = mockMvc.perform(post("/api/v1/staff")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "branchId": "%s",
                        "fullName": "Luis Suplente",
                        "staffCategory": "COACH",
                        "engagementType": "INTERNAL"
                    }
                    """.formatted(branchId)))
            .andExpect(status().isCreated())
            .andReturn();
        String luisId = objectMapper.readTree(luisRes.getResponse().getContentAsString()).get("id").asText();

        // 2. Crear disciplina abierta por defecto y salón
        MvcResult discRes = mockMvc.perform(post("/api/v1/scheduling/disciplines")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "branchId": "%s",
                        "name": "Musculación Abierta",
                        "code": "MUSC",
                        "colorHex": "#0EA5E9",
                        "icon": "fitness",
                        "disciplineMode": "OPEN_AREA",
                        "isDefaultOpen": true
                    }
                    """.formatted(branchId)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.isDefaultOpen").value(true))
            .andExpect(jsonPath("$.disciplineModeLabel").value("Área abierta"))
            .andReturn();
        String discId = objectMapper.readTree(discRes.getResponse().getContentAsString()).get("id").asText();

        MvcResult spaceRes = mockMvc.perform(post("/api/v1/scheduling/spaces")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "branchId": "%s",
                        "name": "Planta Principal",
                        "capacity": 40
                    }
                    """.formatted(branchId)))
            .andExpect(status().isCreated())
            .andReturn();
        String spaceId = objectMapper.readTree(spaceRes.getResponse().getContentAsString()).get("id").asText();

        // 3. Crear plantilla semanal Lunes=1, Miércoles=4 (mask 5)
        MvcResult tplRes = mockMvc.perform(post("/api/v1/scheduling/templates")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "branchId": "%s",
                        "disciplineId": "%s",
                        "spaceId": "%s",
                        "defaultStaffId": "%s",
                        "title": "Sala Mañana",
                        "daysOfWeekMask": 5,
                        "startTime": "06:00",
                        "endTime": "10:00",
                        "effectiveFrom": "2026-12-01",
                        "effectiveUntil": "2026-12-31"
                    }
                    """.formatted(branchId, discId, spaceId, anaId)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.defaultStaffName").value("Ana Titular"))
            .andReturn();
        String tplId = objectMapper.readTree(tplRes.getResponse().getContentAsString()).get("id").asText();

        // 4. Registrar suplencia el Miércoles 2026-12-09
        mockMvc.perform(post("/api/v1/scheduling/occurrences")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "branchId": "%s",
                        "templateId": "%s",
                        "shiftDate": "2026-12-09",
                        "assignedStaffId": "%s",
                        "coverageStatus": "SUBSTITUTED",
                        "notes": "Cubre Luis"
                    }
                    """.formatted(branchId, tplId, luisId)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.assignedStaffId").value(luisId))
            .andExpect(jsonPath("$.coverageStatusLabel").value("Suplencia"));

        // 5. Consultar calendario de la semana 2026-12-07..2026-12-13
        mockMvc.perform(get("/api/v1/scheduling/calendar")
                .header("Authorization", "Bearer " + jwtToken)
                .param("branchId", branchId.toString())
                .param("from", "2026-12-07")
                .param("to", "2026-12-13"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[?(@.shiftDate=='2026-12-07')].assignedStaffId").value(hasItem(anaId)))
            .andExpect(jsonPath("$[?(@.shiftDate=='2026-12-09')].assignedStaffId").value(hasItem(luisId)));

        // 6. StaffArchiveGuard bloquea archivar a Ana mientras tenga plantilla activa asignada
        mockMvc.perform(get("/api/v1/staff/{id}/lifecycle-impact", anaId)
                .header("Authorization", "Bearer " + jwtToken)
                .param("action", "DELETE"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.canProceed").value(false));

        mockMvc.perform(delete("/api/v1/staff/{id}", anaId)
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isUnprocessableEntity());

        // 7. Archivar plantilla primero -> aparece en Papelera SCHEDULING -> desbloquea archivar disciplina y staff
        mockMvc.perform(delete("/api/v1/scheduling/templates/{id}", tplId)
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/company/recycle-bin")
                .header("Authorization", "Bearer " + jwtToken)
                .param("module", "SCHEDULING"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[*].id", hasItem(tplId)));

        mockMvc.perform(delete("/api/v1/staff/{id}", anaId)
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isNoContent());

        // Restaurar plantilla desde Papelera
        mockMvc.perform(post("/api/v1/company/recycle-bin/SHIFT_TEMPLATE/{id}/restore", tplId)
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/scheduling/templates")
                .header("Authorization", "Bearer " + jwtToken)
                .param("branchId", branchId.toString()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[*].id", hasItem(tplId)))
            .andExpect(jsonPath("$[?(@.id=='%s')].active", tplId).value(hasItem(false)));

        // Disciplina no se puede archivar mientras tenga plantilla no archivada
        mockMvc.perform(get("/api/v1/scheduling/disciplines/{id}/lifecycle-impact", discId)
                .header("Authorization", "Bearer " + jwtToken)
                .param("action", "DELETE"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.canProceed").value(false));
    }
}
