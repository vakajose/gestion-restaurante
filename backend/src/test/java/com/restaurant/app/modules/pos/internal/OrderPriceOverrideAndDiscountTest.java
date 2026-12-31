package com.restaurant.app.modules.pos.internal;

import com.restaurant.app.core.entitlements.api.TenantEntitlementService;
import com.restaurant.app.core.inventory.api.StockAvailabilityPort;
import com.restaurant.app.core.security.SystemPermissions;
import com.restaurant.app.core.security.TenantContext;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.core.security.api.UserPublicApi;
import com.restaurant.app.modules.catalog.api.CatalogPublicApi;
import com.restaurant.app.modules.catalog.api.DailyMenuPublicApi;
import com.restaurant.app.modules.company.api.BranchDto;
import com.restaurant.app.modules.company.api.BranchPublicApi;
import com.restaurant.app.modules.configuration.api.ConfigurationPublicApi;
import com.restaurant.app.modules.configuration.api.SystemParameter;
import com.restaurant.app.modules.finance.api.CashShiftDto;
import com.restaurant.app.modules.finance.api.FinancePublicApi;
import com.restaurant.app.modules.pos.api.CreateOrderItemRequest;
import com.restaurant.app.modules.pos.api.CreateOrderRequest;
import com.restaurant.app.modules.pos.api.OrderDto;
import com.restaurant.app.modules.pos.api.OrderPaidEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderPriceOverrideAndDiscountTest {

    @Mock
    private OrderRepository orderRepository;
    @Mock
    private OrderItemRepository orderItemRepository;
    @Mock
    private BranchPublicApi branchPublicApi;
    @Mock
    private CatalogPublicApi catalogPublicApi;
    @Mock
    private ApplicationEventPublisher eventPublisher;
    @Mock
    private PromotionRepository promotionRepository;
    @Mock
    private PromotionEngine promotionEngine;
    @Mock
    private FinancePublicApi financePublicApi;
    @Mock
    private DailyMenuPublicApi dailyMenuPublicApi;
    @Mock
    private UserPublicApi userPublicApi;
    @Mock
    private ConfigurationPublicApi configurationPublicApi;
    @Mock
    private TenantEntitlementService tenantEntitlementService;
    @Mock
    private ObjectProvider<StockAvailabilityPort> stockAvailabilityPortProvider;

    private OrderServiceImpl orderService;

    private final UUID tenantId = UUID.randomUUID();
    private final UUID branchId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();
    private final UUID cashShiftId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        orderService = new OrderServiceImpl(
            orderRepository,
            orderItemRepository,
            branchPublicApi,
            catalogPublicApi,
            eventPublisher,
            promotionRepository,
            promotionEngine,
            financePublicApi,
            dailyMenuPublicApi,
            userPublicApi,
            configurationPublicApi,
            tenantEntitlementService,
            stockAvailabilityPortProvider
        );

        lenient().when(branchPublicApi.getBranchById(tenantId, branchId)).thenReturn(
            new BranchDto(branchId, tenantId, "Principal", "Dir", "12345", "America/La_Paz", true, Instant.now())
        );

        lenient().when(financePublicApi.findShiftForSale(any(), any(), any(), anyBoolean())).thenReturn(
            Optional.of(new CashShiftDto(
                cashShiftId, tenantId, branchId, userId, "Admin", null, null,
                Instant.now(), null, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO, "OPEN", null, null, null, null
            ))
        );
    }

    @AfterEach
    void tearDown() {
        TenantContextHolder.set(null);
    }

    @Test
    @DisplayName("Rechazo 403 (AccessDeniedException) si el usuario intenta priceOverridden = true sin permiso pos:price_override")
    void shouldRejectWhenPriceOverriddenWithoutPermission() {
        // Usuario con rol CASHIER sin permiso pos:price_override
        TenantContext context = new TenantContext(tenantId, branchId, userId, "cashier1", "CASHIER", "demo-slug", Set.of("pos:access", "pos:order_create"));
        TenantContextHolder.set(context);

        CreateOrderRequest request = new CreateOrderRequest(
            UUID.randomUUID(),
            branchId,
            cashShiftId,
            "CASH",
            "Mesa 1",
            List.of(new CreateOrderItemRequest(
                UUID.randomUUID(),
                1,
                new BigDecimal("20.00"),
                null,
                null,
                List.of(),
                List.of(),
                null,
                List.of(),
                new BigDecimal("25.00"),
                "NONE",
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                true, // priceOverridden
                null
            ))
        );

        when(configurationPublicApi.getBoolean(eq(SystemParameter.POS_ALLOW_MANUAL_PRICE_OVERRIDE), eq(branchId), eq(tenantId)))
            .thenReturn(true);

        assertThatThrownBy(() -> orderService.createOrder(request))
            .isInstanceOf(AccessDeniedException.class)
            .hasMessageContaining("pos:price_override");
    }

    @Test
    @DisplayName("Rechazo 403 si pos.allow_manual_price_override está deshabilitado en configuración")
    void shouldRejectWhenParameterDisabledEvenWithPermission() {
        // Usuario con permiso pos:price_override
        TenantContext context = new TenantContext(tenantId, branchId, userId, "admin1", "BRANCH_MANAGER", "demo-slug", Set.of(SystemPermissions.POS_PRICE_OVERRIDE));
        TenantContextHolder.set(context);

        CreateOrderRequest request = new CreateOrderRequest(
            UUID.randomUUID(),
            branchId,
            cashShiftId,
            "CASH",
            "Mesa 2",
            List.of(new CreateOrderItemRequest(
                UUID.randomUUID(),
                1,
                new BigDecimal("30.00"),
                null,
                null,
                List.of(),
                List.of(),
                null,
                List.of(),
                new BigDecimal("35.00"),
                "NONE",
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                true,
                null
            ))
        );

        when(configurationPublicApi.getBoolean(eq(SystemParameter.POS_ALLOW_MANUAL_PRICE_OVERRIDE), eq(branchId), eq(tenantId)))
            .thenReturn(false); // Parámetro desactivado

        assertThatThrownBy(() -> orderService.createOrder(request))
            .isInstanceOf(AccessDeniedException.class)
            .hasMessageContaining("precio libre");
    }

    @Test
    @DisplayName("Cálculo neto exacto con descuentos por ítem y descuento en orden, cuadre en OrderPaidEvent")
    void shouldCalculateNetTotalsWithItemAndOrderDiscountsCorrectly() {
        // Usuario con permisos pos:price_override y pos:discount_apply
        TenantContext context = new TenantContext(tenantId, branchId, userId, "admin1", "ADMIN_TENANT", "demo-slug", SystemPermissions.ALL_PERMISSIONS);
        TenantContextHolder.set(context);

        UUID dish1 = UUID.randomUUID();
        // Ítem 1: Cantidad 2 a Bs 50 = Bs 100 bruto, con 10% de descuento en el ítem = Bs 10 descuento -> Bs 90 neto
        CreateOrderItemRequest item1 = new CreateOrderItemRequest(
            dish1,
            2,
            new BigDecimal("50.00"),
            null,
            null,
            List.of(),
            List.of(),
            null,
            List.of(),
            new BigDecimal("50.00"),
            "PERCENTAGE",
            new BigDecimal("10.00"),
            BigDecimal.ZERO,
            false,
            null
        );

        // Orden: Subtotal ítems = Bs 90. Descuento general fijo de Bs 15 -> Total a pagar Bs 75.00
        CreateOrderRequest request = new CreateOrderRequest(
            UUID.randomUUID(),
            branchId,
            cashShiftId,
            "CASH",
            "Venta con descuento compuesto",
            List.of(item1),
            null,
            "DINE_IN",
            "Cliente VIP",
            null,
            null,
            BigDecimal.ZERO,
            null,
            new BigDecimal("100.00"),
            new BigDecimal("10.00"),
            "FIXED",
            new BigDecimal("15.00"),
            BigDecimal.ZERO,
            null,
            false,
            null
        );

        when(orderRepository.saveAndFlush(any(Order.class))).thenAnswer(invocation -> {
            Order o = invocation.getArgument(0);
            return o;
        });

        OrderServiceImpl.CreateOrderResult result = orderService.createOrder(request);
        OrderDto orderDto = result.order();

        assertThat(orderDto).isNotNull();
        // Total esperado: 100 - 10 (descuento ítem) - 15 (descuento orden) = 75.00
        assertThat(orderDto.totalAmount()).isEqualByComparingTo(new BigDecimal("75.00"));
        assertThat(orderDto.subtotalBeforeDiscounts()).isEqualByComparingTo(new BigDecimal("100.00"));
        assertThat(orderDto.itemDiscountsTotal()).isEqualByComparingTo(new BigDecimal("10.00"));
        assertThat(orderDto.orderDiscountAmount()).isEqualByComparingTo(new BigDecimal("15.00"));

        // Verificar publicación del evento OrderPaidEvent con total exacto
        ArgumentCaptor<OrderPaidEvent> captor = ArgumentCaptor.forClass(OrderPaidEvent.class);
        verify(eventPublisher).publishEvent(captor.capture());
        OrderPaidEvent event = captor.getValue();
        assertThat(event.totalAmount()).isEqualByComparingTo(new BigDecimal("75.00"));
        verify(financePublicApi).recordSale(eq(tenantId), eq(branchId), eq(cashShiftId), eq("CASH"), eq(new BigDecimal("75.00")));
    }
}
