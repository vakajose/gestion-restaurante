package com.restaurant.app.modules.compensation;

import com.restaurant.app.core.common.domain.Branch;
import com.restaurant.app.core.common.domain.Tenant;
import com.restaurant.app.core.common.repository.BranchRepository;
import com.restaurant.app.core.common.repository.TenantRepository;
import com.restaurant.app.core.security.SystemPermissions;
import com.restaurant.app.core.security.TenantContext;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.configuration.api.ConfigurationPublicApi;
import com.restaurant.app.modules.configuration.api.ParameterScope;
import com.restaurant.app.modules.configuration.api.SystemParameter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Plan combinado de dos disciplinas, de punta a punta (TASK-1125). */
@SpringBootTest
@ActiveProfiles("test")
class MultidisciplineCompensationTest {

    @Autowired private WebApplicationContext context;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TenantRepository tenantRepository;
    @Autowired private BranchRepository branchRepository;
    @Autowired private ConfigurationPublicApi configuration;
    @Autowired private JdbcTemplate jdbc;

    private MockMvc mockMvc;
    private String token;
    private UUID tenantId;
    private UUID branchId;
    private final LocalDate today = LocalDate.now(ZoneId.of("America/La_Paz"));

    @BeforeEach
    void setUp() throws Exception {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        MvcResult login = mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
            .content("{\"login\":\"admin\",\"password\":\"admin123\"}")).andExpect(status().isOk()).andReturn();
        token = read(login).get("token").asText();
        Tenant tenant = tenantRepository.findByNitOrTaxId("12345678").orElseThrow();
        tenantId = tenant.getId();
        Branch branch = branchRepository.findByTenantId(tenantId).getFirst();
        branchId = branch.getId();
        TenantContextHolder.set(new TenantContext(tenantId, branchId, UUID.randomUUID(), "admin", "ADMIN_TENANT",
            tenant.getSlug(), SystemPermissions.ALL_PERMISSIONS, Set.of(branchId)));
        configuration.setOverride(SystemParameter.GYM_ACCESS_ANTIPASSBACK_MODE, ParameterScope.BRANCH, tenantId,
            branchId, "DISABLED", UUID.randomUUID(), "prueba");
    }

    @AfterEach
    void tearDown() {
        jdbc.update("DELETE FROM compensation_attribution_rules WHERE tenant_id = ?", tenantId);
        TenantContextHolder.clear();
    }

    private JsonNode read(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String body) throws Exception {
        return mockMvc.perform(request.header("Authorization", "Bearer " + token)
            .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private String create(String url, String body) throws Exception {
        return read(send(post(url), body).andExpect(status().is2xxSuccessful()).andReturn()).get("id").asText();
    }

    private String coach(String disciplineId) throws Exception {
        String staffId = create("/api/v1/staff", """
            {"branchId":"%s","fullName":"Coach %s","staffCategory":"COACH","engagementType":"INTERNAL"}
            """.formatted(branchId, UUID.randomUUID().toString().substring(0, 6)));
        send(post("/api/v1/scheduling/occurrences"), """
            {"branchId":"%s","shiftDate":"%s","startTime":"00:00","endTime":"23:59","disciplineId":"%s",
             "assignedStaffId":"%s","coverageStatus":"COVERED"}
            """.formatted(branchId, today, disciplineId, staffId)).andExpect(status().isOk());
        send(post("/api/v1/compensation/policies"), """
            {"branchId":"%s","staffMemberId":"%s","compensationMode":"SUBSCRIPTION_SESSION_SHARE",
             "rateAmount":100,"effectiveFrom":"%s"}
            """.formatted(branchId, staffId, today.minusDays(1))).andExpect(status().isOk());
        return staffId;
    }

    private String discipline(String name) throws Exception {
        return create("/api/v1/scheduling/disciplines", """
            {"branchId":"%s","name":"%s %s","disciplineMode":"DIRECTED_CLASS","isDefaultOpen":false}
            """.formatted(branchId, name, UUID.randomUUID().toString().substring(0, 6)));
    }

    private ResultActions evaluate(String staffId) throws Exception {
        return mockMvc.perform(get("/api/v1/compensation/evaluate").header("Authorization", "Bearer " + token)
            .param("branchId", branchId.toString()).param("staffMemberId", staffId)
            .param("from", today.toString()).param("to", today.toString()));
    }

    private JsonNode attributions() throws Exception {
        return read(mockMvc.perform(get("/api/v1/compensation/attributions").header("Authorization", "Bearer " + token)
                .param("branchId", branchId.toString()).param("from", today.toString()).param("to", today.toString()))
            .andExpect(status().isOk()).andReturn());
    }

    @Test
    void comboPlanPaysEachCoachItsShareAndTheOperatorCanCorrectAVisit() throws Exception {
        String crossfit = discipline("CrossFit");
        String gym = discipline("Musculacion");
        String crossfitCoach = coach(crossfit);
        String gymCoach = coach(gym);

        String document = "CI-" + UUID.randomUUID().toString().substring(0, 8);
        String customerId = create("/api/v1/customers", """
            {"fullName":"Socio Combo","documentNumber":"%s","phone":"70000001"}
            """.formatted(document));
        String planId = create("/api/v1/subscription-plans", """
            {"name":"Combo %s","planMode":"SESSION_PACK","totalSessions":10,"durationDays":30,
             "branchScope":"SINGLE_BRANCH","defaultBranchId":"%s"}
            """.formatted(document, branchId));
        send(put("/api/v1/subscription-plans/{id}/disciplines", planId), """
            [{"disciplineId":"%s","scheduleMode":"OPEN","dailyLimit":1,"revenueWeightPct":70},
             {"disciplineId":"%s","scheduleMode":"OPEN","revenueWeightPct":30}]
            """.formatted(crossfit, gym))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].priority").value(1))
            .andExpect(jsonPath("$[1].revenueWeightPct").value(30.00));

        String subscriptionId = create("/api/v1/subscriptions/manual", """
            {"customerId":"%s","planId":"%s","branchId":"%s","startDate":"%s"}
            """.formatted(customerId, planId, branchId, today));
        jdbc.update("UPDATE customer_subscriptions SET paid_amount = 100 WHERE id = ?", UUID.fromString(subscriptionId));
        for (int visit = 0; visit < 2; visit++) {
            send(post("/api/v1/access/check-in"), """
                {"branchId":"%s","credentialType":"CI","credentialValue":"%s","clientEventId":"%s"}
                """.formatted(branchId, document, UUID.randomUUID()))
                .andExpect(jsonPath("$.decision").value("GRANTED"));
        }

        evaluate(crossfitCoach).andExpect(jsonPath("$.suggestedAmount").value(7.00));
        evaluate(gymCoach).andExpect(jsonPath("$.suggestedAmount").value(3.00));

        JsonNode second = null;
        for (JsonNode row : attributions()) {
            if (gym.equals(row.get("disciplineIds").path(0).asText())) {
                second = row;
            }
        }
        assertThat(second).as("el segundo ingreso va a musculación").isNotNull();
        send(put("/api/v1/compensation/attributions/{id}", second.get("attendanceId").asText()), """
            {"disciplineIds":["%s"],"notes":"Entró a CrossFit"}
            """.formatted(crossfit)).andExpect(status().isNoContent());

        // El ajuste gasta el cupo diario de CrossFit, así que el primer ingreso pasa a Musculación.
        String secondId = second.get("attendanceId").asText();
        String firstId = null;
        for (JsonNode row : attributions()) {
            if (secondId.equals(row.get("attendanceId").asText())) {
                assertThat(row.get("source").asText()).isEqualTo("OPERATOR_OVERRIDE");
                assertThat(row.get("disciplineIds").path(0).asText()).isEqualTo(crossfit);
            } else if (gym.equals(row.get("disciplineIds").path(0).asText())) {
                firstId = row.get("attendanceId").asText();
            }
        }
        assertThat(firstId).as("el primer ingreso pasa a musculación").isNotNull();

        // Con los dos asignados a CrossFit y seguidos, cuentan uno.
        send(put("/api/v1/compensation/attributions/{id}", firstId), """
            {"disciplineIds":["%s"]}
            """.formatted(crossfit)).andExpect(status().isNoContent());
        evaluate(crossfitCoach).andExpect(jsonPath("$.suggestedAmount").value(7.00));
        evaluate(gymCoach).andExpect(jsonPath("$.suggestedAmount").value(0.00));
        send(put("/api/v1/compensation/attributions/{id}", firstId), "{\"disciplineIds\":[]}")
            .andExpect(status().isNoContent());

        send(put("/api/v1/compensation/attributions/{id}", second.get("attendanceId").asText()), "{\"disciplineIds\":[]}")
            .andExpect(status().isNoContent());
        evaluate(gymCoach).andExpect(jsonPath("$.suggestedAmount").value(3.00));

        // Sin el paso manual en la regla, un ajuste no tendría efecto: se rechaza.
        send(put("/api/v1/compensation/attribution-rule?branchId=" + branchId), """
            {"chain":["PRIORITY_CASCADE"],"ordering":"PLAN_PRIORITY_FIRST","preMinutes":15,"postMinutes":15,"allowCashier":false}
            """).andExpect(status().isOk());
        send(put("/api/v1/compensation/attributions/{id}", second.get("attendanceId").asText()), """
            {"disciplineIds":["%s"]}
            """.formatted(crossfit))
            .andExpect(status().is4xxClientError())
            .andExpect(jsonPath("$.detail").value("La regla de esta sucursal no admite asignación manual."));
    }

    @Test
    void aVisitAlreadyPaidToACoachCannotBeAdjusted() throws Exception {
        String pilates = discipline("Pilates");
        String funcional = discipline("Funcional");
        String paidCoach = coach(pilates);
        String document = "CI-" + UUID.randomUUID().toString().substring(0, 8);
        String customerId = create("/api/v1/customers", """
            {"fullName":"Socio Pagado","documentNumber":"%s","phone":"70000003"}
            """.formatted(document));
        String planId = create("/api/v1/subscription-plans", """
            {"name":"Pagado %s","planMode":"DURATION","durationDays":30,"branchScope":"SINGLE_BRANCH","defaultBranchId":"%s"}
            """.formatted(document, branchId));
        send(put("/api/v1/subscription-plans/{id}/disciplines", planId), """
            [{"disciplineId":"%s","scheduleMode":"OPEN","revenueWeightPct":50},
             {"disciplineId":"%s","scheduleMode":"OPEN","revenueWeightPct":50}]
            """.formatted(pilates, funcional)).andExpect(status().isOk());
        create("/api/v1/subscriptions/manual", """
            {"customerId":"%s","planId":"%s","branchId":"%s","startDate":"%s"}
            """.formatted(customerId, planId, branchId, today));
        send(post("/api/v1/access/check-in"), """
            {"branchId":"%s","credentialType":"CI","credentialValue":"%s","clientEventId":"%s"}
            """.formatted(branchId, document, UUID.randomUUID()))
            .andExpect(jsonPath("$.decision").value("GRANTED"));
        JsonNode visit = visitOf(customerId);
        assertThat(visit.get("paid").asBoolean()).isFalse();

        create("/api/v1/compensation/settlements", """
            {"branchId":"%s","staffMemberId":"%s","periodFrom":"%s","periodTo":"%s","markAsPaid":true}
            """.formatted(branchId, paidCoach, today, today));

        assertThat(visitOf(customerId).get("paid").asBoolean()).isTrue();
        for (String body : new String[] {"{\"disciplineIds\":[\"" + funcional + "\"]}", "{\"disciplineIds\":[]}"}) {
            send(put("/api/v1/compensation/attributions/{id}", visit.get("attendanceId").asText()), body)
                .andExpect(status().is4xxClientError())
                .andExpect(jsonPath("$.detail").value("Este ingreso ya está en un período pagado y no se puede ajustar."));
        }
    }

    private JsonNode visitOf(String customerId) throws Exception {
        for (JsonNode row : attributions()) {
            if (customerId.equals(row.get("customerId").asText())) {
                return row;
            }
        }
        throw new AssertionError("El ingreso del socio no aparece");
    }

    @Test
    void plansOfSeveralBranchesOnlyTakeDisciplinesCommonToAll() throws Exception {
        String ofThisBranch = discipline("Spinning");
        String planId = create("/api/v1/subscription-plans", """
            {"name":"Multi %s","planMode":"DURATION","durationDays":30,"branchScope":"ALL_BRANCHES"}
            """.formatted(UUID.randomUUID().toString().substring(0, 6)));

        send(put("/api/v1/subscription-plans/{id}/disciplines", planId), """
            [{"disciplineId":"%s","scheduleMode":"OPEN","revenueWeightPct":100}]
            """.formatted(ofThisBranch))
            .andExpect(status().is4xxClientError())
            .andExpect(jsonPath("$.detail").value("Un plan de varias sucursales solo admite disciplinas comunes a todas."));
    }

    @Test
    void sharesMustAddUpToOneHundred() throws Exception {
        String discipline = discipline("Yoga");
        String planId = create("/api/v1/subscription-plans", """
            {"name":"Yoga %s","planMode":"DURATION","durationDays":30,"branchScope":"SINGLE_BRANCH","defaultBranchId":"%s"}
            """.formatted(UUID.randomUUID().toString().substring(0, 6), branchId));

        send(put("/api/v1/subscription-plans/{id}/disciplines", planId), """
            [{"disciplineId":"%s","scheduleMode":"OPEN","revenueWeightPct":90}]
            """.formatted(discipline))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.detail").value("El reparto entre disciplinas debe sumar 100 %."));
    }

    @Test
    void contractKeepsItsHabitualScheduleAndTheBranchItsRule() throws Exception {
        String discipline = discipline("Boxeo");
        String document = "CI-" + UUID.randomUUID().toString().substring(0, 8);
        String customerId = create("/api/v1/customers", """
            {"fullName":"Socio Horario","documentNumber":"%s","phone":"70000002"}
            """.formatted(document));
        String planId = create("/api/v1/subscription-plans", """
            {"name":"Box %s","planMode":"DURATION","durationDays":30,"branchScope":"SINGLE_BRANCH","defaultBranchId":"%s"}
            """.formatted(document, branchId));
        send(put("/api/v1/subscription-plans/{id}/disciplines", planId), """
            [{"disciplineId":"%s","scheduleMode":"REFERENTIAL","revenueWeightPct":100}]
            """.formatted(discipline)).andExpect(status().isOk());
        String subscriptionId = create("/api/v1/subscriptions/manual", """
            {"customerId":"%s","planId":"%s","branchId":"%s","startDate":"%s"}
            """.formatted(customerId, planId, branchId, today));

        send(put("/api/v1/subscriptions/{id}/schedules", subscriptionId), """
            [{"disciplineId":"%s","from":"19:00","to":"20:00","daysOfWeek":["MON","WED"]}]
            """.formatted(discipline)).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/subscriptions/{id}/schedules", subscriptionId).header("Authorization", "Bearer " + token))
            .andExpect(jsonPath("$[0].from").value("19:00:00"))
            .andExpect(jsonPath("$[0].daysOfWeek[1]").value("WED"));

        send(put("/api/v1/compensation/attribution-rule?branchId=" + branchId), """
            {"chain":["PRIORITY_CASCADE"],"ordering":"PLAN_PRIORITY_FIRST","preMinutes":10,"postMinutes":null,"allowCashier":true}
            """).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/compensation/attribution-rule").header("Authorization", "Bearer " + token)
                .param("branchId", branchId.toString()))
            .andExpect(jsonPath("$.chain[0]").value("PRIORITY_CASCADE"))
            .andExpect(jsonPath("$.preMinutes").value(10))
            .andExpect(jsonPath("$.allowCashier").value(true));

        send(post("/api/v1/compensation/discipline-warnings"), """
            {"branchId":"%s","disciplines":[{"disciplineId":"%s","revenueWeightPct":100}]}
            """.formatted(branchId, discipline))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0]").value(org.hamcrest.Matchers.containsString("ningún colaborador")));
    }
}
