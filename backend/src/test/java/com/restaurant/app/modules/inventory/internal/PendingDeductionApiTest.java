package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.common.domain.Branch;
import com.restaurant.app.core.common.domain.Tenant;
import com.restaurant.app.core.common.repository.BranchRepository;
import com.restaurant.app.core.common.repository.TenantRepository;
import com.restaurant.app.core.security.JwtService;
import com.restaurant.app.modules.inventory.api.CountApplyRequest;
import com.restaurant.app.modules.inventory.api.CountPreviewLineRequest;
import com.restaurant.app.modules.inventory.api.InventoryItemType;
import com.restaurant.app.modules.pos.api.ModifierItemSummary;
import com.restaurant.app.modules.pos.api.OrderItemSummary;
import com.restaurant.app.modules.pos.api.OrderPaidEvent;
import com.restaurant.app.modules.inventory.internal.warehouse.application.SalesCounters;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** TASK-1138: lo que ve el encargado en Inventario → Ventas sin descontar. */
@SpringBootTest
@ActiveProfiles("test")
class PendingDeductionApiTest {

    private static final String PATH = "/api/v1/inventory/pending-deductions";

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private JwtService jwtService;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private KardexService kardexService;
    @Autowired
    private InventoryCountService countService;
    @Autowired
    private InventoryItemRepository inventoryItemRepository;
    @Autowired
    private SalesCounters salesCounters;

    @Autowired
    private BranchStockRepository branchStockRepository;
    @Autowired
    private TenantRepository tenantRepository;
    @Autowired
    private BranchRepository branchRepository;

    private MockMvc mockMvc;
    private UUID tenantId;
    private UUID central;
    private UUID south;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        tenantId = tenantRepository.save(new Tenant("Pendientes " + UUID.randomUUID(), "pen-" + UUID.randomUUID())).getId();
        central = branchRepository.save(new Branch(tenantId, "Central", "America/La_Paz")).getId();
        south = branchRepository.save(new Branch(tenantId, "Sur", "America/La_Paz")).getId();
    }

    @Test
    @DisplayName("Lista las ventas pendientes de su sucursal, sin el error técnico")
    void listsPendingOfOwnBranch() throws Exception {
        failed(InventoryRecovery.SALE_DEDUCTION, central, "T-1", "NEEDS_ATTENTION");
        failed(InventoryRecovery.SALE_DEDUCTION, central, "T-2", "RESOLVED");
        failed(InventoryRecovery.SALE_DEDUCTION, south, "T-3", "RETRYING");
        failed("subscriptions.sale-activation", central, "T-4", "RETRYING");

        mockMvc.perform(as("inventory:read", get(PATH)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(1))
            .andExpect(jsonPath("$.content[0].ticketNumber").value("T-1"))
            .andExpect(jsonPath("$.content[0].products").value("2 × Hamburguesa"))
            .andExpect(jsonPath("$.content[0].status").value("NEEDS_ATTENTION"))
            .andExpect(content().string(not(containsString("detalle interno"))));
        mockMvc.perform(as("inventory:read", get(PATH).param("status", "RETRYING")))
            .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    @DisplayName("Muestra los productos que no se descontaron por un conteo posterior")
    void listsCoveredByCount() throws Exception {
        UUID beef = inventoryItemRepository.save(new InventoryItem(
            tenantId, null, "CARNE", "Carne", "UND", InventoryItemType.RAW, BigDecimal.ONE, BigDecimal.TEN, BigDecimal.ZERO, true
        )).getId();
        branchStockRepository.save(new BranchStock(tenantId, central, salesCounters.salesPointOf(tenantId, central), beef, BigDecimal.TEN, BigDecimal.ONE));
        countService.apply(tenantId, central, null, new CountApplyRequest(null, central, null, null,
            List.of(new CountPreviewLineRequest(beef, null, BigDecimal.TEN, null))));
        kardexService.processOrderDeduction(new OrderPaidEvent(
            UUID.randomUUID(), tenantId, central, UUID.randomUUID(), UUID.randomUUID(), "T-9",
            List.of(new OrderItemSummary(null, "Plato", 2, BigDecimal.TEN, BigDecimal.TEN, null, List.of(),
                List.of(new ModifierItemSummary(UUID.randomUUID(), "Extra", beef, BigDecimal.ONE)))),
            BigDecimal.TEN, "CASH", Instant.now().minusSeconds(3600)));

        mockMvc.perform(as("inventory:read", get(PATH).param("status", "COVERED_BY_COUNT")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(1))
            .andExpect(jsonPath("$.content[0].ticketNumber").value("T-9"))
            .andExpect(jsonPath("$.content[0].products").value("2 × Carne"))
            .andExpect(jsonPath("$.content[0].status").value("COVERED_BY_COUNT"))
            .andExpect(jsonPath("$.content[0].countedAt").isNotEmpty());
        mockMvc.perform(as("inventory:read", get(PATH))).andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    @DisplayName("Rechaza otra sucursal y a quien no puede ver Inventario")
    void rejectsOthers() throws Exception {
        mockMvc.perform(as("inventory:read", get(PATH).param("branchId", south.toString()))).andExpect(status().isForbidden());
        mockMvc.perform(as("pos:sell", get(PATH))).andExpect(status().isForbidden());
    }

    private MockHttpServletRequestBuilder as(String permission, MockHttpServletRequestBuilder request) {
        return request.header("Authorization", "Bearer " + jwtService.generateToken(
            UUID.randomUUID(), "encargado", "WAREHOUSE", tenantId, central, "pen", List.of(permission)));
    }

    private void failed(String process, UUID branchId, String ticket, String status) {
        Timestamp now = Timestamp.from(Instant.now());
        jdbc.update("""
            INSERT INTO failed_processes (id, tenant_id, branch_id, process, reference_id, label, detail, occurred_at,
                status, retries, failed_at, last_error)
            VALUES (?, ?, ?, ?, ?, ?, '2 × Hamburguesa', ?, ?, 0, ?, 'detalle interno')
            """, UUID.randomUUID(), tenantId, branchId, process, UUID.randomUUID(), ticket, now, status, now);
    }
}
