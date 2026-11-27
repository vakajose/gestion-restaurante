package com.restaurant.app.modules.pos;

import com.restaurant.app.core.common.domain.Branch;
import com.restaurant.app.core.common.domain.Tenant;
import com.restaurant.app.core.common.repository.BranchRepository;
import com.restaurant.app.core.common.repository.TenantRepository;
import com.restaurant.app.core.security.AppUser;
import com.restaurant.app.core.security.AppUserRepository;
import com.restaurant.app.core.security.SystemPermissions;
import com.restaurant.app.core.security.TenantContext;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.catalog.api.CatalogItemType;
import com.restaurant.app.modules.catalog.api.CatalogPublicApi;
import com.restaurant.app.modules.catalog.api.CategoryDto;
import com.restaurant.app.modules.catalog.api.CreateCategoryRequest;
import com.restaurant.app.modules.catalog.api.CreateDishRequest;
import com.restaurant.app.modules.catalog.api.DishDto;
import com.restaurant.app.modules.catalog.api.DishPriceDto;
import com.restaurant.app.modules.catalog.api.InventoryStrategy;
import com.restaurant.app.modules.configuration.api.ConfigurationPublicApi;
import com.restaurant.app.modules.configuration.api.SystemParameter;
import com.restaurant.app.modules.finance.api.CashShiftDto;
import com.restaurant.app.modules.finance.api.FinancePublicApi;
import com.restaurant.app.modules.finance.api.OpenShiftRequest;
import com.restaurant.app.modules.pos.api.CancelOrderRequest;
import com.restaurant.app.modules.pos.api.CreateOrderItemRequest;
import com.restaurant.app.modules.pos.api.CreateOrderRequest;
import com.restaurant.app.modules.pos.api.OrderCancelledEvent;
import com.restaurant.app.modules.pos.api.OrderDto;
import com.restaurant.app.modules.pos.api.OrderPaidEvent;
import com.restaurant.app.modules.pos.api.PosPublicApi;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@RecordApplicationEvents
@Transactional
class AgnosticPosAndCatalogIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ApplicationEvents applicationEvents;

    @Autowired
    private CatalogPublicApi catalogPublicApi;

    @Autowired
    private PosPublicApi posPublicApi;

    @Autowired
    private FinancePublicApi financePublicApi;

    @Autowired
    private ConfigurationPublicApi configurationPublicApi;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private BranchRepository branchRepository;

    @Autowired
    private AppUserRepository appUserRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private MockMvc mockMvc;
    private String jwtToken;
    private UUID tenantId;
    private UUID branchId;
    private UUID cashierId;
    private UUID cashShiftId;
    private UUID categoryId;

    @BeforeEach
    void setUp() throws Exception {
        this.mockMvc = MockMvcBuilders
            .webAppContextSetup(context)
            .apply(springSecurity())
            .build();

        String loginJson = """
            {
                "login": "admin",
                "password": "admin123"
            }
            """;

        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(loginJson))
            .andExpect(status().isOk())
            .andReturn();

        JsonNode loginNode = objectMapper.readTree(loginResult.getResponse().getContentAsString());
        this.jwtToken = loginNode.get("token").asText();

        Tenant tenant = tenantRepository.findByNitOrTaxId("12345678").orElseThrow();
        this.tenantId = tenant.getId();

        Branch branch = branchRepository.findByTenantId(tenantId).getFirst();
        this.branchId = branch.getId();

        AppUser admin = appUserRepository.findByTenantIdAndUsername(tenantId, "admin").orElseThrow();
        admin.setPinHash(passwordEncoder.encode("4321"));
        admin = appUserRepository.save(admin);
        this.cashierId = admin.getId();

        bindTenantContext(admin.getUsername(), admin.getRole(), tenant.getSlug());

        CategoryDto category = createCategoryViaHttp(new CreateCategoryRequest("Servicios " + UUID.randomUUID().toString().substring(0, 6), "tag", 99, "SRV"));
        this.categoryId = category.id();

        CashShiftDto shift = financePublicApi.findActiveShift(tenantId, branchId)
            .orElseGet(() -> financePublicApi.openShift(new OpenShiftRequest(branchId, BigDecimal.valueOf(100))));
        this.cashShiftId = shift.id();
    }

    private void bindTenantContext(String username, String role, String slug) {
        TenantContextHolder.set(new TenantContext(
            tenantId,
            branchId,
            cashierId,
            username,
            role,
            slug,
            SystemPermissions.ALL_PERMISSIONS,
            Set.of(branchId)
        ));
    }

    @AfterEach
    void tearDown() {
        TenantContextHolder.clear();
    }

    private CategoryDto createCategoryViaHttp(CreateCategoryRequest request) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/catalog/categories")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isCreated())
            .andReturn();
        return objectMapper.readValue(result.getResponse().getContentAsString(), CategoryDto.class);
    }

    private DishDto createDishViaHttp(CreateDishRequest request) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/catalog/dishes")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isCreated())
            .andReturn();
        return objectMapper.readValue(result.getResponse().getContentAsString(), DishDto.class);
    }

    @Test
    @DisplayName("Crear un ítem SERVICE fuerza COMMERCIAL_NO_INVENTORY y lo expone en el catálogo POS")
    void serviceItemForcesCommercialNoInventoryAndAppearsInPosCatalog() throws Exception {
        String uniqueCode = "SRV-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        DishDto created = createDishViaHttp(new CreateDishRequest(
            categoryId,
            branchId,
            uniqueCode,
            "Mensualidad Full",
            "Servicio mensual sin inventario físico",
            BigDecimal.valueOf(220),
            true,
            List.of(),
            InventoryStrategy.RECIPE_BOM_STRICT,
            null,
            null,
            CatalogItemType.SERVICE
        ));

        assertThat(created.itemType()).isEqualTo(CatalogItemType.SERVICE);
        assertThat(created.inventoryStrategy()).isEqualTo(InventoryStrategy.COMMERCIAL_NO_INVENTORY);

        List<DishPriceDto> catalog = catalogPublicApi.getActiveMenuForBranch(tenantId, branchId);
        assertThat(catalog)
            .anySatisfy(item -> {
                assertThat(item.dishId()).isEqualTo(created.id());
                assertThat(item.itemType()).isEqualTo(CatalogItemType.SERVICE);
                assertThat(item.inventoryStrategy()).isEqualTo(InventoryStrategy.COMMERCIAL_NO_INVENTORY);
            });
    }

    @Test
    @DisplayName("CreateOrderRequest propaga customerId lógico a OrderDto, OrderPaidEvent y OrderCancelledEvent")
    void orderPropagatesLogicalCustomerIdToPaidAndCancelledEvents() throws Exception {
        String uniqueCode = "SRV-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        DishDto serviceDish = createDishViaHttp(new CreateDishRequest(
            categoryId,
            branchId,
            uniqueCode,
            "Pase Diario",
            "Acceso por un día",
            BigDecimal.valueOf(25),
            true,
            List.of(),
            InventoryStrategy.COMMERCIAL_NO_INVENTORY,
            null,
            null,
            CatalogItemType.SERVICE
        ));

        UUID logicalCustomerId = UUID.randomUUID();
        String orderPayload = String.format("""
            {
                "clientTransactionId": "%s",
                "branchId": "%s",
                "cashShiftId": "%s",
                "paymentMethod": "QR",
                "notes": "Venta de servicio",
                "orderType": "DINE_IN",
                "customerName": "Carlos Mendoza",
                "customerId": "%s",
                "items": [
                    {
                        "dishId": "%s",
                        "quantity": 1,
                        "unitPrice": 25.00
                    }
                ]
            }
            """, UUID.randomUUID(), branchId, cashShiftId, logicalCustomerId, serviceDish.id());

        MvcResult orderResult = mockMvc.perform(post("/api/v1/pos/orders")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(orderPayload))
            .andExpect(status().isCreated())
            .andReturn();
        OrderDto created = objectMapper.readValue(orderResult.getResponse().getContentAsString(), OrderDto.class);

        assertThat(created.customerId()).isEqualTo(logicalCustomerId);
        assertThat(created.items()).hasSize(1);

        OrderPaidEvent paidEvent = applicationEvents.stream(OrderPaidEvent.class)
            .filter(e -> e.orderId().equals(created.id()))
            .findFirst()
            .orElseThrow();
        assertThat(paidEvent.customerId()).isEqualTo(logicalCustomerId);
        assertThat(paidEvent.items()).hasSize(1);
        assertThat(paidEvent.items().get(0).orderItemId()).isNotNull();

        Tenant tenant = tenantRepository.findById(tenantId).orElseThrow();
        bindTenantContext("admin", "ADMIN_TENANT", tenant.getSlug());

        posPublicApi.cancelOrder(
            tenantId,
            created.id(),
            new CancelOrderRequest(
                "CUSTOMER_RETRACTED",
                "Cliente desistió",
                "DIGITAL",
                false,
                "4321",
                null,
                "NO_PHYSICAL_IMPACT",
                "NONE"
            ),
            cashierId
        );

        OrderCancelledEvent cancelledEvent = applicationEvents.stream(OrderCancelledEvent.class)
            .filter(e -> e.orderId().equals(created.id()))
            .findFirst()
            .orElseThrow();
        assertThat(cancelledEvent.customerId()).isEqualTo(logicalCustomerId);
    }

    @Test
    @DisplayName("Parámetros pos.order_mode_visibility y pos.enabled_order_modes tienen defaults retrocompatibles")
    void orderModeParametersHaveRetrocompatibleDefaults() {
        String visibility = configurationPublicApi.getString(
            SystemParameter.POS_ORDER_MODE_VISIBILITY,
            branchId,
            tenantId
        );
        String enabledModes = configurationPublicApi.getString(
            SystemParameter.POS_ENABLED_ORDER_MODES,
            branchId,
            tenantId
        );

        assertThat(visibility).isEqualTo("ALWAYS");
        assertThat(enabledModes).isEqualTo("DINE_IN,TAKEOUT,SCHEDULED_PICKUP,DELIVERY");
    }
}
