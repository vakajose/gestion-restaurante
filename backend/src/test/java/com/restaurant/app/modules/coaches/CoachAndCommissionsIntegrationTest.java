package com.restaurant.app.modules.coaches;

import com.restaurant.app.core.common.domain.Branch;
import com.restaurant.app.core.common.domain.Tenant;
import com.restaurant.app.core.common.repository.BranchRepository;
import com.restaurant.app.core.common.repository.TenantRepository;
import com.restaurant.app.core.security.SystemPermissions;
import com.restaurant.app.core.security.TenantContext;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.coaches.api.CoachCommissionEntryDto;
import com.restaurant.app.modules.coaches.api.CoachCommissionReportSnapshotDto;
import com.restaurant.app.modules.coaches.api.CoachDto;
import com.restaurant.app.modules.coaches.api.CoachPublicApi;
import com.restaurant.app.modules.coaches.api.CoachStatus;
import com.restaurant.app.modules.coaches.api.CommissionSettlementStatus;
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

import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class CoachAndCommissionsIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private BranchRepository branchRepository;

    @Autowired
    private CoachPublicApi coachPublicApi;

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
    @DisplayName("N3: CRUD Coaches, registro de comisiones porcentaje/fija, liquidación batch, anulación y aislamiento multi-tenant")
    void endToEndCoachesAndCommissionsLifecycle() throws Exception {
        // 1. Crear Coach con política PERCENTAGE (20%)
        MvcResult createCoachRes = mockMvc.perform(post("/api/v1/coaches")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "branchId": "%s",
                        "fullName": "Coach Valeria Ríos",
                        "documentNumber": "7788991",
                        "phone": "+59171122334",
                        "specialty": "CrossFit & Funcional",
                        "scheduleMode": "MIXED",
                        "commissionType": "PERCENTAGE",
                        "commissionValue": 20.00,
                        "baseSalary": 1800.00,
                        "notes": "Turno mañana"
                    }
                    """.formatted(branchId)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.fullName").value("Coach Valeria Ríos"))
            .andExpect(jsonPath("$.status").value("ACTIVE"))
            .andReturn();

        CoachDto valeria = objectMapper.readValue(createCoachRes.getResponse().getContentAsString(), CoachDto.class);

        // 2. Actualizar especialidad
        mockMvc.perform(put("/api/v1/coaches/{coachId}", valeria.id())
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "branchId": "%s",
                        "fullName": "Coach Valeria Ríos",
                        "documentNumber": "7788991",
                        "specialty": "CrossFit Pro",
                        "scheduleMode": "MIXED",
                        "commissionType": "PERCENTAGE",
                        "commissionValue": 25.00,
                        "baseSalary": 1900.00
                    }
                    """.formatted(branchId)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.specialty").value("CrossFit Pro"))
            .andExpect(jsonPath("$.commissionValue").value(25.00));

        // 3. Registrar dos comisiones PENDING (25% de 200 = 50.00 y 25% de 120 = 30.00)
        LocalDate today = LocalDate.now();
        MvcResult c1Res = mockMvc.perform(post("/api/v1/coaches/commissions")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "branchId": "%s",
                        "coachId": "%s",
                        "entryDate": "%s",
                        "sourceType": "SESSION",
                        "customerName": "Socio Carlos",
                        "serviceName": "Sesión Personalizada",
                        "grossAmount": 200.00
                    }
                    """.formatted(branchId, valeria.id(), today)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.commissionAmount").value(50.00))
            .andExpect(jsonPath("$.settlementStatus").value("PENDING"))
            .andReturn();
        CoachCommissionEntryDto c1 = objectMapper.readValue(c1Res.getResponse().getContentAsString(), CoachCommissionEntryDto.class);

        MvcResult c2Res = mockMvc.perform(post("/api/v1/coaches/commissions")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "branchId": "%s",
                        "coachId": "%s",
                        "entryDate": "%s",
                        "sourceType": "POS_SALE",
                        "customerName": "Socio Ana",
                        "serviceName": "Evaluación Corporal",
                        "grossAmount": 120.00
                    }
                    """.formatted(branchId, valeria.id(), today)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.commissionAmount").value(30.00))
            .andReturn();
        CoachCommissionEntryDto c2 = objectMapper.readValue(c2Res.getResponse().getContentAsString(), CoachCommissionEntryDto.class);

        // 4. Liquidar solo c1 -> PAID, dejando c2 PENDING
        mockMvc.perform(post("/api/v1/coaches/commissions/settle")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "entryIds": ["%s"],
                        "notes": "Liquidación semanal"
                    }
                    """.formatted(c1.id())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].settlementStatus").value("PAID"))
            .andExpect(jsonPath("$[0].settledAt").isNotEmpty());

        // 5. Verificar resumen consolidado en endpoint y en CoachPublicApi
        mockMvc.perform(get("/api/v1/coaches/settlements/summary")
                .header("Authorization", "Bearer " + jwtToken)
                .param("coachId", valeria.id().toString()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].entriesCount").value(2))
            .andExpect(jsonPath("$[0].grossAmount").value(320.00))
            .andExpect(jsonPath("$[0].totalCommission").value(80.00))
            .andExpect(jsonPath("$[0].paidCommission").value(50.00))
            .andExpect(jsonPath("$[0].pendingCommission").value(30.00));

        // 6. Anular c2 (PENDING -> VOIDED) y validar resumen actualizado
        mockMvc.perform(patch("/api/v1/coaches/commissions/{entryId}/void", c2.id())
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.settlementStatus").value(CommissionSettlementStatus.VOIDED.name()));

        CoachCommissionReportSnapshotDto snapshot = coachPublicApi.getCommissionReport(
            tenantId,
            branchId,
            today.minusDays(1),
            today.plusDays(1),
            valeria.id()
        );
        assertThat(snapshot.totalEntries()).isEqualTo(1L);
        assertThat(snapshot.paidCommissionAmount()).isEqualByComparingTo("50.00");
        assertThat(snapshot.pendingCommissionAmount()).isEqualByComparingTo("0.00");

        // 7. Inactivar coach y verificar aislamiento contra otro tenant UUID
        mockMvc.perform(patch("/api/v1/coaches/{coachId}/status", valeria.id())
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    { "status": "%s" }
                    """.formatted(CoachStatus.INACTIVE.name())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("INACTIVE"));

        CoachCommissionReportSnapshotDto otherTenant = coachPublicApi.getCommissionReport(
            UUID.randomUUID(), null, null, null, null
        );
        assertThat(otherTenant.totalEntries()).isZero();
        assertThat(otherTenant.byCoach()).isEmpty();
    }
}
