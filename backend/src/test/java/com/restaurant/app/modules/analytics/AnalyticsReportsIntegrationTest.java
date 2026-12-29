package com.restaurant.app.modules.analytics;

import com.restaurant.app.core.common.domain.Branch;
import com.restaurant.app.core.common.domain.Tenant;
import com.restaurant.app.core.common.repository.BranchRepository;
import com.restaurant.app.core.common.repository.TenantRepository;
import com.restaurant.app.core.security.SystemPermissions;
import com.restaurant.app.core.security.TenantContext;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.customers.api.CreateCustomerRequest;
import com.restaurant.app.modules.customers.api.CustomerDocumentType;
import com.restaurant.app.modules.customers.api.CustomerDto;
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

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class AnalyticsReportsIntegrationTest {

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
    @DisplayName("N3: /api/v1/reports/{access,coach-commissions,stock} agregan datos en vivo por APIs públicas sin romper límites Modulith")
    void endToEndInteractiveReportsEndpoints() throws Exception {
        // 1. Generar un check-in denegado y validar reporte de accesos
        String ciDoc = "REP-" + UUID.randomUUID().toString().substring(0, 6);
        MvcResult custRes = mockMvc.perform(post("/api/v1/customers")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new CreateCustomerRequest(
                    branchId, CustomerDocumentType.CI, ciDoc, "Socio Reporte", "+59170000111", null, null, null, null, null
                ))))
            .andExpect(status().isCreated())
            .andReturn();
        CustomerDto customer = objectMapper.readValue(custRes.getResponse().getContentAsString(), CustomerDto.class);

        mockMvc.perform(post("/api/v1/access/check-in")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "branchId": "%s",
                        "credentialType": "CI",
                        "credentialValue": "%s",
                        "clientEventId": "%s"
                    }
                    """.formatted(branchId, customer.documentNumber(), UUID.randomUUID())))
            .andExpect(status().isOk());

        LocalDate today = LocalDate.now();
        mockMvc.perform(get("/api/v1/reports/access")
                .header("Authorization", "Bearer " + jwtToken)
                .param("branchId", branchId.toString())
                .param("from", today.minusDays(1).toString())
                .param("to", today.plusDays(1).toString()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalCheckIns").isNumber())
            .andExpect(jsonPath("$.dailySeries").isArray())
            .andExpect(jsonPath("$.hourlyDistribution").isArray())
            .andExpect(jsonPath("$.recentLogs[0].customerName").value("Socio Reporte"));

        // 2. Crear colaborador + política y corte para consultar /api/v1/reports/coach-commissions
        MvcResult staffRes = mockMvc.perform(post("/api/v1/staff")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "branchId": "%s",
                        "fullName": "Coach Marco Reportería",
                        "staffCategory": "COACH",
                        "engagementType": "INTERNAL",
                        "specialtySummary": "Boxeo"
                    }
                    """.formatted(branchId)))
            .andExpect(status().isCreated())
            .andReturn();
        String staffId = objectMapper.readTree(staffRes.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(post("/api/v1/compensation/policies")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "branchId": "%s",
                        "staffMemberId": "%s",
                        "compensationMode": "FIXED_PERIOD",
                        "periodUnit": "WEEKLY",
                        "rateAmount": 40.00,
                        "effectiveFrom": "%s"
                    }
                    """.formatted(branchId, staffId, today.minusDays(1))))
            .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/compensation/settlements")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "branchId": "%s",
                        "staffMemberId": "%s",
                        "periodFrom": "%s",
                        "periodTo": "%s",
                        "notes": "Clase Privada Boxeo"
                    }
                    """.formatted(branchId, staffId, today, today)))
            .andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/reports/coach-commissions")
                .header("Authorization", "Bearer " + jwtToken)
                .param("branchId", branchId.toString())
                .param("coachId", staffId)
                .param("from", today.minusDays(1).toString())
                .param("to", today.plusDays(1).toString()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalEntries").value(1))
            .andExpect(jsonPath("$.pendingCommissionAmount").value(40.00))
            .andExpect(jsonPath("$.byCoach[0].coachName").value("Coach Marco Reportería"));

        // 3. Validar reporte de stock
        mockMvc.perform(get("/api/v1/reports/stock")
                .header("Authorization", "Bearer " + jwtToken)
                .param("branchId", branchId.toString())
                .param("lowStockOnly", "false"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalItems").isNumber())
            .andExpect(jsonPath("$.items").isArray());
    }

    @Test
    @DisplayName("N3: /api/v1/reports/access filtra por customerId, rango horario y estado recalculando KPIs")
    void filtersAccessReportByCustomerHourRangeAndDecision() throws Exception {
        String suffixA = UUID.randomUUID().toString().substring(0, 6);
        String suffixB = UUID.randomUUID().toString().substring(0, 6);

        MvcResult custARes = mockMvc.perform(post("/api/v1/customers")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new CreateCustomerRequest(
                    branchId, CustomerDocumentType.CI, "FLTA-" + suffixA, "Socio Filtro A", "+59170001111", null, null, null, null, null
                ))))
            .andExpect(status().isCreated())
            .andReturn();
        CustomerDto customerA = objectMapper.readValue(custARes.getResponse().getContentAsString(), CustomerDto.class);

        MvcResult custBRes = mockMvc.perform(post("/api/v1/customers")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new CreateCustomerRequest(
                    branchId, CustomerDocumentType.CI, "FLTB-" + suffixB, "Socio Filtro B", "+59170002222", null, null, null, null, null
                ))))
            .andExpect(status().isCreated())
            .andReturn();
        CustomerDto customerB = objectMapper.readValue(custBRes.getResponse().getContentAsString(), CustomerDto.class);

        for (CustomerDto c : java.util.List.of(customerA, customerB)) {
            mockMvc.perform(post("/api/v1/access/check-in")
                    .header("Authorization", "Bearer " + jwtToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {
                            "branchId": "%s",
                            "credentialType": "CI",
                            "credentialValue": "%s",
                            "clientEventId": "%s"
                        }
                        """.formatted(branchId, c.documentNumber(), UUID.randomUUID())))
                .andExpect(status().isOk());
        }

        java.time.ZoneId laPaz = java.time.ZoneId.of("America/La_Paz");
        LocalDate today = LocalDate.now(laPaz);
        int currentHour = java.time.ZonedDateTime.now(laPaz).getHour();
        int nonMatchingHour = (currentHour + 12) % 24;

        // Filtro por customerA y estado DENIED -> exactamente 1 evento
        mockMvc.perform(get("/api/v1/reports/access")
                .header("Authorization", "Bearer " + jwtToken)
                .param("branchId", branchId.toString())
                .param("from", today.minusDays(1).toString())
                .param("to", today.plusDays(1).toString())
                .param("customerId", customerA.id().toString())
                .param("decision", "DENIED")
                .param("fromHour", String.valueOf(currentHour))
                .param("toHour", String.valueOf(currentHour)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalCheckIns").value(1))
            .andExpect(jsonPath("$.deniedCount").value(1))
            .andExpect(jsonPath("$.uniqueMembers").value(1))
            .andExpect(jsonPath("$.recentLogs.length()").value(1))
            .andExpect(jsonPath("$.recentLogs[0].customerId").value(customerA.id().toString()))
            .andExpect(jsonPath("$.recentLogs[0].decisionLabel").value("Denegado"))
            .andExpect(jsonPath("$.recentLogs[0].denialReasonLabel").value("Sin suscripción vigente"))
            .andExpect(jsonPath("$.recentLogs[0].credentialTypeLabel").value("Carnet (CI)"));

        // Filtro por decision GRANTED cuando el registro fue DENIED -> 0 eventos
        mockMvc.perform(get("/api/v1/reports/access")
                .header("Authorization", "Bearer " + jwtToken)
                .param("branchId", branchId.toString())
                .param("from", today.minusDays(1).toString())
                .param("to", today.plusDays(1).toString())
                .param("customerId", customerA.id().toString())
                .param("decision", "GRANTED"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalCheckIns").value(0))
            .andExpect(jsonPath("$.deniedCount").value(0))
            .andExpect(jsonPath("$.recentLogs.length()").value(0));

        // Filtro fuera de la hora actual -> 0 eventos
        mockMvc.perform(get("/api/v1/reports/access")
                .header("Authorization", "Bearer " + jwtToken)
                .param("branchId", branchId.toString())
                .param("from", today.minusDays(1).toString())
                .param("to", today.plusDays(1).toString())
                .param("customerId", customerB.id().toString())
                .param("fromHour", String.valueOf(nonMatchingHour))
                .param("toHour", String.valueOf(nonMatchingHour)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalCheckIns").value(0));

        // Rango horario invertido -> 400 Bad Request
        mockMvc.perform(get("/api/v1/reports/access")
                .header("Authorization", "Bearer " + jwtToken)
                .param("branchId", branchId.toString())
                .param("fromHour", "20")
                .param("toHour", "8"))
            .andExpect(status().isBadRequest());
    }
}
