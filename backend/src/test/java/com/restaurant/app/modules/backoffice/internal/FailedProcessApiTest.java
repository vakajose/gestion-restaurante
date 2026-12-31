package com.restaurant.app.modules.backoffice.internal;

import com.restaurant.app.core.common.domain.Branch;
import com.restaurant.app.core.common.domain.Tenant;
import com.restaurant.app.core.common.repository.BranchRepository;
import com.restaurant.app.core.common.repository.TenantRepository;
import com.restaurant.app.core.security.JwtService;
import com.restaurant.app.core.security.SystemPermissions;
import com.restaurant.app.modules.customers.api.CustomerCreatedEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** TASK-1138: Backoffice → Observabilidad → Procesos fallidos. */
@SpringBootTest
@ActiveProfiles("test")
class FailedProcessApiTest {

    private static final String PATH = "/api/v1/backoffice/observability/failed-processes";

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private PlatformAdminRepository adminRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private PlatformJwtService platformJwtService;
    @Autowired
    private JwtService tenantJwtService;
    @Autowired
    private TenantRepository tenantRepository;
    @Autowired
    private BranchRepository branchRepository;
    @Autowired
    private ApplicationEventPublisher events;
    @Autowired
    private TransactionTemplate transaction;
    @Autowired
    private JdbcTemplate jdbc;

    private MockMvc mockMvc;
    private String operator;
    private Tenant tenant;
    private UUID branchId;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        String name = "rec_" + UUID.randomUUID().toString().substring(0, 8);
        operator = "Bearer " + platformJwtService.generateToken(adminRepository.save(new PlatformAdmin(
            name, name + "@platform.local", "Operador", passwordEncoder.encode("RecPass2026!"), false,
            PlatformRole.PLATFORM_OPERATOR)));
        tenant = tenantRepository.save(new Tenant("Gimnasio " + name, name));
        branchId = branchRepository.save(new Branch(tenant.getId(), "Central", "America/La_Paz")).getId();
    }

    @Test
    @DisplayName("El operador ve el error con el nombre de la empresa y puede reintentar")
    void listsAndRetries() throws Exception {
        UUID id = pendingOnboarding();

        mockMvc.perform(get(PATH).param("tenantId", tenant.getId().toString()).header("Authorization", operator))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(1))
            .andExpect(jsonPath("$.content[0].tenantName").value(tenant.getLegalName()))
            .andExpect(jsonPath("$.content[0].process").value("subscriptions.customer-onboarding"))
            .andExpect(jsonPath("$.content[0].label").value("Ana Rojas"))
            .andExpect(jsonPath("$.content[0].lastError").value("sin conexión"));

        mockMvc.perform(post(PATH + "/{id}/retry", id).header("Authorization", operator))
            .andExpect(status().isAccepted());

        await().until(() -> "RESOLVED".equals(
            jdbc.queryForObject("SELECT status FROM failed_processes WHERE id = ?", String.class, id)));
        assertThat(jdbc.queryForObject(
            "SELECT COUNT(*) FROM platform_audit_logs WHERE action = 'FAILED_PROCESS_RETRIED' AND target_id = ?",
            Integer.class, id.toString())).isEqualTo(1);
    }

    @Test
    @DisplayName("Una sesión de empresa no entra")
    void rejectsTenantSessions() throws Exception {
        String admin = "Bearer " + tenantJwtService.generateToken(
            UUID.randomUUID(), "admin", "ADMIN_TENANT", tenant.getId(), branchId, "rec",
            List.copyOf(SystemPermissions.ALL_PERMISSIONS));

        mockMvc.perform(get(PATH).header("Authorization", admin)).andExpect(status().isUnauthorized());
        mockMvc.perform(post(PATH + "/{id}/retry", UUID.randomUUID()).header("Authorization", admin))
            .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Reintentar un proceso inexistente responde 404")
    void unknownProcess() throws Exception {
        mockMvc.perform(post(PATH + "/{id}/retry", UUID.randomUUID()).header("Authorization", operator))
            .andExpect(status().isNotFound());
    }

    /** Alta de socio real cuyo evento se deja como fallido, igual que lo encontraría la plataforma. */
    private UUID pendingOnboarding() {
        UUID customerId = UUID.randomUUID();
        transaction.executeWithoutResult(status -> events.publishEvent(new CustomerCreatedEvent(
            UUID.randomUUID(), tenant.getId(), branchId, customerId, "Ana Rojas", Instant.now())));
        String mine = "listener_id = 'subscriptions.customer-onboarding' AND serialized_event LIKE '%" + customerId + "%'";
        await().until(() -> jdbc.queryForObject(
            "SELECT COUNT(*) FROM event_publication WHERE status = 'COMPLETED' AND " + mine, Integer.class) == 1);
        jdbc.update("UPDATE event_publication SET status = 'FAILED', completion_date = NULL WHERE " + mine);

        UUID id = UUID.randomUUID();
        Timestamp now = Timestamp.from(Instant.now());
        jdbc.update("""
            INSERT INTO failed_processes (id, tenant_id, branch_id, process, reference_id, label, occurred_at,
                status, retries, failed_at, last_error)
            VALUES (?, ?, ?, 'subscriptions.customer-onboarding', ?, 'Ana Rojas', ?, 'NEEDS_ATTENTION', 5, ?, 'sin conexión')
            """, id, tenant.getId(), branchId, customerId, now, now);
        return id;
    }
}
