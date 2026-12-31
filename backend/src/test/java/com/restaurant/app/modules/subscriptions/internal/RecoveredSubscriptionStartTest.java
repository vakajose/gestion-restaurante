package com.restaurant.app.modules.subscriptions.internal;

import com.restaurant.app.core.common.domain.Branch;
import com.restaurant.app.core.common.domain.Tenant;
import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.repository.BranchRepository;
import com.restaurant.app.core.common.repository.TenantRepository;
import com.restaurant.app.core.recovery.api.ProcessRecovery;
import com.restaurant.app.core.recovery.api.RecoverableListener;
import com.restaurant.app.core.security.JwtService;
import com.restaurant.app.core.security.SystemPermissions;
import com.restaurant.app.modules.configuration.api.ConfigurationPublicApi;
import com.restaurant.app.modules.configuration.api.ParameterScope;
import com.restaurant.app.modules.configuration.api.SystemParameter;
import com.restaurant.app.modules.pos.api.OrderItemSummary;
import com.restaurant.app.modules.pos.api.OrderPaidEvent;
import com.restaurant.app.modules.subscriptions.api.CatalogItemKind;
import com.restaurant.app.modules.subscriptions.api.PlanMode;
import com.restaurant.app.modules.subscriptions.api.TriggerSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** TASK-1138: desde cuándo cuenta un plan que no se activó al cobrar. */
@SpringBootTest
@ActiveProfiles("test")
class RecoveredSubscriptionStartTest {

    private static final ZoneId LA_PAZ = ZoneId.of("America/La_Paz");

    @Autowired
    private SubscriptionEventListener listener;
    @Autowired
    private ProcessRecovery processRecovery;
    @Autowired
    private RecoverableListener<OrderPaidEvent> saleActivationRecovery;
    @Autowired
    private ConfigurationPublicApi configuration;
    @Autowired
    private CustomerSubscriptionRepository subscriptionRepository;
    @Autowired
    private SubscriptionPlanRepository planRepository;
    @Autowired
    private SubscriptionPlanTriggerRepository triggerRepository;
    @Autowired
    private TenantRepository tenantRepository;
    @Autowired
    private BranchRepository branchRepository;
    @Autowired
    private JwtService jwtService;
    @Autowired
    private WebApplicationContext context;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private JdbcTemplate jdbc;

    private final UUID dishId = UUID.randomUUID();
    private final LocalDate today = LocalDate.now(LA_PAZ);
    private final LocalDate paymentDate = today.minusDays(3);
    private UUID tenantId;
    private UUID branchId;
    private UUID customerId;

    @BeforeEach
    void setUp() throws Exception {
        tenantId = tenantRepository.save(new Tenant("Gimnasio " + UUID.randomUUID(), "gym-" + UUID.randomUUID())).getId();
        branchId = branchRepository.save(new Branch(tenantId, "Central", LA_PAZ.getId())).getId();
        customerId = createCustomer();
        SubscriptionPlan plan = new SubscriptionPlan(tenantId, "Mensual", PlanMode.DURATION);
        plan.setDurationDays(30);
        plan.setDefaultBranchId(branchId);
        planRepository.save(plan);
        triggerRepository.save(new SubscriptionPlanTrigger(
            tenantId, plan.getId(), TriggerSource.CATALOG_ITEM, dishId, CatalogItemKind.DISH, 1, true));
    }

    @Test
    @DisplayName("Por defecto, el plan recuperado cuenta desde la fecha de pago")
    void startsOnPaymentDateByDefault() {
        OrderPaidEvent sale = sale();
        failActivation(sale);

        listener.onOrderPaid(sale);

        assertThat(onlySubscription().getStartDate()).isEqualTo(paymentDate);
        assertThat(onlySubscription().getEndDate()).isEqualTo(paymentDate.plusDays(29));
    }

    @Test
    @DisplayName("Con Día de activación cuenta desde hoy")
    void startsOnActivationDate() {
        choose("ACTIVATION_DATE");
        OrderPaidEvent sale = sale();
        failActivation(sale);

        listener.onOrderPaid(sale);

        assertThat(onlySubscription().getStartDate()).isEqualTo(today);
    }

    @Test
    @DisplayName("Cambiar el parámetro después de la falla no afecta a ese socio")
    void laterChangesDoNotApply() {
        choose("ACTIVATION_DATE");
        OrderPaidEvent sale = sale();
        failActivation(sale);
        choose("PAYMENT_DATE");
        failActivation(sale);

        listener.onOrderPaid(sale);

        assertThat(onlySubscription().getStartDate()).isEqualTo(today);
    }

    @Test
    @DisplayName("Una activación sin fallas empieza hoy, como siempre")
    void normalActivation() {
        listener.onOrderPaid(sale());

        assertThat(onlySubscription().getStartDate()).isEqualTo(today);
    }

    @Test
    @DisplayName("Una venta anulada antes de activarse no da membresía")
    void cancelledSale() {
        OrderPaidEvent sale = sale();
        failActivation(sale);
        jdbc.update("""
            INSERT INTO orders (id, tenant_id, branch_id, ticket_number, order_status, total_amount, client_transaction_id,
                item_discounts_total, order_discount_type, order_discount_value, order_discount_amount,
                receipt_print_count, created_by, created_at, version)
            VALUES (?, ?, ?, 'T-GYM', 'CANCELLED', 10, ?, 0, 'NONE', 0, 0, 0, ?, ?, 0)
            """, sale.orderId(), tenantId, branchId, UUID.randomUUID(), UUID.randomUUID(), Timestamp.from(Instant.now()));

        listener.onOrderPaid(sale);

        await().until(() -> jdbc.queryForObject(
            "SELECT COUNT(*) FROM failed_processes WHERE status = 'RESOLVED' AND reference_id = ?",
            Integer.class, sale.orderId()) == 1);
        assertThat(subscriptions()).isEmpty();
    }

    private void failActivation(OrderPaidEvent sale) {
        assertThatThrownBy(() -> processRecovery.run(saleActivationRecovery, sale, () -> {
            throw new BusinessRuleException("falla simulada");
        })).isInstanceOf(BusinessRuleException.class);
    }

    private void choose(String start) {
        configuration.setOverride(SystemParameter.GYM_RECOVERED_SUBSCRIPTION_START, ParameterScope.TENANT,
            tenantId, null, start, null, "prueba");
    }

    private OrderPaidEvent sale() {
        OrderItemSummary line = new OrderItemSummary(
            dishId, "Mensualidad", 1, BigDecimal.TEN, BigDecimal.TEN, null, List.of(), List.of(), UUID.randomUUID());
        return new OrderPaidEvent(
            UUID.randomUUID(), tenantId, branchId, UUID.randomUUID(), UUID.randomUUID(), "T-GYM", List.of(line),
            BigDecimal.TEN, "CASH", paymentDate.atTime(22, 30).atZone(LA_PAZ).toInstant(), null, customerId, List.of());
    }

    private List<CustomerSubscription> subscriptions() {
        return subscriptionRepository.findByTenantIdAndCustomerIdOrderByEndDateDescCreatedAtDesc(tenantId, customerId);
    }

    private CustomerSubscription onlySubscription() {
        await().until(() -> !subscriptions().isEmpty());
        assertThat(subscriptions()).hasSize(1);
        return subscriptions().getFirst();
    }

    private UUID createCustomer() throws Exception {
        String token = "Bearer " + jwtService.generateToken(
            UUID.randomUUID(), "admin", "ADMIN_TENANT", tenantId, branchId, "gym", List.copyOf(SystemPermissions.ALL_PERMISSIONS));
        String response = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build()
            .perform(post("/api/v1/customers").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .content("{\"homeBranchId\": \"%s\", \"documentType\": \"CI\", \"documentNumber\": \"123\", \"fullName\": \"Ana Rojas\"}"
                    .formatted(branchId)))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        return UUID.fromString(objectMapper.readTree(response).get("id").asString());
    }
}
