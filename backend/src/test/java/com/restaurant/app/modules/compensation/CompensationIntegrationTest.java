package com.restaurant.app.modules.compensation;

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

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Set;
import java.util.UUID;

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
class CompensationIntegrationTest {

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
    @DisplayName("N3: Políticas, cruce Turnos × Asistencias deduplicadas, flujo DRAFT→APPROVED→PAID y CompensationStaffArchiveGuard")
    void endToEndEvaluationAndSettlementLifecycle() throws Exception {
        LocalDate today = LocalDate.now(ZoneId.of("America/La_Paz"));
        String doc = "CI-COMP-" + UUID.randomUUID().toString().substring(0, 6);

        // 1. Crear colaborador + disciplina + plantilla de turno amplio todo el día (00:00-23:59) para cubrir test a cualquier hora
        MvcResult staffRes = mockMvc.perform(post("/api/v1/staff")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "branchId": "%s",
                        "fullName": "Coach Roberto Evaluación",
                        "staffCategory": "COACH",
                        "engagementType": "INTERNAL"
                    }
                    """.formatted(branchId)))
            .andExpect(status().isCreated())
            .andReturn();
        String staffId = objectMapper.readTree(staffRes.getResponse().getContentAsString()).get("id").asText();

        MvcResult discRes = mockMvc.perform(post("/api/v1/scheduling/disciplines")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "branchId": "%s",
                        "name": "Sala General",
                        "disciplineMode": "OPEN_AREA",
                        "isDefaultOpen": true
                    }
                    """.formatted(branchId)))
            .andExpect(status().isCreated())
            .andReturn();
        String discId = objectMapper.readTree(discRes.getResponse().getContentAsString()).get("id").asText();

        // Turno ad-hoc hoy para no depender de plantilla al archivar luego
        mockMvc.perform(post("/api/v1/scheduling/occurrences")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "branchId": "%s",
                        "shiftDate": "%s",
                        "startTime": "00:00",
                        "endTime": "23:59",
                        "disciplineId": "%s",
                        "assignedStaffId": "%s",
                        "coverageStatus": "COVERED"
                    }
                    """.formatted(branchId, today, discId, staffId)))
            .andExpect(status().isOk());

        // 2. Configurar política PER_ATTENDEE (Bs 25 por asistente válido)
        mockMvc.perform(post("/api/v1/compensation/policies")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "branchId": "%s",
                        "staffMemberId": "%s",
                        "compensationMode": "PER_ATTENDEE",
                        "rateAmount": 25.00,
                        "effectiveFrom": "%s"
                    }
                    """.formatted(branchId, staffId, today.minusDays(1))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.compensationMode").value("PER_ATTENDEE"));

        // 3. Registrar socio + plan libre + 2 marcaciones en recepción seguidas -> anti-rebote de evaluación las cuenta como 1
        MvcResult custRes = mockMvc.perform(post("/api/v1/customers")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "fullName": "Socio Prueba Asistencia",
                        "documentNumber": "%s",
                        "phone": "70998877"
                    }
                    """.formatted(doc)))
            .andExpect(status().isCreated())
            .andReturn();
        String customerId = objectMapper.readTree(custRes.getResponse().getContentAsString()).get("id").asText();

        MvcResult planRes = mockMvc.perform(post("/api/v1/subscription-plans")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "name": "Plan Libre Comp",
                        "planMode": "DURATION",
                        "durationDays": 30,
                        "branchScope": "ALL_BRANCHES"
                    }
                    """))
            .andExpect(status().isCreated())
            .andReturn();
        String planId = objectMapper.readTree(planRes.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(post("/api/v1/subscriptions/manual")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "customerId": "%s",
                        "planId": "%s",
                        "branchId": "%s",
                        "startDate": "%s"
                    }
                    """.formatted(customerId, planId, branchId, today)))
            .andExpect(status().isCreated());

        // Dos marcaciones seguidas con CI (desactivar antipassback estricto no bloquea plan libre porque default es LIMITED_ONLY)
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
                    """.formatted(branchId, doc, UUID.randomUUID())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.decision").value("GRANTED"));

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
                    """.formatted(branchId, doc, UUID.randomUUID())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.decision").value("GRANTED"));

        // 4. Evaluar desempeño: 1 turno, 1 asistencia válida (aunque 2 marcaciones crudas), monto sugerido 25.00
        mockMvc.perform(get("/api/v1/compensation/evaluate")
                .header("Authorization", "Bearer " + jwtToken)
                .param("branchId", branchId.toString())
                .param("staffMemberId", staffId)
                .param("from", today.toString())
                .param("to", today.toString()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.shiftsCoveredCount").value(1))
            .andExpect(jsonPath("$.dedupWindowMinutes").value(60))
            .andExpect(jsonPath("$.rawCheckInsCount").value(2))
            .andExpect(jsonPath("$.validAttendancesCount").value(1))
            .andExpect(jsonPath("$.uniqueCustomersCount").value(1))
            .andExpect(jsonPath("$.suggestedAmount").value(25.00))
            .andExpect(jsonPath("$.appliedMode").value("PER_ATTENDEE"));

        // 5. Generar corte DRAFT con ajuste manual +15.00 -> finalAmount = calculatedAmount + 15
        MvcResult batchRes = mockMvc.perform(post("/api/v1/compensation/settlements")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "branchId": "%s",
                        "staffMemberId": "%s",
                        "periodFrom": "%s",
                        "periodTo": "%s",
                        "manualAdjustment": 15.00,
                        "notes": "Bono puntualidad"
                    }
                    """.formatted(branchId, staffId, today, today)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("DRAFT"))
            .andExpect(jsonPath("$.statusLabel").value("Borrador"))
            .andReturn();
        String batchId = objectMapper.readTree(batchRes.getResponse().getContentAsString()).get("id").asText();

        // Actualizar ajuste manual en DRAFT
        mockMvc.perform(put("/api/v1/compensation/settlements/{id}", batchId)
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "manualAdjustment": 20.00,
                        "notes": "Ajuste revisado"
                    }
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.manualAdjustment").value(20.00));

        // StaffArchiveGuard bloquea archivar mientras exista corte DRAFT
        mockMvc.perform(get("/api/v1/staff/{id}/lifecycle-impact", staffId)
                .header("Authorization", "Bearer " + jwtToken)
                .param("action", "DELETE"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.canProceed").value(false))
            .andExpect(jsonPath("$.blockers[0].code").value("PENDING_SETTLEMENTS"));

        // Aprobar -> sigue bloqueado; Pagar -> desbloquea
        mockMvc.perform(patch("/api/v1/compensation/settlements/{id}/approve", batchId)
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("APPROVED"));

        mockMvc.perform(patch("/api/v1/compensation/settlements/{id}/pay", batchId)
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("PAID"))
            .andExpect(jsonPath("$.statusLabel").value("Pagado"));

        mockMvc.perform(delete("/api/v1/staff/{id}", staffId)
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("Políticas reutilizables 1:N, historial de asignaciones sin pérdida, bonos/descuentos desglosados y Pendiente de pago editable")
    void reusablePoliciesHistoricalAssignmentsAndEditablePendingPaymentFlow() throws Exception {
        LocalDate refDay = LocalDate.now(ZoneId.of("America/La_Paz")).minusDays(45);

        // 1. Crear colaborador
        MvcResult staffRes = mockMvc.perform(post("/api/v1/staff")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "branchId": "%s",
                        "fullName": "Coach V2 %s",
                        "staffCategory": "COACH",
                        "engagementType": "INTERNAL"
                    }
                    """.formatted(branchId, UUID.randomUUID().toString().substring(0, 6))))
            .andExpect(status().isCreated())
            .andReturn();
        String staffId = objectMapper.readTree(staffRes.getResponse().getContentAsString()).get("id").asText();

        // 2. Crear 2 políticas reutilizables en catálogo (SUBSCRIPTION_SESSION_SHARE)
        MvcResult pol1Res = mockMvc.perform(post("/api/v1/compensation/policies/catalog")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "name": "Coach 40% Sesiones Efectivas",
                        "compensationMode": "SUBSCRIPTION_SESSION_SHARE",
                        "rateAmount": 40.00,
                        "config": {
                            "sessionValuationBasis": "EFFECTIVE_ATTENDANCES"
                        }
                    }
                    """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.compensationMode").value("SUBSCRIPTION_SESSION_SHARE"))
            .andExpect(jsonPath("$.config.sessionValuationBasis").value("EFFECTIVE_ATTENDANCES"))
            .andReturn();
        String pol1Id = objectMapper.readTree(pol1Res.getResponse().getContentAsString()).get("id").asText();

        MvcResult pol2Res = mockMvc.perform(post("/api/v1/compensation/policies/catalog")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "name": "Coach 50% Días Hábiles",
                        "compensationMode": "SUBSCRIPTION_SESSION_SHARE",
                        "rateAmount": 50.00,
                        "config": {
                            "sessionValuationBasis": "ASSIGNED_CAPACITY",
                            "workingDaysDivisor": 26
                        }
                    }
                    """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.config.workingDaysDivisor").value(26))
            .andReturn();
        String pol2Id = objectMapper.readTree(pol2Res.getResponse().getContentAsString()).get("id").asText();

        // 3. Asignar Política 1 y luego cambiar a Política 2 -> historial debe conservar ambas
        mockMvc.perform(post("/api/v1/compensation/assignments")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "branchId": "%s",
                        "staffMemberId": "%s",
                        "policyId": "%s",
                        "effectiveFrom": "%s"
                    }
                    """.formatted(branchId, staffId, pol1Id, refDay.minusDays(10))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.current").value(true));

        mockMvc.perform(post("/api/v1/compensation/assignments")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "branchId": "%s",
                        "staffMemberId": "%s",
                        "policyId": "%s",
                        "effectiveFrom": "%s"
                    }
                    """.formatted(branchId, staffId, pol2Id, refDay)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.policyId").value(pol2Id))
            .andExpect(jsonPath("$.current").value(true));

        mockMvc.perform(get("/api/v1/compensation/assignments")
                .header("Authorization", "Bearer " + jwtToken)
                .param("staffMemberId", staffId)
                .param("includeHistory", "true"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2));

        // No se puede archivar política con asignación vigente
        mockMvc.perform(delete("/api/v1/compensation/policies/catalog/{id}", pol2Id)
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().is4xxClientError());

        // 4. Evaluar (expone política activa) y crear corte en estado APPROVED (Pendiente de pago) con bonos y descuentos
        mockMvc.perform(get("/api/v1/compensation/evaluate")
                .header("Authorization", "Bearer " + jwtToken)
                .param("branchId", branchId.toString())
                .param("staffMemberId", staffId)
                .param("from", refDay.toString())
                .param("to", refDay.toString()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.appliedPolicyName").value("Coach 50% Días Hábiles"))
            .andExpect(jsonPath("$.appliedMode").value("SUBSCRIPTION_SESSION_SHARE"))
            .andExpect(jsonPath("$.activeAssignments.length()").value(1));

        MvcResult batchRes = mockMvc.perform(post("/api/v1/compensation/settlements")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "branchId": "%s",
                        "staffMemberId": "%s",
                        "periodFrom": "%s",
                        "periodTo": "%s",
                        "markAsPaid": false,
                        "notes": "Corte con bono y descuento",
                        "manualLines": [
                            { "itemType": "MANUAL_BONUS", "concept": "Bono asistencia", "amount": 50.00 },
                            { "itemType": "MANUAL_DEDUCTION", "concept": "Adelanto", "amount": 20.00 }
                        ]
                    }
                    """.formatted(branchId, staffId, refDay, refDay)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("APPROVED"))
            .andExpect(jsonPath("$.statusLabel").value("Pendiente de pago"))
            .andExpect(jsonPath("$.manualAdjustment").value(30.00))
            .andExpect(jsonPath("$.finalAmount").value(30.00))
            .andExpect(jsonPath("$.policyName").value("Coach 50% Días Hábiles"))
            .andReturn();
        String batchId = objectMapper.readTree(batchRes.getResponse().getContentAsString()).get("id").asText();

        // 5. Editar bonos/descuentos mientras está Pendiente de pago (APPROVED)
        mockMvc.perform(put("/api/v1/compensation/settlements/{id}", batchId)
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "notes": "Ajuste final antes de transferir",
                        "manualLines": [
                            { "itemType": "MANUAL_BONUS", "concept": "Bono ajustado", "amount": 80.00 },
                            { "itemType": "MANUAL_DEDUCTION", "concept": "Adelanto", "amount": 10.00 }
                        ]
                    }
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.manualAdjustment").value(70.00))
            .andExpect(jsonPath("$.finalAmount").value(70.00));

        // 6. Consultar evidencia guardada y confirmar pago
        mockMvc.perform(get("/api/v1/compensation/settlements/{id}", batchId)
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items.length()").value(2));

        mockMvc.perform(patch("/api/v1/compensation/settlements/{id}/pay", batchId)
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("PAID"))
            .andExpect(jsonPath("$.statusLabel").value("Pagado"));
    }
}
