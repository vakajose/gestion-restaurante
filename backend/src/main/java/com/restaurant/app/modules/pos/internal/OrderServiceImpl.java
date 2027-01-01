package com.restaurant.app.modules.pos.internal;

import com.restaurant.app.core.audit.api.AuditCategory;
import com.restaurant.app.core.audit.api.AuditSeverity;
import com.restaurant.app.core.audit.api.TenantAuditEvent;
import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.common.exception.InsufficientStockException;
import com.restaurant.app.core.common.exception.ShiftRequiredException;
import com.restaurant.app.core.common.exception.UnauthorizedOperationException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.core.entitlements.api.QuotaResource;
import com.restaurant.app.core.entitlements.api.TenantEntitlementService;
import com.restaurant.app.core.inventory.api.StockAvailabilityPort;
import com.restaurant.app.core.security.SystemPermissions;
import com.restaurant.app.core.security.TenantContext;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.core.security.api.UserPublicApi;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import com.restaurant.app.modules.catalog.api.BranchServiceSessionDto;
import com.restaurant.app.modules.catalog.api.CatalogPublicApi;
import com.restaurant.app.modules.catalog.api.ComboDto;
import com.restaurant.app.modules.catalog.api.ComboItemDto;
import com.restaurant.app.modules.catalog.api.DailyMenuDto;
import com.restaurant.app.modules.catalog.api.DailyMenuPublicApi;
import com.restaurant.app.modules.catalog.api.DishDto;
import com.restaurant.app.modules.catalog.api.ShiftMenuDto;
import com.restaurant.app.modules.catalog.api.ShiftMenuItemDto;
import com.restaurant.app.modules.company.api.BranchPublicApi;
import com.restaurant.app.modules.configuration.api.ConfigurationPublicApi;
import com.restaurant.app.modules.configuration.api.SystemParameter;
import com.restaurant.app.modules.finance.api.RegisterRefundCommand;
import com.restaurant.app.modules.finance.api.CashShiftDto;
import com.restaurant.app.modules.finance.api.FinancePublicApi;
import com.restaurant.app.modules.finance.api.ShiftAuthorizationDto;
import com.restaurant.app.modules.finance.api.ValidatePinResponse;
import com.restaurant.app.modules.pos.api.CancelOrderRequest;
import com.restaurant.app.modules.pos.api.CreateOrderItemRequest;
import com.restaurant.app.modules.pos.api.CreateOrderRequest;
import com.restaurant.app.modules.pos.api.ModifierItemSummary;
import com.restaurant.app.modules.pos.api.OrderCancelledEvent;
import com.restaurant.app.modules.pos.api.OrderDto;
import com.restaurant.app.modules.pos.api.OrderItemDto;
import com.restaurant.app.modules.pos.api.OrderItemModifierDto;
import com.restaurant.app.modules.pos.api.OrderItemSelectionDto;
import com.restaurant.app.modules.pos.api.OrderItemSelectionRequest;
import com.restaurant.app.modules.pos.api.OrderItemSummary;
import com.restaurant.app.modules.pos.api.OrderPaidEvent;
import com.restaurant.app.modules.pos.api.OrderPaymentDto;
import com.restaurant.app.modules.pos.api.SelectedModifierRequest;
import com.restaurant.app.modules.pos.api.SyncOrdersRequest;
import com.restaurant.app.modules.pos.api.SyncOrdersResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import com.restaurant.app.modules.pos.api.PosPublicApi;
import com.restaurant.app.modules.pos.api.ShiftSalesSummaryDto;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional
class OrderServiceImpl implements PosPublicApi {

    private static final String DEFAULT_TIMEZONE = "America/La_Paz";

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final BranchPublicApi branchPublicApi;
    private final CatalogPublicApi catalogPublicApi;
    private final ApplicationEventPublisher eventPublisher;
    private final PromotionRepository promotionRepository;
    private final PromotionEngine promotionEngine;
    private final com.restaurant.app.modules.finance.api.FinancePublicApi financePublicApi;
    private final DailyMenuPublicApi dailyMenuPublicApi;
    private final UserPublicApi userPublicApi;
    private final ConfigurationPublicApi configurationPublicApi;
    private final TenantEntitlementService tenantEntitlementService;
    private final ObjectProvider<StockAvailabilityPort> stockAvailabilityPortProvider;

    OrderServiceImpl(
        OrderRepository orderRepository,
        OrderItemRepository orderItemRepository,
        BranchPublicApi branchPublicApi,
        CatalogPublicApi catalogPublicApi,
        ApplicationEventPublisher eventPublisher,
        PromotionRepository promotionRepository,
        PromotionEngine promotionEngine,
        com.restaurant.app.modules.finance.api.FinancePublicApi financePublicApi,
        DailyMenuPublicApi dailyMenuPublicApi,
        UserPublicApi userPublicApi,
        ConfigurationPublicApi configurationPublicApi,
        TenantEntitlementService tenantEntitlementService,
        ObjectProvider<StockAvailabilityPort> stockAvailabilityPortProvider
    ) {
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.branchPublicApi = branchPublicApi;
        this.catalogPublicApi = catalogPublicApi;
        this.eventPublisher = eventPublisher;
        this.promotionRepository = promotionRepository;
        this.promotionEngine = promotionEngine;
        this.financePublicApi = financePublicApi;
        this.dailyMenuPublicApi = dailyMenuPublicApi;
        this.userPublicApi = userPublicApi;
        this.configurationPublicApi = configurationPublicApi;
        this.tenantEntitlementService = tenantEntitlementService;
        this.stockAvailabilityPortProvider = stockAvailabilityPortProvider;
    }

    record CreateOrderResult(OrderDto order, boolean isNew) {
    }

    private UUID currentTenantId() {
        UUID tenantId = TenantContextHolder.getTenantId();
        if (tenantId == null) {
            throw new UnauthorizedOperationException("Contexto de tenant requerido para esta operación");
        }
        return tenantId;
    }

    private UUID currentUserId() {
        UUID userId = TenantContextHolder.getUserId();
        if (userId == null) {
            throw new UnauthorizedOperationException("Contexto de usuario requerido para registrar órdenes");
        }
        return userId;
    }

    private boolean isSpringSecurityAuthorized(String permission) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) {
            return false;
        }
        return auth.getAuthorities().stream().anyMatch(a ->
            a.getAuthority().equals(permission) ||
            a.getAuthority().equals("*") ||
            a.getAuthority().equals("ROLE_ADMIN_TENANT") ||
            a.getAuthority().equals("ROLE_SUPERADMIN") ||
            a.getAuthority().equals("ADMIN_TENANT") ||
            a.getAuthority().equals("SUPERADMIN")
        );
    }

    @Override
    public OrderDto placeOrder(CreateOrderRequest request) {
        return createOrder(request).order();
    }

    public CreateOrderResult createOrder(CreateOrderRequest request) {
        return createOrder(request, false);
    }

    /** @param late venta hecha sin conexión, que conserva su turno original aunque ya se haya cerrado */
    private CreateOrderResult createOrder(CreateOrderRequest request, boolean late) {
        UUID tenantId = currentTenantId();
        UUID userId = currentUserId();

        UUID clientTxId = request.clientTransactionId() != null
            ? request.clientTransactionId()
            : UUID.randomUUID();

        // 1. Idempotencia estricta: si ya existe por clientTransactionId para el tenant, retornar la existente
        Optional<Order> existingOpt = orderRepository.findByTenantIdAndClientTransactionId(tenantId, clientTxId);
        if (existingOpt.isPresent()) {
            return new CreateOrderResult(toOrderDto(existingOpt.get()), false);
        }

        // 1.1. Entitlements de plataforma (bloqueos operativos o exceso sin resolver tras downgrade)
        tenantEntitlementService.assertPosAndShiftOperationsAllowed(tenantId);

        // 2. Validaciones básicas
        if (request.branchId() == null) {
            throw new ValidationException("El branchId es obligatorio");
        }
        if (request.items() == null || request.items().isEmpty()) {
            throw new ValidationException("La orden debe contener al menos un ítem");
        }

        // 2.1. Cuota mensual de órdenes según zona horaria local de la sucursal (ADR-0006)
        ZoneId branchZoneId = getBranchZoneId(request.branchId());
        LocalDate branchToday = LocalDate.now(branchZoneId);
        Instant monthStart = branchToday.withDayOfMonth(1).atStartOfDay(branchZoneId).toInstant();
        Instant nextMonthStart = branchToday.withDayOfMonth(1).plusMonths(1).atStartOfDay(branchZoneId).toInstant();
        long currentMonthOrders = orderRepository.countActiveOrdersInRange(tenantId, monthStart, nextMonthStart);
        tenantEntitlementService.assertQuotaAvailable(tenantId, QuotaResource.MONTHLY_ORDERS, currentMonthOrders + 1);

        // 3. Intención de pago y estado inicial
        boolean hasPaymentIntent = (request.payments() != null && !request.payments().isEmpty())
            || (request.paymentMethod() != null && !request.paymentMethod().isBlank());
        String orderStatus = hasPaymentIntent ? "PAID" : "WAITING";
        Instant closedAt = hasPaymentIntent ? Instant.now() : null;

        // 3.1. Invariante Estricto de Turno Abierto en POS (ADR-0013 / PB-041)
        UUID cashShiftId = financePublicApi.findShiftForSale(tenantId, request.branchId(), request.cashShiftId(), late)
            .map(CashShiftDto::id)
            .orElseThrow(ShiftRequiredException::new);

        // 4. Generación de ticket_number secuencial diario por sucursal
        String ticketNumber = generateDailyTicketNumber(tenantId, request.branchId());

        // 4.1. Resolución de menú activo y validación de combos dinámicos (PB-061)
        Map<UUID, ComboDto> comboCache = new HashMap<>();
        boolean hasComboItems = request.items().stream().anyMatch(i -> i.comboId() != null);
        Set<UUID> restrictedMenuDishIds = hasComboItems
            ? resolveRestrictedDailyMenuDishIds(tenantId, request.branchId(), cashShiftId)
            : null;

        // 4.2. Validación de Seguridad RBAC y Precio Libre / Descuentos Granulares (TASK-715)
        boolean isPriceOverridden = Boolean.TRUE.equals(request.priceOverridden())
            || request.items().stream().anyMatch(i -> Boolean.TRUE.equals(i.priceOverridden()));

        boolean hasOrderDiscount = (request.orderDiscountAmount() != null && request.orderDiscountAmount().compareTo(BigDecimal.ZERO) > 0)
            || (request.orderDiscountType() != null && !"NONE".equalsIgnoreCase(request.orderDiscountType()) && request.orderDiscountValue() != null && request.orderDiscountValue().compareTo(BigDecimal.ZERO) > 0);

        boolean hasItemDiscount = request.items().stream().anyMatch(i ->
            (i.discountAmount() != null && i.discountAmount().compareTo(BigDecimal.ZERO) > 0)
            || (i.discountType() != null && !"NONE".equalsIgnoreCase(i.discountType()) && i.discountValue() != null && i.discountValue().compareTo(BigDecimal.ZERO) > 0)
        );

        TenantContext tenantContext = TenantContextHolder.getContext().orElse(null);
        boolean hasPriceOverridePerm = (tenantContext != null && tenantContext.hasPermission(SystemPermissions.POS_PRICE_OVERRIDE))
            || isSpringSecurityAuthorized(SystemPermissions.POS_PRICE_OVERRIDE);

        boolean hasDiscountApplyPerm = (tenantContext != null && (tenantContext.hasPermission(SystemPermissions.POS_DISCOUNT_APPLY) || tenantContext.hasPermission(SystemPermissions.POS_PRICE_OVERRIDE)))
            || isSpringSecurityAuthorized(SystemPermissions.POS_DISCOUNT_APPLY)
            || isSpringSecurityAuthorized(SystemPermissions.POS_PRICE_OVERRIDE);

        if (isPriceOverridden) {
            boolean allowManualOverride = configurationPublicApi.getBoolean(
                SystemParameter.POS_ALLOW_MANUAL_PRICE_OVERRIDE,
                request.branchId(),
                tenantId
            );
            if (!allowManualOverride) {
                throw new AccessDeniedException(
                    "La modificación manual de precios (precio libre) está deshabilitada en la sucursal"
                );
            }
            if (!hasPriceOverridePerm) {
                throw new AccessDeniedException(
                    "No cuenta con autorización para sobreescribir precios manualmente (pos:price_override)"
                );
            }
        }

        if ((hasOrderDiscount || hasItemDiscount) && !hasDiscountApplyPerm) {
            throw new AccessDeniedException(
                "No cuenta con autorización para aplicar descuentos (pos:discount_apply)"
            );
        }

        // 5. Cálculo de totales y creación de ítems
        BigDecimal subtotalBeforeDiscountsTotal = BigDecimal.ZERO;
        BigDecimal itemDiscountsTotal = BigDecimal.ZERO;
        BigDecimal totalAmount = BigDecimal.ZERO;
        List<OrderItem> orderItems = new ArrayList<>();

        for (CreateOrderItemRequest itemReq : request.items()) {
            if (itemReq.dishId() == null && itemReq.comboId() == null && itemReq.dailyMenuId() == null) {
                throw new ValidationException("El dishId, comboId o dailyMenuId es obligatorio para todos los ítems");
            }
            if (itemReq.quantity() <= 0) {
                throw new ValidationException("La cantidad debe ser mayor a 0");
            }
            if (itemReq.unitPrice() == null || itemReq.unitPrice().compareTo(BigDecimal.ZERO) < 0) {
                throw new ValidationException("El precio unitario no puede ser nulo ni negativo");
            }

            if (itemReq.comboId() != null) {
                validateComboOrderItem(tenantId, request.branchId(), itemReq, restrictedMenuDishIds, comboCache);
            } else if (itemReq.dishId() != null) {
                catalogPublicApi.findDishById(itemReq.dishId()).ifPresent(dish -> {
                    if (!dish.isActive()) {
                        throw new BusinessRuleException("El producto o servicio '" + dish.name() + "' no está activo.");
                    }
                });
            }

            BigDecimal resolvedUnitPrice = itemReq.unitPrice();
            if (itemReq.dishId() != null && itemReq.comboId() == null && !Boolean.TRUE.equals(itemReq.priceOverridden())) {
                resolvedUnitPrice = dailyMenuPublicApi
                    .findActiveDailyMenuOverridePrice(tenantId, request.branchId(), cashShiftId, itemReq.dishId())
                    .orElse(itemReq.unitPrice());
            }

            BigDecimal unitPrice = resolvedUnitPrice.setScale(2, RoundingMode.HALF_UP);
            BigDecimal extraModifiersPrice = BigDecimal.ZERO;
            List<OrderItemModifier> itemModifiers = new ArrayList<>();

            if (itemReq.selectedModifiers() != null) {
                for (SelectedModifierRequest modReq : itemReq.selectedModifiers()) {
                    BigDecimal modPrice = modReq.unitPrice() != null ? modReq.unitPrice().setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
                    extraModifiersPrice = extraModifiersPrice.add(modPrice);
                    OrderItemModifier oim = new OrderItemModifier(
                        tenantId,
                        request.branchId(),
                        modReq.modifierId(),
                        modReq.name(),
                        modPrice,
                        modReq.inventoryItemId(),
                        modReq.quantityConsumed()
                    );
                    itemModifiers.add(oim);
                }
            }

            BigDecimal extraSelectionPrice = BigDecimal.ZERO;
            List<OrderItemSelection> itemSelections = new ArrayList<>();
            if (itemReq.selections() != null) {
                for (OrderItemSelectionRequest selReq : itemReq.selections()) {
                    BigDecimal adj = selReq.priceAdjustment() != null
                        ? selReq.priceAdjustment().setScale(2, RoundingMode.HALF_UP)
                        : BigDecimal.ZERO;
                    extraSelectionPrice = extraSelectionPrice.add(adj);
                    OrderItemSelection ois = new OrderItemSelection(
                        selReq.slotLabel(),
                        selReq.selectedDishId(),
                        selReq.quantity(),
                        adj
                    );
                    itemSelections.add(ois);
                }
            }

            BigDecimal effectiveUnitPrice = unitPrice.add(extraModifiersPrice).add(extraSelectionPrice).setScale(2, RoundingMode.HALF_UP);
            if (effectiveUnitPrice.compareTo(BigDecimal.ZERO) < 0) {
                effectiveUnitPrice = BigDecimal.ZERO;
            }

            BigDecimal itemRawSubtotal = effectiveUnitPrice.multiply(BigDecimal.valueOf(itemReq.quantity())).setScale(2, RoundingMode.HALF_UP);
            subtotalBeforeDiscountsTotal = subtotalBeforeDiscountsTotal.add(itemRawSubtotal);

            BigDecimal itemDiscount = BigDecimal.ZERO;
            if (itemReq.discountAmount() != null && itemReq.discountAmount().compareTo(BigDecimal.ZERO) > 0) {
                itemDiscount = itemReq.discountAmount().min(itemRawSubtotal).setScale(2, RoundingMode.HALF_UP);
            } else if ("PERCENTAGE".equalsIgnoreCase(itemReq.discountType()) && itemReq.discountValue() != null && itemReq.discountValue().compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal rate = itemReq.discountValue().divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP);
                itemDiscount = itemRawSubtotal.multiply(rate).setScale(2, RoundingMode.HALF_UP);
            } else if ("FIXED".equalsIgnoreCase(itemReq.discountType()) && itemReq.discountValue() != null && itemReq.discountValue().compareTo(BigDecimal.ZERO) > 0) {
                itemDiscount = itemReq.discountValue().min(itemRawSubtotal).setScale(2, RoundingMode.HALF_UP);
            }

            itemDiscountsTotal = itemDiscountsTotal.add(itemDiscount);
            BigDecimal itemNetSubtotal = itemRawSubtotal.subtract(itemDiscount).max(BigDecimal.ZERO);
            totalAmount = totalAmount.add(itemNetSubtotal);

            OrderItem item = new OrderItem(
                tenantId,
                request.branchId(),
                itemReq.dishId(),
                itemReq.quantity(),
                effectiveUnitPrice,
                itemNetSubtotal,
                itemReq.notes(),
                itemReq.comboId()
            );
            item.setDailyMenuId(itemReq.dailyMenuId());
            item.setOriginalUnitPrice(itemReq.originalUnitPrice() != null ? itemReq.originalUnitPrice().setScale(2, RoundingMode.HALF_UP) : unitPrice);
            item.setDiscountType(itemReq.discountType() != null ? itemReq.discountType().trim().toUpperCase() : "NONE");
            item.setDiscountValue(itemReq.discountValue() != null ? itemReq.discountValue().setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO);
            item.setDiscountAmount(itemDiscount);
            item.setPriceOverridden(Boolean.TRUE.equals(itemReq.priceOverridden()));
            item.setAppliedRuleId(itemReq.appliedRuleId());

            for (OrderItemModifier oim : itemModifiers) {
                item.addModifier(oim);
            }
            for (OrderItemSelection ois : itemSelections) {
                item.addSelection(ois);
            }
            orderItems.add(item);
        }

        // 5.1. Descuento general de orden (manual o regla de orden)
        BigDecimal orderDiscountAmount = BigDecimal.ZERO;
        if (request.orderDiscountAmount() != null && request.orderDiscountAmount().compareTo(BigDecimal.ZERO) > 0) {
            orderDiscountAmount = request.orderDiscountAmount().min(totalAmount).setScale(2, RoundingMode.HALF_UP);
        } else if ("PERCENTAGE".equalsIgnoreCase(request.orderDiscountType()) && request.orderDiscountValue() != null && request.orderDiscountValue().compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal rate = request.orderDiscountValue().divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP);
            orderDiscountAmount = totalAmount.multiply(rate).setScale(2, RoundingMode.HALF_UP);
        } else if ("FIXED".equalsIgnoreCase(request.orderDiscountType()) && request.orderDiscountValue() != null && request.orderDiscountValue().compareTo(BigDecimal.ZERO) > 0) {
            orderDiscountAmount = request.orderDiscountValue().min(totalAmount).setScale(2, RoundingMode.HALF_UP);
        }
        totalAmount = totalAmount.subtract(orderDiscountAmount).max(BigDecimal.ZERO);

        totalAmount = totalAmount.setScale(2, RoundingMode.HALF_UP);

        // 5.1. Evaluación y aplicación de promociones temporales (ADR-0006)
        String branchTimezone = getBranchZoneId(request.branchId()).getId();
        Instant now = Instant.now();
        Promotion applicablePromo = null;

        if (request.appliedPromotionId() != null) {
            Promotion promo = promotionRepository.findByIdAndTenantIdAndDeletedAtIsNull(request.appliedPromotionId(), tenantId)
                .orElseThrow(() -> new EntityNotFoundException("Promoción", request.appliedPromotionId()));
            if (!promotionEngine.isPromotionActiveNow(promo, now, branchTimezone, request.branchId())) {
                throw new BusinessRuleException("La promoción solicitada no está vigente en este horario para la sucursal");
            }
            applicablePromo = promo;
        } else {
            List<Promotion> activePromos = promotionRepository.findActiveWithBranchesByTenantId(tenantId);
            for (Promotion promo : activePromos) {
                if ("AUTOMATIC".equalsIgnoreCase(promo.getApplicationMode()) &&
                    promotionEngine.isPromotionActiveNow(promo, now, branchTimezone, request.branchId())) {
                    applicablePromo = promo;
                    break;
                }
            }
        }

        if (applicablePromo != null) {
            BigDecimal minOrder = applicablePromo.getMinOrderAmount() != null ? applicablePromo.getMinOrderAmount() : BigDecimal.ZERO;
            if (totalAmount.compareTo(minOrder) >= 0) {
                String scope = applicablePromo.getScope();
                if ("GLOBAL".equalsIgnoreCase(scope)) {
                    BigDecimal globalDiscount = BigDecimal.ZERO;
                    if ("PERCENTAGE".equalsIgnoreCase(applicablePromo.getDiscountType())) {
                        BigDecimal rate = applicablePromo.getDiscountValue().divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP);
                        for (OrderItem item : orderItems) {
                            BigDecimal itemDisc = item.getSubtotal().multiply(rate).setScale(2, RoundingMode.HALF_UP);
                            item.setDiscountAmount(itemDisc);
                            globalDiscount = globalDiscount.add(itemDisc);
                        }
                    } else if ("FIXED_AMOUNT".equalsIgnoreCase(applicablePromo.getDiscountType())) {
                        BigDecimal remaining = applicablePromo.getDiscountValue().min(totalAmount);
                        globalDiscount = remaining;
                        for (OrderItem item : orderItems) {
                            if (remaining.compareTo(BigDecimal.ZERO) <= 0) break;
                            BigDecimal d = item.getSubtotal().min(remaining);
                            item.setDiscountAmount(d);
                            remaining = remaining.subtract(d);
                        }
                    }
                    totalAmount = totalAmount.subtract(globalDiscount);
                } else {
                    // CATEGORY o DISH
                    BigDecimal itemsDiscount = BigDecimal.ZERO;
                    for (OrderItem item : orderItems) {
                        UUID catId = item.getDishId() != null
                            ? catalogPublicApi.findDishById(item.getDishId()).map(DishDto::categoryId).orElse(null)
                            : (item.getComboId() != null
                                ? catalogPublicApi.findComboById(item.getComboId()).map(ComboDto::categoryId).orElse(null)
                                : null);
                        BigDecimal d = promotionEngine.calculateItemDiscount(applicablePromo, item.getDishId(), catId, item.getSubtotal());
                        if (d.compareTo(BigDecimal.ZERO) > 0) {
                            item.setDiscountAmount(d);
                            itemsDiscount = itemsDiscount.add(d);
                        }
                    }
                    totalAmount = totalAmount.subtract(itemsDiscount);
                }
            }
        }

        if (totalAmount.compareTo(BigDecimal.ZERO) < 0) {
            totalAmount = BigDecimal.ZERO;
        }

        // 5.1b. Validación preventiva de stock efectivo vendible (Bloquea antes de consumir cupos o persistir orden)
        StockAvailabilityPort stockAvailabilityPort = stockAvailabilityPortProvider != null
            ? stockAvailabilityPortProvider.getIfAvailable()
            : null;
        if (stockAvailabilityPort != null) {
            List<StockAvailabilityPort.SellableStockDemand> demands = new ArrayList<>();
            for (CreateOrderItemRequest itemReq : request.items()) {
                List<UUID> compIds = List.of();
                if (itemReq.comboId() != null) {
                    compIds = resolveComboUnitComponentDishIds(
                        itemReq.comboId(),
                        itemReq.selections(),
                        itemReq.componentDishIds(),
                        comboCache
                    );
                } else if (itemReq.selections() != null && !itemReq.selections().isEmpty()) {
                    compIds = itemReq.selections().stream()
                        .map(OrderItemSelectionRequest::selectedDishId)
                        .filter(java.util.Objects::nonNull)
                        .toList();
                } else if (itemReq.componentDishIds() != null && !itemReq.componentDishIds().isEmpty()) {
                    compIds = itemReq.componentDishIds();
                }
                List<StockAvailabilityPort.ModifierStockDemand> modDemands = itemReq.selectedModifiers() != null
                    ? itemReq.selectedModifiers().stream()
                        .filter(m -> m.inventoryItemId() != null && m.quantityConsumed() != null
                            && m.quantityConsumed().compareTo(BigDecimal.ZERO) > 0)
                        .map(m -> new StockAvailabilityPort.ModifierStockDemand(
                            m.inventoryItemId(), m.name(), m.quantityConsumed()
                        ))
                        .toList()
                    : List.of();
                demands.add(new StockAvailabilityPort.SellableStockDemand(
                    itemReq.dishId(),
                    null,
                    itemReq.quantity(),
                    compIds,
                    modDemands
                ));
            }
            StockAvailabilityPort.StockAvailabilityResult availResult = stockAvailabilityPort
                .checkSellableAvailability(tenantId, request.branchId(), demands);
            if (!availResult.available()) {
                throw new InsufficientStockException(String.join("; ", availResult.deficitMessages()));
            }
        }

        // 5.2. Invariante de Control Atómico de Cupos de Menú Diario (ADR-0015 / PB-034)
        Map<UUID, Integer> dishQuantities = new HashMap<>();
        for (CreateOrderItemRequest itemReq : request.items()) {
            if (itemReq.comboId() != null) {
                List<UUID> comboDishes = resolveComboUnitComponentDishIds(
                    itemReq.comboId(),
                    itemReq.selections(),
                    itemReq.componentDishIds(),
                    comboCache
                );
                if (!comboDishes.isEmpty()) {
                    for (UUID compDishId : comboDishes) {
                        dishQuantities.merge(compDishId, itemReq.quantity(), Integer::sum);
                    }
                } else if (itemReq.dishId() != null) {
                    dishQuantities.merge(itemReq.dishId(), itemReq.quantity(), Integer::sum);
                }
            } else {
                if (itemReq.dishId() != null) {
                    dishQuantities.merge(itemReq.dishId(), itemReq.quantity(), Integer::sum);
                }
                if (itemReq.selections() != null && !itemReq.selections().isEmpty()) {
                    for (OrderItemSelectionRequest selReq : itemReq.selections()) {
                        if (selReq.selectedDishId() != null) {
                            int qty = Math.max(1, selReq.quantity()) * itemReq.quantity();
                            dishQuantities.merge(selReq.selectedDishId(), qty, Integer::sum);
                        }
                    }
                } else if (itemReq.componentDishIds() != null && !itemReq.componentDishIds().isEmpty()) {
                    for (UUID compDishId : itemReq.componentDishIds()) {
                        if (compDishId != null) {
                            dishQuantities.merge(compDishId, itemReq.quantity(), Integer::sum);
                        }
                    }
                }
            }
        }
        for (Map.Entry<UUID, Integer> entry : dishQuantities.entrySet()) {
            // Una venta hecha sin conexión ya se cobró: se registra aunque el mostrador no alcance.
            if (!late) {
                dailyMenuPublicApi.assertWithinCounter(request.branchId(), cashShiftId, entry.getKey(), entry.getValue());
            }
            dailyMenuPublicApi.enforceAndDecrementQuota(request.branchId(), cashShiftId, entry.getKey(), entry.getValue());
        }

        // 5.3. Adición de Costo de Envío (Delivery Fee - ADR-0020)
        BigDecimal deliveryFee = request.deliveryFee() != null ? request.deliveryFee().setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        if (deliveryFee.compareTo(BigDecimal.ZERO) < 0) {
            throw new ValidationException("El costo de envío no puede ser negativo");
        }
        totalAmount = totalAmount.add(deliveryFee).setScale(2, RoundingMode.HALF_UP);

        // 5.4. Resolución y validación de pagos simples/mixtos contra parámetros de sucursal (TASK-1002)
        String enabledMethodsCsv = configurationPublicApi.getString(
            SystemParameter.POS_ENABLED_PAYMENT_METHODS,
            request.branchId(),
            tenantId
        );
        boolean mixedPaymentEnabled = configurationPublicApi.getBoolean(
            SystemParameter.POS_MIXED_PAYMENT_ENABLED,
            request.branchId(),
            tenantId
        );
        PaymentSplitResolver.ResolvedPayment resolvedPayment = PaymentSplitResolver.resolve(
            request.paymentMethod(),
            request.payments(),
            totalAmount,
            PaymentSplitResolver.parseEnabledMethods(enabledMethodsCsv),
            mixedPaymentEnabled
        );
        String paymentMethod = resolvedPayment.summaryMethod();

        // 6. Persistencia atómica de la orden y sus ítems
        String orderType = request.orderType() != null && !request.orderType().isBlank()
            ? request.orderType().trim().toUpperCase()
            : "DINE_IN";

        if ("SCHEDULED_PICKUP".equalsIgnoreCase(orderType)) {
            boolean allowScheduledPickup = configurationPublicApi.getBoolean(
                SystemParameter.POS_ALLOW_SCHEDULED_PICKUP,
                request.branchId(),
                tenantId
            );
            if (!allowScheduledPickup) {
                throw new BusinessRuleException(
                    "Los pedidos con horario pactado (SCHEDULED_PICKUP) están deshabilitados para esta sucursal"
                );
            }
        }

        if ("DELIVERY".equalsIgnoreCase(orderType)) {
            if (request.deliveryAddress() == null || request.deliveryAddress().trim().isBlank()) {
                throw new ValidationException("La dirección de entrega es obligatoria para órdenes de tipo DELIVERY");
            }
        }

        String customerName = request.customerName() != null ? request.customerName().trim() : null;
        String customerPhone = request.customerPhone() != null ? request.customerPhone().trim() : null;
        String deliveryAddress = request.deliveryAddress() != null ? request.deliveryAddress().trim() : null;
        String deliveryNotes = request.deliveryNotes() != null ? request.deliveryNotes().trim() : null;

        Order order = new Order(
            tenantId,
            request.branchId(),
            cashShiftId,
            ticketNumber,
            orderStatus,
            paymentMethod,
            totalAmount,
            clientTxId,
            request.notes(),
            userId,
            closedAt,
            orderType,
            customerName,
            customerPhone,
            deliveryAddress,
            deliveryFee,
            deliveryNotes
        );
        order.setCashShiftId(cashShiftId);
        order.setCustomerId(request.customerId());
        order.setSubtotalBeforeDiscounts(subtotalBeforeDiscountsTotal);
        order.setItemDiscountsTotal(itemDiscountsTotal);
        order.setOrderDiscountType(request.orderDiscountType() != null ? request.orderDiscountType().trim().toUpperCase() : "NONE");
        order.setOrderDiscountValue(request.orderDiscountValue() != null ? request.orderDiscountValue().setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO);
        order.setOrderDiscountAmount(orderDiscountAmount);
        order.setAppliedRuleIds(request.appliedRuleIds());
        if (isPriceOverridden) {
            order.setPriceOverrideBy(userId);
        }

        for (OrderItem item : orderItems) {
            order.addItem(item);
        }

        for (OrderPaymentDto paymentLine : resolvedPayment.payments()) {
            order.addPayment(new OrderPayment(tenantId, paymentLine.paymentMethod(), paymentLine.amount()));
        }

        Order savedOrder = orderRepository.saveAndFlush(order);

        // 7. Registro de venta en turno activo y publicación de OrderPaidEvent
        if ("PAID".equals(savedOrder.getOrderStatus())) {
            if (!savedOrder.getPayments().isEmpty()) {
                for (OrderPayment paymentLine : savedOrder.getPayments()) {
                    financePublicApi.recordSale(
                        savedOrder.getTenantId(),
                        savedOrder.getBranchId(),
                        savedOrder.getCashShiftId(),
                        paymentLine.getPaymentMethod(),
                        paymentLine.getAmount()
                    );
                }
            } else {
                financePublicApi.recordSale(
                    savedOrder.getTenantId(),
                    savedOrder.getBranchId(),
                    savedOrder.getCashShiftId(),
                    savedOrder.getPaymentMethod(),
                    savedOrder.getTotalAmount()
                );
            }
            publishOrderPaidEvent(savedOrder);
        }

        return new CreateOrderResult(toOrderDto(savedOrder), true);
    }

    public SyncOrdersResponse syncOrders(SyncOrdersRequest request) {
        if (request == null || request.orders() == null || request.orders().isEmpty()) {
            return new SyncOrdersResponse(List.of(), 0, 0);
        }

        List<CreateOrderRequest> orderRequests = request.orders();
        int totalReceived = orderRequests.size();
        List<OrderDto> syncedOrders = new ArrayList<>();

        for (CreateOrderRequest orderReq : orderRequests) {
            CreateOrderResult result = createOrder(orderReq, true);
            syncedOrders.add(result.order());
        }

        return new SyncOrdersResponse(syncedOrders, totalReceived, syncedOrders.size());
    }

    @Transactional(readOnly = true)
    public List<OrderDto> getOrders(UUID branchId, LocalDate date) {
        return getOrders(branchId, date, null, null);
    }

    @Transactional(readOnly = true)
    public List<OrderDto> getOrders(UUID branchId, LocalDate date, UUID cashShiftId, UUID cashierId) {
        UUID tenantId = currentTenantId();

        if (cashShiftId != null) {
            if (cashierId != null) {
                return orderRepository.findByTenantIdAndCashShiftIdAndCreatedByOrderByCreatedAtDesc(
                    tenantId, cashShiftId, cashierId
                ).stream().map(this::toOrderDto).toList();
            }
            return orderRepository.findByTenantIdAndCashShiftIdOrderByCreatedAtDesc(
                tenantId, cashShiftId
            ).stream().map(this::toOrderDto).toList();
        }

        if (branchId != null && date != null) {
            ZoneId zoneId = getBranchZoneId(branchId);
            Instant start = date.atStartOfDay(zoneId).toInstant();
            Instant end = date.plusDays(1).atStartOfDay(zoneId).toInstant();
            return orderRepository.findByTenantIdAndBranchIdAndCreatedAtBetweenOrderByCreatedAtDesc(
                tenantId, branchId, start, end
            ).stream()
            .filter(o -> cashierId == null || cashierId.equals(o.getCreatedBy()))
            .map(this::toOrderDto).toList();
        } else if (branchId != null) {
            return orderRepository.findByTenantIdAndBranchIdOrderByCreatedAtDesc(tenantId, branchId)
                .stream()
                .filter(o -> cashierId == null || cashierId.equals(o.getCreatedBy()))
                .map(this::toOrderDto).toList();
        } else if (date != null) {
            ZoneId zoneId = ZoneId.of(DEFAULT_TIMEZONE);
            Instant start = date.atStartOfDay(zoneId).toInstant();
            Instant end = date.plusDays(1).atStartOfDay(zoneId).toInstant();
            return orderRepository.findByTenantIdAndCreatedAtBetweenOrderByCreatedAtDesc(tenantId, start, end)
                .stream()
                .filter(o -> cashierId == null || cashierId.equals(o.getCreatedBy()))
                .map(this::toOrderDto).toList();
        } else {
            return orderRepository.findByTenantIdOrderByCreatedAtDesc(tenantId)
                .stream()
                .filter(o -> cashierId == null || cashierId.equals(o.getCreatedBy()))
                .map(this::toOrderDto).toList();
        }
    }

    @Transactional(readOnly = true)
    public OrderDto getOrderById(UUID orderId) {
        UUID tenantId = currentTenantId();
        Order order = orderRepository.findByIdAndTenantId(orderId, tenantId)
            .orElseThrow(() -> new NoSuchElementException("Orden no encontrada con ID: " + orderId));
        return toOrderDto(order);
    }

    private String generateDailyTicketNumber(UUID tenantId, UUID branchId) {
        ZoneId zoneId = getBranchZoneId(branchId);
        LocalDate today = LocalDate.now(zoneId);
        Instant startOfDay = today.atStartOfDay(zoneId).toInstant();
        Instant endOfDay = today.plusDays(1).atStartOfDay(zoneId).toInstant();

        long countToday = orderRepository.countByTenantIdAndBranchIdAndCreatedAtBetween(
            tenantId, branchId, startOfDay, endOfDay
        );
        return String.format("T-%04d", 1000 + countToday + 1);
    }

    private ZoneId getBranchZoneId(UUID branchId) {
        String tz = branchPublicApi.getBranchTimezone(branchId);
        try {
            return ZoneId.of(tz);
        } catch (Exception e) {
            return ZoneId.of(DEFAULT_TIMEZONE);
        }
    }

    private void publishOrderPaidEvent(Order order) {
        List<OrderItemSummary> summaries = order.getItems().stream()
            .map(item -> {
                String dishName = resolveOrderItemTitle(item);
                List<UUID> componentDishIds = resolveComponentDishIds(item);

                List<ModifierItemSummary> modSummaries = item.getModifiers().stream()
                    .map(m -> new ModifierItemSummary(m.getModifierId(), m.getModifierName(), m.getInventoryItemId(), m.getQuantityConsumed()))
                    .toList();

                return new OrderItemSummary(
                    item.getDishId(),
                    dishName,
                    item.getQuantity(),
                    item.getUnitPrice(),
                    item.getSubtotal(),
                    item.getComboId(),
                    componentDishIds,
                    modSummaries,
                    item.getId()
                );
            })
            .toList();

        List<OrderPaymentDto> paymentDtos = toPaymentDtos(order);

        OrderPaidEvent event = new OrderPaidEvent(
            UUID.randomUUID(),
            order.getTenantId(),
            order.getBranchId(),
            order.getId(),
            order.getClientTransactionId(),
            order.getTicketNumber(),
            summaries,
            order.getTotalAmount(),
            order.getPaymentMethod(),
            order.getClosedAt() != null ? order.getClosedAt() : Instant.now(),
            order.getCashShiftId(),
            order.getCustomerId(),
            paymentDtos
        );

        eventPublisher.publishEvent(event);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isOrderCancelled(UUID tenantId, UUID orderId) {
        return orderRepository.findByIdAndTenantId(orderId, tenantId)
            .map(order -> "CANCELLED".equals(order.getOrderStatus()))
            .orElse(false);
    }

    @Override
    @Transactional(readOnly = true)
    public ShiftSalesSummaryDto getShiftSalesSummary(UUID tenantId, UUID cashShiftId) {
        if (tenantId == null || cashShiftId == null) {
            return new ShiftSalesSummaryDto(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, 0);
        }
        List<Order> orders = orderRepository.findByTenantIdAndCashShiftId(tenantId, cashShiftId);
        BigDecimal cash = BigDecimal.ZERO;
        BigDecimal card = BigDecimal.ZERO;
        BigDecimal other = BigDecimal.ZERO;
        int count = 0;

        for (Order o : orders) {
            if ("PAID".equalsIgnoreCase(o.getOrderStatus())) {
                count++;
                if (o.getPayments() != null && !o.getPayments().isEmpty()) {
                    for (OrderPayment p : o.getPayments()) {
                        BigDecimal part = p.getAmount() != null ? p.getAmount() : BigDecimal.ZERO;
                        String method = p.getPaymentMethod() != null ? p.getPaymentMethod().toUpperCase() : "";
                        if ("CASH".equals(method)) {
                            cash = cash.add(part);
                        } else if ("CARD".equals(method)) {
                            card = card.add(part);
                        } else if ("QR".equals(method) || "TRANSFER".equals(method)) {
                            other = other.add(part);
                        }
                    }
                } else {
                    BigDecimal amt = o.getTotalAmount() != null ? o.getTotalAmount() : BigDecimal.ZERO;
                    String method = o.getPaymentMethod() != null ? o.getPaymentMethod().toUpperCase() : "";
                    if ("CASH".equals(method)) {
                        cash = cash.add(amt);
                    } else if ("CARD".equals(method)) {
                        card = card.add(amt);
                    } else if ("QR".equals(method) || "TRANSFER".equals(method)) {
                        other = other.add(amt);
                    }
                }
            }
        }
        return new ShiftSalesSummaryDto(
            cash.setScale(2, RoundingMode.HALF_UP),
            card.setScale(2, RoundingMode.HALF_UP),
            other.setScale(2, RoundingMode.HALF_UP),
            count
        );
    }

    @Override
    @Transactional(readOnly = true)
    public long countActiveOrdersInRange(UUID tenantId, Instant startInclusive, Instant endExclusive) {
        if (tenantId == null || startInclusive == null || endExclusive == null) {
            return 0L;
        }
        return orderRepository.countActiveOrdersInRange(tenantId, startInclusive, endExclusive);
    }

    private OrderDto toOrderDto(Order order) {
        List<OrderItemDto> itemDtos = order.getItems().stream()
            .map(item -> {
                String dishName = resolveOrderItemTitle(item);
                List<OrderItemModifierDto> modDtos = item.getModifiers() != null
                    ? item.getModifiers().stream()
                        .map(m -> new OrderItemModifierDto(
                            m.getModifierId(),
                            m.getModifierName(),
                            m.getUnitPrice(),
                            m.getInventoryItemId(),
                            m.getQuantityConsumed()
                        ))
                        .toList()
                    : List.of();
                List<OrderItemSelectionDto> selectionDtos = item.getSelections() != null
                    ? item.getSelections().stream()
                        .map(s -> {
                            String selectedDishName = catalogPublicApi.findDishById(s.getSelectedDishId())
                                .map(DishDto::name)
                                .orElse("Plato");
                            return new OrderItemSelectionDto(
                                s.getId(),
                                s.getSlotLabel(),
                                s.getSelectedDishId(),
                                selectedDishName,
                                s.getQuantity(),
                                s.getPriceAdjustment()
                            );
                        })
                        .toList()
                    : List.of();

                return new OrderItemDto(
                    item.getId(),
                    item.getDishId(),
                    dishName,
                    item.getQuantity(),
                    item.getUnitPrice(),
                    item.getSubtotal(),
                    item.getNotes(),
                    item.getDiscountAmount(),
                    item.getComboId(),
                    modDtos,
                    item.getDailyMenuId(),
                    selectionDtos,
                    item.getOriginalUnitPrice(),
                    item.getDiscountType(),
                    item.getDiscountValue(),
                    item.isPriceOverridden(),
                    item.getAppliedRuleId()
                );
            })
            .toList();

        String cashierName = resolveUserName(order.getCreatedBy());

        return new OrderDto(
            order.getId(),
            order.getTenantId(),
            order.getBranchId(),
            order.getCashShiftId(),
            order.getCreatedBy(),
            cashierName,
            order.getTicketNumber(),
            order.getOrderStatus(),
            order.getPaymentMethod(),
            order.getTotalAmount(),
            order.getClientTransactionId(),
            order.getNotes(),
            order.getCreatedAt(),
            order.getClosedAt(),
            itemDtos,
            order.getOrderType() != null ? order.getOrderType() : "DINE_IN",
            order.getCustomerName(),
            order.getCustomerPhone(),
            order.getDeliveryAddress(),
            order.getDeliveryFee() != null ? order.getDeliveryFee() : BigDecimal.ZERO,
            order.getDeliveryNotes(),
            order.getCancellationReason(),
            order.getCancellationNotes(),
            order.getCancelledAt(),
            order.getCancelledBy(),
            order.getCancellationAuthorizedBy(),
            order.getRefundMethod(),
            order.getWastePolicyApplied(),
            order.getSubtotalBeforeDiscounts(),
            order.getItemDiscountsTotal(),
            order.getOrderDiscountType(),
            order.getOrderDiscountValue(),
            order.getOrderDiscountAmount(),
            order.getAppliedRuleIds(),
            order.getPriceOverrideBy(),
            order.getCustomerId(),
            toPaymentDtos(order),
            order.getReceiptPrintCount(),
            order.getLastPrintedAt()
        );
    }

    private List<OrderPaymentDto> toPaymentDtos(Order order) {
        if (order.getPayments() != null && !order.getPayments().isEmpty()) {
            return order.getPayments().stream()
                .map(p -> new OrderPaymentDto(p.getPaymentMethod(), p.getAmount()))
                .toList();
        }
        if (order.getPaymentMethod() != null
            && !order.getPaymentMethod().isBlank()
            && !"MIXED".equalsIgnoreCase(order.getPaymentMethod())
            && order.getTotalAmount() != null
            && order.getTotalAmount().compareTo(BigDecimal.ZERO) > 0) {
            return List.of(new OrderPaymentDto(order.getPaymentMethod(), order.getTotalAmount()));
        }
        return List.of();
    }

    private ShiftAuthorizationDto requireCancellationAuthorization(UUID tenantId, UUID orderId, UUID authorizationId) {
        ShiftAuthorizationDto auth = financePublicApi.getAuthorization(tenantId, authorizationId)
            .orElseThrow(() -> new ValidationException("Solicitud de autorización no encontrada"));
        if (!"ORDER_CANCELLATION".equalsIgnoreCase(auth.requestType()) || !orderId.equals(auth.referenceId())) {
            throw new ValidationException("La solicitud de autorización no corresponde a esta venta");
        }
        return auth;
    }

    private record CancellationApproval(UUID authorizedBy, String refundSource, UUID authorizationId) {}

    /**
     * Quién autoriza y, en digital, de dónde sale el dinero: la solicitud aprobada, el PIN de quien supervisa
     * turnos o la autorización automática de quien ejecuta.
     */
    private CancellationApproval approveCancellation(Order order, CancelOrderRequest request, String refundMethod) {
        UUID tenantId = order.getTenantId();
        ShiftAuthorizationDto auth = null;
        if (request.authorizationRequestId() != null) {
            auth = requireCancellationAuthorization(tenantId, order.getId(), request.authorizationRequestId());
            requireSameRefundMethod(auth, refundMethod);
        }

        boolean hasPin = request.supervisorPin() != null && !request.supervisorPin().isBlank();
        ValidatePinResponse pinOwner = hasPin ? requireCancellationPin(order, request.supervisorPin()) : null;
        if (hasPin && auth != null && "PENDING".equalsIgnoreCase(auth.status())) {
            auth = financePublicApi.approveAuthorizationWithPin(
                tenantId, auth.id(), request.supervisorPin(), "Anulación autorizada con PIN de supervisor",
                request.refundSource()
            );
        }

        if (auth != null && "APPROVED".equalsIgnoreCase(auth.status())) {
            String source = auth.refundSource() != null || !hasPin ? auth.refundSource() : request.refundSource();
            return new CancellationApproval(auth.decidedBy(), source, auth.id());
        }
        if (hasPin) {
            return new CancellationApproval(
                pinOwner.supervisorId(), request.refundSource(), request.authorizationRequestId());
        }
        if (auth != null) {
            throw new ValidationException("La solicitud de autorización aún no ha sido aprobada");
        }
        UUID self = financePublicApi.selfAuthorizer(tenantId, order.getBranchId())
            .orElseThrow(() -> new ValidationException(
                "Debe proporcionar el PIN del supervisor o el ID de una solicitud de autorización aprobada"));
        return new CancellationApproval(self, request.refundSource(), null);
    }

    private ValidatePinResponse requireCancellationPin(Order order, String pin) {
        ValidatePinResponse response =
            financePublicApi.validateShiftSupervisorPin(order.getTenantId(), order.getBranchId(), pin);
        if (!response.valid()) {
            throw new ValidationException(
                "El PIN de supervisor ingresado es inválido o no cuenta con privilegios de autorización");
        }
        return response;
    }

    private static void requireSameRefundMethod(ShiftAuthorizationDto auth, String refundMethod) {
        Object requested = auth.payload() == null ? null : auth.payload().get("refundMethod");
        if (requested != null && !requested.toString().equalsIgnoreCase(refundMethod)) {
            throw new BusinessRuleException(
                "La autorización es para devolver por otro medio. Solicita una nueva autorización.");
        }
    }

    @Override
    public OrderDto cancelOrder(UUID tenantId, UUID orderId, CancelOrderRequest request, UUID currentUserId) {
        Order order = orderRepository.findByIdAndTenantId(orderId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Order", orderId));

        if (!"PAID".equalsIgnoreCase(order.getOrderStatus())) {
            throw new BusinessRuleException("Solo se pueden anular órdenes en estado PAGADO (PAID)");
        }

        String refundMethod = request.refundMethod() != null ? request.refundMethod().trim().toUpperCase() : "CASH";
        CancellationApproval approval = approveCancellation(order, request, refundMethod);

        String effectivePolicy = resolveEffectiveCancellationPolicy(request);
        String effectiveDisposition;
        String wastePolicy;

        if ("NO_PHYSICAL_IMPACT".equalsIgnoreCase(effectivePolicy)) {
            effectiveDisposition = "NONE";
            wastePolicy = "NO_PHYSICAL_IMPACT";
        } else if ("RESTOCK_OR_DAMAGE".equalsIgnoreCase(effectivePolicy)) {
            boolean isWaste = "WASTE".equalsIgnoreCase(request.stockDisposition()) || request.wasPrepared();
            effectiveDisposition = isWaste ? "WASTE" : "RESTOCK";
            wastePolicy = isWaste ? "WASTE_ADJUSTMENT" : "RESTOCK_RETURN_IN";
        } else {
            effectivePolicy = "KITCHEN_PREP_CHECK";
            if (request.wasPrepared()) {
                effectiveDisposition = "WASTE";
                String configVal = configurationPublicApi.getString(
                    SystemParameter.POS_CANCELLATION_PREPARED_WASTE_POLICY,
                    order.getBranchId(),
                    tenantId
                );
                wastePolicy = configVal != null && !configVal.isBlank() ? configVal : "ALLOW_AUTO_BUFFER_REUSE";
            } else {
                effectiveDisposition = "RESTOCK";
                wastePolicy = "CANCELLATION_REVERSAL";
            }
        }

        financePublicApi.registerRefund(new RegisterRefundCommand(
            tenantId,
            order.getBranchId(),
            order.getId(),
            order.getTicketNumber(),
            order.getCashShiftId(),
            order.getTotalAmount(),
            refundMethod,
            approval.refundSource(),
            request.cancellationReason(),
            approval.authorizationId(),
            currentUserId,
            approval.authorizedBy()
        ));

        order.cancel(
            request.cancellationReason(),
            request.cancellationNotes(),
            refundMethod,
            wastePolicy,
            currentUserId,
            approval.authorizedBy()
        );

        Order saved = orderRepository.save(order);

        List<OrderItemSummary> summaries = saved.getItems().stream()
            .map(item -> {
                List<ModifierItemSummary> modSummaries = item.getModifiers() != null
                    ? item.getModifiers().stream()
                        .map(m -> new ModifierItemSummary(
                            m.getModifierId(),
                            m.getModifierName(),
                            m.getInventoryItemId(),
                            m.getQuantityConsumed()
                        ))
                        .toList()
                    : List.of();
                return new OrderItemSummary(
                    item.getDishId(),
                    "",
                    item.getQuantity(),
                    item.getUnitPrice(),
                    item.getSubtotal(),
                    item.getComboId(),
                    resolveComponentDishIds(item),
                    modSummaries,
                    item.getId()
                );
            })
            .toList();

        eventPublisher.publishEvent(new OrderCancelledEvent(
            UUID.randomUUID(),
            saved.getTenantId(),
            saved.getBranchId(),
            saved.getId(),
            saved.getCashShiftId(),
            saved.getTicketNumber(),
            saved.getTotalAmount(),
            saved.getRefundMethod(),
            request.wasPrepared(),
            wastePolicy,
            summaries,
            saved.getCancelledAt(),
            saved.getCancelledBy(),
            saved.getCancellationAuthorizedBy(),
            effectivePolicy,
            effectiveDisposition,
            saved.getCustomerId()
        ));

        Map<String, Object> auditDetails = new HashMap<>();
        auditDetails.put("ticketNumber", saved.getTicketNumber());
        auditDetails.put("totalAmount", saved.getTotalAmount());
        auditDetails.put("refundMethod", saved.getRefundMethod());
        auditDetails.put("effectivePolicy", effectivePolicy);
        auditDetails.put("effectiveDisposition", effectiveDisposition);
        if (saved.getCancellationAuthorizedBy() != null) {
            auditDetails.put("authorizedBy", saved.getCancellationAuthorizedBy().toString());
        }
        eventPublisher.publishEvent(TenantAuditEvent.normal(
            saved.getTenantId(),
            saved.getBranchId(),
            saved.getCancelledBy(),
            null,
            "ORDER_CANCELLED",
            AuditCategory.POS,
            AuditSeverity.WARN,
            "ORDER",
            saved.getId().toString(),
            auditDetails,
            null,
            null
        ));

        return toOrderDto(saved);
    }

    @Transactional
    public OrderDto recordReceiptPrint(UUID tenantId, UUID orderId, UUID printedBy) {
        Order order = orderRepository.findByIdAndTenantId(orderId, tenantId)
            .orElseThrow(() -> new NoSuchElementException("Orden no encontrada: " + orderId));

        order.recordReceiptPrint(printedBy, Instant.now());
        Order saved = orderRepository.saveAndFlush(order);

        Map<String, Object> auditDetails = new HashMap<>();
        auditDetails.put("ticketNumber", saved.getTicketNumber());
        auditDetails.put("receiptPrintCount", saved.getReceiptPrintCount());
        auditDetails.put("totalAmount", saved.getTotalAmount());

        boolean isReprint = saved.getReceiptPrintCount() > 1;
        eventPublisher.publishEvent(TenantAuditEvent.normal(
            saved.getTenantId(),
            saved.getBranchId(),
            printedBy,
            null,
            isReprint ? "RECEIPT_REPRINTED" : "RECEIPT_PRINTED",
            AuditCategory.POS,
            isReprint ? AuditSeverity.WARN : AuditSeverity.INFO,
            "ORDER",
            saved.getId().toString(),
            auditDetails,
            null,
            null
        ));

        return toOrderDto(saved);
    }

    private String resolveEffectiveCancellationPolicy(CancelOrderRequest request) {
        if (request.cancellationPolicy() != null && !request.cancellationPolicy().isBlank()) {
            return request.cancellationPolicy().trim().toUpperCase(java.util.Locale.ROOT);
        }
        return "KITCHEN_PREP_CHECK";
    }

    private String resolveOrderItemTitle(OrderItem item) {
        if (item.getComboId() != null) {
            return catalogPublicApi.findComboById(item.getComboId())
                .map(ComboDto::name)
                .orElse("Combo");
        }
        if (item.getDishId() != null) {
            return catalogPublicApi.findDishById(item.getDishId())
                .map(DishDto::name)
                .orElse("Plato");
        }
        return "Menú del Día";
    }

    private List<UUID> resolveComponentDishIds(OrderItem item) {
        if (item.getComboId() != null) {
            List<OrderItemSelectionRequest> selReqs = item.getSelections() != null
                ? item.getSelections().stream()
                    .map(s -> new OrderItemSelectionRequest(s.getSlotLabel(), s.getSelectedDishId(), s.getQuantity(), s.getPriceAdjustment()))
                    .toList()
                : List.of();
            return List.copyOf(resolveComboUnitComponentDishIds(item.getComboId(), selReqs, List.of(), new HashMap<>()));
        }
        if (item.getSelections() != null && !item.getSelections().isEmpty()) {
            List<UUID> expanded = new ArrayList<>();
            for (OrderItemSelection sel : item.getSelections()) {
                int repeat = Math.max(1, sel.getQuantity());
                for (int i = 0; i < repeat; i++) {
                    expanded.add(sel.getSelectedDishId());
                }
            }
            return List.copyOf(expanded);
        }
        return List.of();
    }

    private Set<UUID> resolveRestrictedDailyMenuDishIds(UUID tenantId, UUID branchId, UUID cashShiftId) {
        Optional<BranchServiceSessionDto> sessionOpt = dailyMenuPublicApi.getActiveServiceSession(tenantId, branchId);
        if (sessionOpt.isPresent()) {
            BranchServiceSessionDto session = sessionOpt.get();
            boolean fullCatalog = "FULL_CATALOG".equalsIgnoreCase(session.menuMode());
            if (!fullCatalog && session.dailyMenuId() != null) {
                try {
                    fullCatalog = dailyMenuPublicApi.getMenuById(session.dailyMenuId()).isFullCatalog();
                } catch (Exception ignored) {
                    fullCatalog = false;
                }
            }
            if (fullCatalog) {
                return null;
            }
            ShiftMenuDto shiftMenu = session.shiftMenu() != null
                ? session.shiftMenu()
                : dailyMenuPublicApi.getShiftMenu(cashShiftId).orElse(null);
            if (shiftMenu != null) {
                return shiftMenu.items().stream().map(ShiftMenuItemDto::dishId).collect(Collectors.toSet());
            }
            return Set.of();
        }
        Optional<ShiftMenuDto> shiftMenuOpt = dailyMenuPublicApi.getShiftMenu(cashShiftId);
        if (shiftMenuOpt.isPresent() && shiftMenuOpt.get().menuId() != null) {
            try {
                DailyMenuDto menu = dailyMenuPublicApi.getMenuById(shiftMenuOpt.get().menuId());
                if (!menu.isFullCatalog()) {
                    return shiftMenuOpt.get().items().stream().map(ShiftMenuItemDto::dishId).collect(Collectors.toSet());
                }
            } catch (Exception ignored) {
                return null;
            }
        }
        return null;
    }

    private void validateComboOrderItem(
        UUID tenantId,
        UUID branchId,
        CreateOrderItemRequest itemReq,
        Set<UUID> restrictedMenuDishIds,
        Map<UUID, ComboDto> comboCache
    ) {
        ComboDto combo = comboCache.computeIfAbsent(itemReq.comboId(), id ->
            catalogPublicApi.findComboById(id)
                .orElseThrow(() -> new EntityNotFoundException("Combo", id))
        );
        if (!tenantId.equals(combo.tenantId()) || !combo.isActive()) {
            throw new BusinessRuleException("El combo '" + combo.name() + "' no está activo.");
        }

        List<OrderItemSelectionRequest> selections = itemReq.selections() != null ? itemReq.selections() : List.of();
        Map<String, List<OrderItemSelectionRequest>> selectionsBySlot = new HashMap<>();
        for (OrderItemSelectionRequest sel : selections) {
            String key = sel.slotLabel() != null ? sel.slotLabel().trim().toLowerCase(Locale.ROOT) : "";
            selectionsBySlot.computeIfAbsent(key, k -> new ArrayList<>()).add(sel);
        }

        for (ComboItemDto comboItem : combo.items()) {
            if (!"CATEGORY".equalsIgnoreCase(comboItem.selectionSource())) {
                continue;
            }
            String slotKey = comboItem.name() != null ? comboItem.name().trim().toLowerCase(Locale.ROOT) : "";
            List<OrderItemSelectionRequest> slotSelections = selectionsBySlot.getOrDefault(slotKey, List.of());

            int totalSelected = slotSelections.stream()
                .mapToInt(s -> Math.max(1, s.quantity()))
                .sum();

            if (totalSelected < comboItem.minSelections()) {
                throw new ValidationException(
                    "El bloque '" + comboItem.name() + "' del combo '" + combo.name() +
                    "' requiere al menos " + comboItem.minSelections() + " selección(es)."
                );
            }
            if (totalSelected > comboItem.maxSelections()) {
                throw new ValidationException(
                    "El bloque '" + comboItem.name() + "' del combo '" + combo.name() +
                    "' permite como máximo " + comboItem.maxSelections() + " selección(es)."
                );
            }

            for (OrderItemSelectionRequest sel : slotSelections) {
                DishDto dish = catalogPublicApi.findDishById(sel.selectedDishId())
                    .orElseThrow(() -> new EntityNotFoundException("Plato", sel.selectedDishId()));
                if (!tenantId.equals(dish.tenantId()) || !dish.isActive()) {
                    throw new BusinessRuleException("El plato '" + dish.name() + "' no está activo.");
                }
                if (comboItem.categoryId() != null && !comboItem.categoryId().equals(dish.categoryId())) {
                    throw new ValidationException(
                        "El plato '" + dish.name() + "' no pertenece a la categoría permitida para el bloque '" +
                        comboItem.name() + "'."
                    );
                }
                if (!catalogPublicApi.isDishAvailableInBranch(dish.id(), branchId)) {
                    throw new BusinessRuleException(
                        "El plato '" + dish.name() + "' no está disponible en esta sucursal."
                    );
                }
                if (restrictedMenuDishIds != null && !restrictedMenuDishIds.contains(dish.id())) {
                    throw new BusinessRuleException(
                        "El plato '" + dish.name() + "' no está disponible en el menú activo de la jornada."
                    );
                }
            }
        }
    }

    private List<UUID> resolveComboUnitComponentDishIds(
        UUID comboId,
        List<OrderItemSelectionRequest> selections,
        List<UUID> fallbackComponentDishIds,
        Map<UUID, ComboDto> comboCache
    ) {
        List<UUID> resolved = new ArrayList<>();
        Set<String> coveredSlots = new HashSet<>();

        if (selections != null && !selections.isEmpty()) {
            for (OrderItemSelectionRequest sel : selections) {
                if (sel.selectedDishId() != null) {
                    int repeat = Math.max(1, sel.quantity());
                    for (int i = 0; i < repeat; i++) {
                        resolved.add(sel.selectedDishId());
                    }
                }
                if (sel.slotLabel() != null) {
                    coveredSlots.add(sel.slotLabel().trim().toLowerCase(Locale.ROOT));
                }
            }

            ComboDto combo = comboCache.computeIfAbsent(comboId, id ->
                catalogPublicApi.findComboById(id).orElse(null)
            );
            if (combo != null) {
                for (ComboItemDto ci : combo.items()) {
                    String slotKey = ci.name() != null ? ci.name().trim().toLowerCase(Locale.ROOT) : "";
                    if ("FIXED".equalsIgnoreCase(ci.selectionSource())
                        && ci.defaultDishId() != null
                        && !coveredSlots.contains(slotKey)) {
                        int repeat = Math.max(1, ci.quantity());
                        for (int i = 0; i < repeat; i++) {
                            resolved.add(ci.defaultDishId());
                        }
                    }
                }
            }
            return resolved;
        }

        if (fallbackComponentDishIds != null && !fallbackComponentDishIds.isEmpty()) {
            for (UUID compId : fallbackComponentDishIds) {
                if (compId != null) {
                    resolved.add(compId);
                }
            }
            return resolved;
        }

        ComboDto combo = comboCache.computeIfAbsent(comboId, id ->
            catalogPublicApi.findComboById(id).orElse(null)
        );
        if (combo != null) {
            for (ComboItemDto ci : combo.items()) {
                if (ci.defaultDishId() != null
                    && !"CATEGORY".equalsIgnoreCase(ci.selectionSource())
                    && !"MENU_COURSE".equalsIgnoreCase(ci.selectionSource())) {
                    int repeat = Math.max(1, ci.quantity());
                    for (int i = 0; i < repeat; i++) {
                        resolved.add(ci.defaultDishId());
                    }
                }
            }
        }
        return resolved;
    }

    private String resolveUserName(UUID userId) {
        if (userId == null) {
            return null;
        }
        return userPublicApi.findUserSummary(userId)
            .map(u -> (u.fullName() != null && !u.fullName().isBlank()) ? u.fullName() : u.username())
            .orElse("Usuario");
    }
}
