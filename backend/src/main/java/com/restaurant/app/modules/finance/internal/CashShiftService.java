package com.restaurant.app.modules.finance.internal;

import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.common.exception.ResourceConflictException;
import com.restaurant.app.core.common.exception.UnauthorizedOperationException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.core.entitlements.api.TenantEntitlementService;
import com.restaurant.app.core.security.SystemPermissions;
import com.restaurant.app.core.security.TenantContext;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.core.security.api.UserPublicApi;
import com.restaurant.app.core.security.api.UserSummaryDto;
import com.restaurant.app.modules.catalog.api.BranchServiceSessionDto;
import com.restaurant.app.modules.catalog.api.ConfigureServiceSessionRequest;
import com.restaurant.app.modules.catalog.api.DailyMenuPublicApi;
import com.restaurant.app.modules.company.api.BranchPublicApi;
import com.restaurant.app.modules.configuration.api.ConfigurationPublicApi;
import com.restaurant.app.modules.configuration.api.SystemParameter;
import com.restaurant.app.modules.finance.api.CashShiftDto;
import com.restaurant.app.modules.finance.api.CashShiftSummaryDto;
import com.restaurant.app.modules.finance.api.CloseShiftRequest;
import com.restaurant.app.modules.finance.api.ExpenseDto;
import com.restaurant.app.modules.finance.api.OpenShiftRequest;
import com.restaurant.app.modules.finance.api.OrderAuditSummaryDto;
import com.restaurant.app.modules.finance.api.OrderPaymentSummaryDto;
import com.restaurant.app.modules.finance.api.ServiceSessionOverviewDto;
import com.restaurant.app.modules.finance.api.ShiftAuditDetailDto;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional
class CashShiftService {

    private final CashShiftRepository cashShiftRepository;
    private final ExpenseRepository expenseRepository;
    private final UserPublicApi userPublicApi;
    private final ConfigurationPublicApi configurationPublicApi;
    private final DailyMenuPublicApi dailyMenuPublicApi;
    private final BranchPublicApi branchPublicApi;
    private final JdbcClient jdbcClient;
    private final TenantEntitlementService tenantEntitlementService;
    private final ShiftAuthorizationService authorizationService;

    CashShiftService(
        CashShiftRepository cashShiftRepository,
        ExpenseRepository expenseRepository,
        UserPublicApi userPublicApi,
        ConfigurationPublicApi configurationPublicApi,
        DailyMenuPublicApi dailyMenuPublicApi,
        BranchPublicApi branchPublicApi,
        JdbcClient jdbcClient,
        TenantEntitlementService tenantEntitlementService,
        ShiftAuthorizationService authorizationService
    ) {
        this.cashShiftRepository = cashShiftRepository;
        this.expenseRepository = expenseRepository;
        this.userPublicApi = userPublicApi;
        this.configurationPublicApi = configurationPublicApi;
        this.dailyMenuPublicApi = dailyMenuPublicApi;
        this.branchPublicApi = branchPublicApi;
        this.jdbcClient = jdbcClient;
        this.tenantEntitlementService = tenantEntitlementService;
        this.authorizationService = authorizationService;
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
            throw new UnauthorizedOperationException("Contexto de usuario requerido para operar la caja");
        }
        return userId;
    }

    public CashShiftDto openShift(OpenShiftRequest request) {
        UUID tenantId = currentTenantId();
        UUID userId = currentUserId();
        tenantEntitlementService.assertPosAndShiftOperationsAllowed(tenantId);

        if (request.branchId() == null) {
            throw new ValidationException("El branchId es obligatorio para abrir un turno");
        }

        // Validar política de apertura de turno (ADR-0013)
        String openingPolicy = "ALL_AUTHORIZED";
        try {
            openingPolicy = configurationPublicApi.getString(
                SystemParameter.FINANCE_SHIFT_OPENING_POLICY,
                request.branchId(),
                tenantId
            );
        } catch (Exception ignored) {}

        if ("SUPERVISOR_ONLY".equalsIgnoreCase(openingPolicy)) {
            TenantContext context = TenantContextHolder.getContext().orElse(null);
            boolean isSupervisor = context != null && (
                "ADMIN_TENANT".equalsIgnoreCase(context.role()) ||
                "SUPERADMIN".equalsIgnoreCase(context.role()) ||
                context.hasPermission(SystemPermissions.FINANCE_SHIFTS_SUPERVISOR)
            );
            if (!isSupervisor) {
                throw new UnauthorizedOperationException(
                    "Caja Cerrada — Esperando apertura de turno por parte de un supervisor"
                );
            }
        }

        // Validar modo de concurrencia de turnos (ADR-0016)
        String concurrencyMode = getConcurrencyMode(tenantId, request.branchId());
        if ("INDIVIDUAL_PER_CASHIER".equalsIgnoreCase(concurrencyMode)) {
            Optional<CashShift> userShift = cashShiftRepository.findByTenantIdAndBranchIdAndOpenedByAndStatus(
                tenantId, request.branchId(), userId, "OPEN"
            );
            if (userShift.isPresent()) {
                throw new ResourceConflictException("Ya tienes un turno de caja abierto en esta sucursal");
            }
        } else {
            // Modo SINGLE_PER_BRANCH (Default)
            Optional<CashShift> openShiftOpt = cashShiftRepository.findByTenantIdAndBranchIdAndStatus(
                tenantId, request.branchId(), "OPEN"
            );
            if (openShiftOpt.isPresent()) {
                throw new ResourceConflictException("Ya existe un turno de caja abierto en esta sucursal");
            }
        }

        BigDecimal initialCash = request.initialCash() != null
            ? request.initialCash().setScale(2, RoundingMode.HALF_UP)
            : BigDecimal.ZERO;

        boolean allowAutoFullCatalog = true;
        try {
            allowAutoFullCatalog = configurationPublicApi.getBoolean(
                SystemParameter.FINANCE_AUTO_OPEN_FULL_CATALOG_SESSION,
                request.branchId(),
                tenantId
            );
        } catch (Exception ignored) {}

        CashShift shift = new CashShift(tenantId, request.branchId(), userId, initialCash);
        CashShift saved = cashShiftRepository.save(shift);

        var serviceSession = dailyMenuPublicApi.attachCashShiftToServiceSession(
            tenantId,
            request.branchId(),
            saved.getId(),
            request.menuTemplateId(),
            request.customQuotas(),
            userId,
            allowAutoFullCatalog
        );
        if (serviceSession != null && serviceSession.id() != null) {
            saved.setServiceSessionId(serviceSession.id());
            saved = cashShiftRepository.save(saved);
        }

        return toDto(saved, initialCash);
    }

    private String getConcurrencyMode(UUID tenantId, UUID branchId) {
        try {
            return configurationPublicApi.getString(
                SystemParameter.FINANCE_SHIFT_CONCURRENCY_MODE,
                branchId,
                tenantId
            );
        } catch (Exception e) {
            return "SINGLE_PER_BRANCH";
        }
    }

    @Transactional(readOnly = true)
    public Optional<CashShiftDto> findActiveShift(UUID tenantId, UUID branchId) {
        if (tenantId == null || branchId == null) {
            return Optional.empty();
        }
        String concurrencyMode = getConcurrencyMode(tenantId, branchId);
        if ("INDIVIDUAL_PER_CASHIER".equalsIgnoreCase(concurrencyMode)) {
            UUID userId = TenantContextHolder.getUserId();
            if (userId != null) {
                Optional<CashShiftDto> userShift = findActiveShiftForUser(tenantId, branchId, userId);
                if (userShift.isPresent()) {
                    return userShift;
                }
            }
        }
        return cashShiftRepository.findFirstByTenantIdAndBranchIdAndStatusOrderByOpenedAtDesc(tenantId, branchId, "OPEN")
            .map(this::enrichActiveShiftDto);
    }

    @Transactional(readOnly = true)
    public Optional<CashShiftDto> findActiveShiftForUser(UUID tenantId, UUID branchId, UUID userId) {
        if (tenantId == null || branchId == null || userId == null) {
            return Optional.empty();
        }
        return cashShiftRepository.findFirstByTenantIdAndBranchIdAndOpenedByAndStatusOrderByOpenedAtDesc(tenantId, branchId, userId, "OPEN")
            .map(this::enrichActiveShiftDto);
    }

    @Transactional(readOnly = true)
    public List<CashShiftDto> listActiveShifts(UUID tenantId, UUID branchId) {
        if (tenantId == null || branchId == null) {
            return List.of();
        }
        return cashShiftRepository.findByTenantIdAndBranchIdAndStatusOrderByOpenedAtDesc(tenantId, branchId, "OPEN")
            .stream()
            .map(this::enrichActiveShiftDto)
            .toList();
    }

    @Transactional(readOnly = true)
    public Optional<CashShiftDto> getCurrentShift(UUID branchId) {
        UUID tenantId = currentTenantId();
        return findActiveShift(tenantId, branchId);
    }

    @Transactional(readOnly = true)
    public List<CashShiftDto> getActiveShifts(UUID branchId) {
        UUID tenantId = currentTenantId();
        return listActiveShifts(tenantId, branchId);
    }

    public CashShiftDto closeShift(UUID shiftId, CloseShiftRequest request) {
        UUID tenantId = currentTenantId();
        UUID userId = currentUserId();

        CashShift shift = cashShiftRepository.findByIdAndTenantId(shiftId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Turno de caja", shiftId));

        if (!"OPEN".equalsIgnoreCase(shift.getStatus())) {
            throw new BusinessRuleException("El turno de caja ya se encuentra cerrado");
        }
        authorizationService.assertNonePendingInShift(tenantId, shiftId);

        // 1. Totales de ventas acumulados en el turno
        BigDecimal totalCashSales = shift.getTotalCashSales() != null ? shift.getTotalCashSales() : BigDecimal.ZERO;
        BigDecimal totalCardSales = shift.getTotalCardSales() != null ? shift.getTotalCardSales() : BigDecimal.ZERO;
        BigDecimal totalOtherSales = shift.getTotalOtherSales() != null ? shift.getTotalOtherSales() : BigDecimal.ZERO;

        // 2. Sumar gastos de caja chica aprobados y pagados con efectivo de la gaveta
        List<Expense> approvedExpenses = expenseRepository
            .findByTenantIdAndCashShiftIdAndPaidFromCashDrawerTrueAndApprovalStatus(
                tenantId, shift.getId(), "APPROVED"
            );

        BigDecimal totalCashExpenses = approvedExpenses.stream()
            .map(Expense::getAmount)
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .setScale(2, RoundingMode.HALF_UP);

        // 3. Fórmula del arqueo de caja (ADR-0019 / SDD):
        // expected_cash = initial_cash + total_cash_sales - total_cash_expenses_approved - total_cash_refunds
        BigDecimal initialCash = shift.getInitialCash() != null ? shift.getInitialCash() : BigDecimal.ZERO;
        BigDecimal totalCashRefunds = shift.getTotalCashRefunds() != null ? shift.getTotalCashRefunds() : BigDecimal.ZERO;
        BigDecimal expectedCash = initialCash.add(totalCashSales)
            .subtract(totalCashExpenses)
            .subtract(totalCashRefunds)
            .setScale(2, RoundingMode.HALF_UP);

        BigDecimal actualCash = request.actualCash() != null
            ? request.actualCash().setScale(2, RoundingMode.HALF_UP)
            : BigDecimal.ZERO;

        BigDecimal difference = actualCash.subtract(expectedCash).setScale(2, RoundingMode.HALF_UP);

        // 4. Actualizar y cerrar turno
        shift.setTotalCashSales(totalCashSales);
        shift.setTotalCardSales(totalCardSales);
        shift.setTotalOtherSales(totalOtherSales);
        shift.setTotalCashExpenses(totalCashExpenses);
        shift.setTotalCashRefunds(totalCashRefunds);
        shift.setExpectedCash(expectedCash);
        shift.setActualCash(actualCash);
        shift.setDifference(difference);
        shift.setStatus("CLOSED");
        shift.setClosedBy(userId);
        shift.setClosedAt(Instant.now());

        CashShift closed = cashShiftRepository.save(shift);
        return toDto(closed, expectedCash);
    }

    @Transactional(readOnly = true)
    public List<CashShiftDto> getShifts(UUID branchId) {
        UUID tenantId = currentTenantId();
        List<CashShift> shifts;
        if (branchId != null) {
            shifts = cashShiftRepository.findByTenantIdAndBranchIdOrderByOpenedAtDesc(tenantId, branchId);
        } else {
            shifts = cashShiftRepository.findByTenantIdOrderByOpenedAtDesc(tenantId);
        }
        return shifts.stream()
            .filter(this::isVisibleToCurrentUser)
            .map(s -> "OPEN".equals(s.getStatus()) ? enrichActiveShiftDto(s) : toDto(s, s.getExpectedCash()))
            .toList();
    }

    @Transactional(readOnly = true)
    public List<CashShiftDto> getShiftsHistory(
        UUID branchId,
        String startDate,
        String endDate,
        UUID cashierId,
        String status,
        String discrepancyType,
        int limit
    ) {
        UUID tenantId = currentTenantId();

        TenantContext context = TenantContextHolder.getContext().orElse(null);
        boolean isGlobalAdmin = context != null && (
            "ADMIN_TENANT".equalsIgnoreCase(context.role()) ||
            "SUPERADMIN".equalsIgnoreCase(context.role())
        );

        UUID effectiveBranchId = branchId;
        if (!isGlobalAdmin && context != null && context.branchId() != null) {
            effectiveBranchId = context.branchId();
        }

        String branchTimezone = "America/La_Paz";
        if (effectiveBranchId != null) {
            try {
                String tz = branchPublicApi.getBranchTimezone(effectiveBranchId);
                if (tz != null && !tz.isBlank()) {
                    branchTimezone = tz;
                }
            } catch (Exception ignored) {}
        }

        ZoneId zone = ZoneId.of(branchTimezone);
        Instant startUtc = null;
        if (startDate != null && !startDate.isBlank()) {
            startUtc = LocalDate.parse(startDate).atStartOfDay(zone).toInstant();
        }
        Instant endUtc = null;
        if (endDate != null && !endDate.isBlank()) {
            endUtc = LocalDate.parse(endDate).atTime(LocalTime.MAX).atZone(zone).toInstant();
        }

        int effectiveLimit = limit > 0 ? Math.min(limit, 200) : 50;
        Pageable pageable = PageRequest.of(0, effectiveLimit, Sort.by(Sort.Direction.DESC, "openedAt"));
        String normalizedStatus = (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status))
            ? status.trim().toUpperCase()
            : null;
        String normalizedDiscrepancy = (discrepancyType != null && !discrepancyType.isBlank() && !"ALL".equalsIgnoreCase(discrepancyType))
            ? discrepancyType.trim().toUpperCase()
            : null;

        UUID filterBranchId = effectiveBranchId;
        UUID ownerId = seesOnlyOwnShifts() ? currentUserId() : null;
        Instant effectiveStartUtc = startUtc;
        Instant effectiveEndUtc = endUtc;

        Specification<CashShift> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("tenantId"), tenantId));
            if (filterBranchId != null) {
                predicates.add(cb.equal(root.get("branchId"), filterBranchId));
            }
            if (effectiveStartUtc != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("openedAt"), effectiveStartUtc));
            }
            if (effectiveEndUtc != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("openedAt"), effectiveEndUtc));
            }
            if (ownerId != null) {
                predicates.add(ownedBy(root, cb, ownerId));
            } else if (cashierId != null) {
                predicates.add(cb.equal(root.get("openedBy"), cashierId));
            }
            if (normalizedStatus != null) {
                predicates.add(cb.equal(root.get("status"), normalizedStatus));
            }
            if (normalizedDiscrepancy != null) {
                predicates.add(cb.isNotNull(root.get("difference")));
                switch (normalizedDiscrepancy) {
                    case "CUADRADO" -> predicates.add(cb.equal(root.get("difference"), BigDecimal.ZERO));
                    case "SOBRANTE" -> predicates.add(cb.greaterThan(root.get("difference"), BigDecimal.ZERO));
                    case "FALTANTE" -> predicates.add(cb.lessThan(root.get("difference"), BigDecimal.ZERO));
                    default -> {
                        // Filtro desconocido: no restringir por diferencia
                    }
                }
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };

        List<CashShift> shifts = cashShiftRepository.findAll(spec, pageable).getContent();

        return shifts.stream()
            .map(s -> "OPEN".equals(s.getStatus()) ? enrichActiveShiftDto(s) : toDto(s, s.getExpectedCash()))
            .toList();
    }

    /** Cierres del usuario actual: los turnos que abrió o los que cerró (TASK-1126). */
    @Transactional(readOnly = true)
    public Page<CashShiftDto> getMyClosedShifts(int page, int size) {
        UUID tenantId = currentTenantId();
        UUID userId = currentUserId();
        Pageable pageable = PageRequest.of(
            Math.max(0, page), Math.clamp(size, 1, 100), Sort.by(Sort.Direction.DESC, "closedAt").and(Sort.by("id"))
        );
        Specification<CashShift> spec = (root, query, cb) -> cb.and(
            cb.equal(root.get("tenantId"), tenantId),
            cb.notEqual(root.get("status"), "OPEN"),
            ownedBy(root, cb, userId)
        );
        return cashShiftRepository.findAll(spec, pageable).map(s -> toDto(s, s.getExpectedCash()));
    }

    private static Predicate ownedBy(Root<CashShift> root, CriteriaBuilder cb, UUID userId) {
        return cb.or(cb.equal(root.get("openedBy"), userId), cb.equal(root.get("closedBy"), userId));
    }

    /** Sin permiso de supervisión ni de reportes, un usuario solo consulta sus propios turnos. */
    private boolean seesOnlyOwnShifts() {
        return TenantContextHolder.getContext()
            .map(context -> !context.hasPermission(SystemPermissions.FINANCE_SHIFTS_SUPERVISOR)
                && !context.hasPermission(SystemPermissions.FINANCE_REPORTS))
            .orElse(false);
    }

    /** Un turno abierto es visible para toda la sucursal: varios cajeros pueden operarlo. */
    private boolean isVisibleToCurrentUser(CashShift shift) {
        if (!seesOnlyOwnShifts() || "OPEN".equalsIgnoreCase(shift.getStatus())) {
            return true;
        }
        UUID userId = currentUserId();
        return userId.equals(shift.getOpenedBy()) || userId.equals(shift.getClosedBy());
    }

    private record OrderAuditRow(
        UUID id,
        String ticketNumber,
        Instant createdAt,
        String customerName,
        String paymentMethod,
        BigDecimal totalAmount,
        String orderStatus,
        String orderType,
        String cancellationReason,
        Integer receiptPrintCount,
        Instant lastPrintedAt
    ) {}

    private record OrderPaymentRow(
        UUID orderId,
        String paymentMethod,
        BigDecimal amount
    ) {}

    private record PaymentMethodTotalRow(
        String paymentMethod,
        BigDecimal totalAmount
    ) {}

    @Transactional(readOnly = true)
    public ShiftAuditDetailDto getShiftAuditDetail(UUID shiftId) {
        UUID tenantId = currentTenantId();
        CashShift shift = cashShiftRepository.findByIdAndTenantId(shiftId, tenantId)
            .filter(this::isVisibleToCurrentUser)
            .orElseThrow(() -> new EntityNotFoundException("Turno de caja", shiftId));

        CashShiftDto shiftDto = "OPEN".equals(shift.getStatus())
            ? enrichActiveShiftDto(shift)
            : toDto(shift, shift.getExpectedCash());

        List<OrderAuditRow> rawOrders = jdbcClient.sql("""
            SELECT id, ticket_number, created_at, customer_name, payment_method, total_amount, order_status, order_type, cancellation_reason, receipt_print_count, last_printed_at
            FROM orders
            WHERE tenant_id = :tenantId AND cash_shift_id = :shiftId
            ORDER BY created_at DESC
        """)
        .param("tenantId", tenantId)
        .param("shiftId", shiftId)
        .query(OrderAuditRow.class)
        .list();

        List<OrderPaymentRow> rawOrderPayments = jdbcClient.sql("""
            SELECT op.order_id, UPPER(op.payment_method) AS payment_method, op.amount
            FROM order_payments op
            INNER JOIN orders o ON o.id = op.order_id
            WHERE o.tenant_id = :tenantId AND o.cash_shift_id = :shiftId
            ORDER BY op.created_at ASC
        """)
        .param("tenantId", tenantId)
        .param("shiftId", shiftId)
        .query(OrderPaymentRow.class)
        .list();

        Map<UUID, List<OrderPaymentSummaryDto>> paymentsByOrder = new LinkedHashMap<>();
        for (OrderPaymentRow row : rawOrderPayments) {
            paymentsByOrder.computeIfAbsent(row.orderId(), k -> new ArrayList<>())
                .add(new OrderPaymentSummaryDto(row.paymentMethod(), row.amount()));
        }

        List<OrderAuditSummaryDto> allOrders = new ArrayList<>(rawOrders.size());
        BigDecimal cashSales = BigDecimal.ZERO;
        BigDecimal cardSales = BigDecimal.ZERO;
        BigDecimal qrSales = BigDecimal.ZERO;
        BigDecimal transferSales = BigDecimal.ZERO;

        for (OrderAuditRow order : rawOrders) {
            List<OrderPaymentSummaryDto> orderPayments = paymentsByOrder.getOrDefault(order.id(), List.of());
            if (orderPayments.isEmpty()
                && order.paymentMethod() != null
                && !order.paymentMethod().isBlank()
                && !"MIXED".equalsIgnoreCase(order.paymentMethod())
                && order.totalAmount() != null
                && order.totalAmount().compareTo(BigDecimal.ZERO) > 0) {
                orderPayments = List.of(new OrderPaymentSummaryDto(order.paymentMethod().toUpperCase(), order.totalAmount()));
            }

            allOrders.add(new OrderAuditSummaryDto(
                order.id(),
                order.ticketNumber(),
                order.createdAt(),
                order.customerName(),
                order.paymentMethod(),
                order.totalAmount(),
                order.orderStatus(),
                order.orderType(),
                order.cancellationReason(),
                orderPayments,
                order.receiptPrintCount() != null ? order.receiptPrintCount() : 0,
                order.lastPrintedAt()
            ));

            if ("PAID".equalsIgnoreCase(order.orderStatus())) {
                for (OrderPaymentSummaryDto p : orderPayments) {
                    String pm = p.paymentMethod() != null ? p.paymentMethod().toUpperCase() : "CASH";
                    BigDecimal amt = p.amount() != null ? p.amount() : BigDecimal.ZERO;
                    switch (pm) {
                        case "CARD" -> cardSales = cardSales.add(amt);
                        case "QR" -> qrSales = qrSales.add(amt);
                        case "TRANSFER" -> transferSales = transferSales.add(amt);
                        default -> cashSales = cashSales.add(amt);
                    }
                }
            }
        }

        if (cashSales.compareTo(BigDecimal.ZERO) == 0 && shift.getTotalCashSales() != null && shift.getTotalCashSales().compareTo(BigDecimal.ZERO) > 0) {
            cashSales = shift.getTotalCashSales();
        }
        if (cardSales.compareTo(BigDecimal.ZERO) == 0 && shift.getTotalCardSales() != null && shift.getTotalCardSales().compareTo(BigDecimal.ZERO) > 0) {
            cardSales = shift.getTotalCardSales();
        }
        if (qrSales.compareTo(BigDecimal.ZERO) == 0 && transferSales.compareTo(BigDecimal.ZERO) == 0
            && shift.getTotalOtherSales() != null && shift.getTotalOtherSales().compareTo(BigDecimal.ZERO) > 0) {
            qrSales = shift.getTotalOtherSales();
        }

        List<OrderAuditSummaryDto> refunds = allOrders.stream()
            .filter(o -> "CANCELLED".equalsIgnoreCase(o.orderStatus()))
            .toList();

        List<Expense> expenses = expenseRepository.findByTenantIdAndCashShiftIdOrderByCreatedAtDesc(tenantId, shiftId);
        List<ExpenseDto> expenseDtos = expenses.stream().map(this::toExpenseDto).toList();

        return new ShiftAuditDetailDto(
            shiftDto,
            cashSales,
            cardSales,
            qrSales,
            transferSales,
            allOrders,
            expenseDtos,
            refunds
        );
    }

    private ExpenseDto toExpenseDto(Expense expense) {
        return new ExpenseDto(
            expense.getId(),
            expense.getTenantId(),
            expense.getBranchId(),
            expense.getCashShiftId(),
            expense.getExpenseType(),
            expense.getDescription(),
            expense.getAmount(),
            expense.isPaidFromCashDrawer(),
            expense.getApprovalStatus(),
            expense.getApprovedBy(),
            resolveUserName(expense.getApprovedBy()),
            expense.getEvidenceUrl(),
            expense.getApprovalNotes(),
            expense.getExpenseDate(),
            expense.getCreatedBy(),
            resolveUserName(expense.getCreatedBy()),
            expense.getCreatedAt()
        );
    }

    @Transactional(readOnly = true)
    public CashShiftDto getShiftById(UUID shiftId) {
        UUID tenantId = currentTenantId();
        CashShift shift = cashShiftRepository.findByIdAndTenantId(shiftId, tenantId)
            .filter(this::isVisibleToCurrentUser)
            .orElseThrow(() -> new EntityNotFoundException("Turno de caja", shiftId));
        return "OPEN".equals(shift.getStatus()) ? enrichActiveShiftDto(shift) : toDto(shift, shift.getExpectedCash());
    }

    @Transactional(readOnly = true)
    public CashShiftSummaryDto getShiftSummary(UUID shiftId) {
        CashShiftDto shiftDto = getShiftById(shiftId);
        int approvedCount = expenseRepository.countByTenantIdAndCashShiftIdAndApprovalStatus(
            shiftDto.tenantId(), shiftId, "APPROVED"
        );
        int pendingCount = expenseRepository.countByTenantIdAndCashShiftIdAndApprovalStatus(
            shiftDto.tenantId(), shiftId, "PENDING_APPROVAL"
        );

        return new CashShiftSummaryDto(
            shiftDto,
            0,
            approvedCount,
            pendingCount
        );
    }

    void updateRunningSales(UUID tenantId, UUID branchId, UUID cashShiftId, String paymentMethod, BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }

        Optional<CashShift> shiftOpt;
        if (cashShiftId != null) {
            shiftOpt = cashShiftRepository.findByIdAndTenantId(cashShiftId, tenantId);
        } else {
            shiftOpt = cashShiftRepository.findByTenantIdAndBranchIdAndStatus(tenantId, branchId, "OPEN");
        }

        if (shiftOpt.isPresent()) {
            CashShift shift = shiftOpt.get();
            if ("OPEN".equalsIgnoreCase(shift.getStatus())) {
                String method = paymentMethod != null ? paymentMethod.toUpperCase() : "CASH";
                if ("CASH".equals(method)) {
                    shift.setTotalCashSales(shift.getTotalCashSales().add(amount).setScale(2, RoundingMode.HALF_UP));
                } else if ("CARD".equals(method)) {
                    shift.setTotalCardSales(shift.getTotalCardSales().add(amount).setScale(2, RoundingMode.HALF_UP));
                } else if ("QR".equals(method) || "TRANSFER".equals(method)) {
                    shift.setTotalOtherSales(shift.getTotalOtherSales().add(amount).setScale(2, RoundingMode.HALF_UP));
                }
                cashShiftRepository.save(shift);
            }
        }
    }

    void recordRefund(UUID tenantId, UUID branchId, UUID cashShiftId, BigDecimal refundAmount) {
        if (refundAmount == null || refundAmount.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }

        Optional<CashShift> shiftOpt;
        if (cashShiftId != null) {
            shiftOpt = cashShiftRepository.findByIdAndTenantId(cashShiftId, tenantId);
        } else {
            shiftOpt = cashShiftRepository.findByTenantIdAndBranchIdAndStatus(tenantId, branchId, "OPEN");
        }

        if (shiftOpt.isPresent()) {
            CashShift shift = shiftOpt.get();
            BigDecimal current = shift.getTotalCashRefunds() != null ? shift.getTotalCashRefunds() : BigDecimal.ZERO;
            shift.setTotalCashRefunds(current.add(refundAmount).setScale(2, RoundingMode.HALF_UP));
            cashShiftRepository.save(shift);
        }
    }

    private CashShiftDto enrichActiveShiftDto(CashShift shift) {
        BigDecimal cashSales = shift.getTotalCashSales() != null ? shift.getTotalCashSales() : BigDecimal.ZERO;
        BigDecimal cardSales = shift.getTotalCardSales() != null ? shift.getTotalCardSales() : BigDecimal.ZERO;
        BigDecimal otherSales = shift.getTotalOtherSales() != null ? shift.getTotalOtherSales() : BigDecimal.ZERO;

        List<Expense> approvedExpenses = expenseRepository
            .findByTenantIdAndCashShiftIdAndPaidFromCashDrawerTrueAndApprovalStatus(
                shift.getTenantId(), shift.getId(), "APPROVED"
            );
        BigDecimal cashExpenses = approvedExpenses.stream()
            .map(Expense::getAmount)
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .setScale(2, RoundingMode.HALF_UP);

        BigDecimal cashRefunds = shift.getTotalCashRefunds() != null ? shift.getTotalCashRefunds() : BigDecimal.ZERO;
        BigDecimal expectedCash = shift.getInitialCash()
            .add(cashSales)
            .subtract(cashExpenses)
            .subtract(cashRefunds)
            .setScale(2, RoundingMode.HALF_UP);

        return new CashShiftDto(
            shift.getId(),
            shift.getTenantId(),
            shift.getBranchId(),
            shift.getOpenedBy(),
            resolveUserName(shift.getOpenedBy()),
            shift.getClosedBy(),
            resolveUserName(shift.getClosedBy()),
            shift.getOpenedAt(),
            shift.getClosedAt(),
            shift.getInitialCash(),
            cashSales,
            cardSales,
            otherSales,
            cashExpenses,
            cashRefunds,
            expectedCash,
            shift.getActualCash(),
            shift.getDifference(),
            shift.getStatus(),
            shift.getConsolidatedBy(),
            resolveUserName(shift.getConsolidatedBy()),
            shift.getConsolidatedAt(),
            shift.getConsolidationNotes(),
            shift.getServiceSessionId(),
            loadSalesBreakdownByShift(shift)
        );
    }

    private CashShiftDto toDto(CashShift shift, BigDecimal expectedCash) {
        return new CashShiftDto(
            shift.getId(),
            shift.getTenantId(),
            shift.getBranchId(),
            shift.getOpenedBy(),
            resolveUserName(shift.getOpenedBy()),
            shift.getClosedBy(),
            resolveUserName(shift.getClosedBy()),
            shift.getOpenedAt(),
            shift.getClosedAt(),
            shift.getInitialCash(),
            shift.getTotalCashSales(),
            shift.getTotalCardSales(),
            shift.getTotalOtherSales(),
            shift.getTotalCashExpenses(),
            shift.getTotalCashRefunds() != null ? shift.getTotalCashRefunds() : BigDecimal.ZERO,
            expectedCash != null ? expectedCash : shift.getExpectedCash(),
            shift.getActualCash(),
            shift.getDifference(),
            shift.getStatus(),
            shift.getConsolidatedBy(),
            resolveUserName(shift.getConsolidatedBy()),
            shift.getConsolidatedAt(),
            shift.getConsolidationNotes(),
            shift.getServiceSessionId(),
            loadSalesBreakdownByShift(shift)
        );
    }

    private Map<String, BigDecimal> emptyMethodBreakdown() {
        Map<String, BigDecimal> map = new LinkedHashMap<>();
        map.put("CASH", BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        map.put("QR", BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        map.put("CARD", BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        map.put("TRANSFER", BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        return map;
    }

    private Map<String, BigDecimal> loadSalesBreakdownByShift(CashShift shift) {
        Map<String, BigDecimal> breakdown = emptyMethodBreakdown();
        if (shift.getId() == null || shift.getTenantId() == null) {
            return Map.copyOf(breakdown);
        }

        List<PaymentMethodTotalRow> rows = jdbcClient.sql("""
            SELECT UPPER(op.payment_method) AS payment_method, COALESCE(SUM(op.amount), 0) AS total_amount
            FROM order_payments op
            INNER JOIN orders o ON o.id = op.order_id
            WHERE o.tenant_id = :tenantId
              AND o.cash_shift_id = :shiftId
              AND UPPER(o.order_status) = 'PAID'
            GROUP BY UPPER(op.payment_method)
        """)
        .param("tenantId", shift.getTenantId())
        .param("shiftId", shift.getId())
        .query(PaymentMethodTotalRow.class)
        .list();

        boolean hasOrderPaymentRows = false;
        for (PaymentMethodTotalRow row : rows) {
            if (row.paymentMethod() != null && row.totalAmount() != null && row.totalAmount().compareTo(BigDecimal.ZERO) > 0) {
                hasOrderPaymentRows = true;
                breakdown.merge(
                    row.paymentMethod().toUpperCase(),
                    row.totalAmount().setScale(2, RoundingMode.HALF_UP),
                    BigDecimal::add
                );
            }
        }

        if (!hasOrderPaymentRows) {
            BigDecimal cash = zeroIfNull(shift.getTotalCashSales()).setScale(2, RoundingMode.HALF_UP);
            BigDecimal card = zeroIfNull(shift.getTotalCardSales()).setScale(2, RoundingMode.HALF_UP);
            BigDecimal other = zeroIfNull(shift.getTotalOtherSales()).setScale(2, RoundingMode.HALF_UP);
            breakdown.put("CASH", cash);
            breakdown.put("CARD", card);
            breakdown.put("QR", other);
        }
        return Map.copyOf(breakdown);
    }

    public CashShiftDto consolidateShift(UUID shiftId, String notes) {
        UUID tenantId = currentTenantId();
        UUID adminId = currentUserId();

        CashShift shift = cashShiftRepository.findByIdAndTenantId(shiftId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Turno de caja", shiftId));

        if (!"CLOSED".equalsIgnoreCase(shift.getStatus())) {
            throw new BusinessRuleException("Solo se pueden consolidar turnos en estado CERRADO");
        }

        shift.consolidate(adminId, notes);
        CashShift saved = cashShiftRepository.save(shift);
        return toDto(saved, saved.getExpectedCash());
    }

    public CashShiftDto reopenShift(UUID shiftId) {
        UUID tenantId = currentTenantId();
        tenantEntitlementService.assertPosAndShiftOperationsAllowed(tenantId);

        CashShift shift = cashShiftRepository.findByIdAndTenantId(shiftId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Turno de caja", shiftId));

        if (!"CONSOLIDATED".equalsIgnoreCase(shift.getStatus())) {
            throw new BusinessRuleException("Solo se pueden reabrir turnos en estado CONSOLIDADO");
        }

        shift.reopenToClosed();
        CashShift saved = cashShiftRepository.save(shift);
        return toDto(saved, saved.getExpectedCash());
    }

    private String resolveUserName(UUID userId) {
        if (userId == null) {
            return null;
        }
        return userPublicApi.findUserSummary(userId)
            .map(u -> (u.fullName() != null && !u.fullName().isBlank()) ? u.fullName() : u.username())
            .orElse("Usuario");
    }

    // ------------------------------------------------------------------------
    // Jornadas Operativas de Sucursal y Consolidación (TASK-812)
    // ------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<ServiceSessionOverviewDto> listServiceSessions(UUID branchId, int limit) {
        UUID tenantId = currentTenantId();
        UUID effectiveBranchId = branchId != null ? branchId : TenantContextHolder.getBranchId();
        if (effectiveBranchId == null) {
            return List.of();
        }
        int effectiveLimit = limit > 0 ? Math.min(limit, 50) : 20;
        List<BranchServiceSessionDto> sessions = dailyMenuPublicApi.listServiceSessions(tenantId, effectiveBranchId, effectiveLimit);
        if (sessions.isEmpty()) {
            return List.of();
        }
        List<UUID> sessionIds = sessions.stream().map(BranchServiceSessionDto::id).toList();
        Map<UUID, List<CashShiftDto>> shiftsBySession = cashShiftRepository
            .findByTenantIdAndBranchIdAndServiceSessionIdInOrderByOpenedAtDesc(tenantId, effectiveBranchId, sessionIds)
            .stream()
            .collect(Collectors.groupingBy(
                CashShift::getServiceSessionId,
                Collectors.mapping(
                    s -> "OPEN".equalsIgnoreCase(s.getStatus()) ? enrichActiveShiftDto(s) : toDto(s, s.getExpectedCash()),
                    Collectors.toList()
                )
            ));

        return sessions.stream()
            .map(s -> buildServiceSessionOverview(s, shiftsBySession.getOrDefault(s.id(), List.of())))
            .toList();
    }

    public ServiceSessionOverviewDto openServiceSession(ConfigureServiceSessionRequest request) {
        UUID tenantId = currentTenantId();
        UUID userId = currentUserId();
        tenantEntitlementService.assertPosAndShiftOperationsAllowed(tenantId);

        BranchServiceSessionDto saved = dailyMenuPublicApi.configureServiceSession(tenantId, userId, request);
        List<CashShiftDto> attachedShifts = cashShiftRepository
            .findByTenantIdAndServiceSessionIdOrderByOpenedAtDesc(tenantId, saved.id())
            .stream()
            .map(s -> "OPEN".equalsIgnoreCase(s.getStatus()) ? enrichActiveShiftDto(s) : toDto(s, s.getExpectedCash()))
            .toList();

        return buildServiceSessionOverview(saved, attachedShifts);
    }

    public ServiceSessionOverviewDto closeServiceSession(UUID sessionId) {
        UUID tenantId = currentTenantId();
        if (cashShiftRepository.existsByTenantIdAndServiceSessionIdAndStatus(tenantId, sessionId, "OPEN")) {
            throw new BusinessRuleException("No se puede cerrar la jornada mientras existan turnos de caja abiertos.");
        }
        BranchServiceSessionDto session = dailyMenuPublicApi.findServiceSession(tenantId, sessionId)
            .orElseThrow(() -> new EntityNotFoundException("Jornada", sessionId));
        authorizationService.assertNonePendingInBranch(tenantId, session.branchId());
        BranchServiceSessionDto closed = dailyMenuPublicApi.closeServiceSession(tenantId, sessionId);
        List<CashShiftDto> attachedShifts = cashShiftRepository
            .findByTenantIdAndServiceSessionIdOrderByOpenedAtDesc(tenantId, closed.id())
            .stream()
            .map(s -> "OPEN".equalsIgnoreCase(s.getStatus()) ? enrichActiveShiftDto(s) : toDto(s, s.getExpectedCash()))
            .toList();

        return buildServiceSessionOverview(closed, attachedShifts);
    }

    private ServiceSessionOverviewDto buildServiceSessionOverview(BranchServiceSessionDto session, List<CashShiftDto> shifts) {
        int openCount = 0;
        int closedCount = 0;
        BigDecimal totalInitial = BigDecimal.ZERO;
        BigDecimal totalCashSales = BigDecimal.ZERO;
        BigDecimal totalCardSales = BigDecimal.ZERO;
        BigDecimal totalOtherSales = BigDecimal.ZERO;
        BigDecimal totalExpenses = BigDecimal.ZERO;
        BigDecimal totalRefunds = BigDecimal.ZERO;
        BigDecimal totalExpected = BigDecimal.ZERO;
        BigDecimal totalActual = BigDecimal.ZERO;
        BigDecimal totalDiff = BigDecimal.ZERO;
        Map<String, BigDecimal> aggregatedByMethod = emptyMethodBreakdown();

        for (CashShiftDto s : shifts) {
            if ("OPEN".equalsIgnoreCase(s.status())) {
                openCount++;
            } else {
                closedCount++;
            }
            totalInitial = totalInitial.add(zeroIfNull(s.initialCash()));
            totalCashSales = totalCashSales.add(zeroIfNull(s.totalCashSales()));
            totalCardSales = totalCardSales.add(zeroIfNull(s.totalCardSales()));
            totalOtherSales = totalOtherSales.add(zeroIfNull(s.totalOtherSales()));
            totalExpenses = totalExpenses.add(zeroIfNull(s.totalCashExpenses()));
            totalRefunds = totalRefunds.add(zeroIfNull(s.totalCashRefunds()));
            totalExpected = totalExpected.add(zeroIfNull(s.expectedCash()));
            totalActual = totalActual.add(zeroIfNull(s.actualCash()));
            totalDiff = totalDiff.add(zeroIfNull(s.difference()));
            if (s.salesByPaymentMethod() != null && !s.salesByPaymentMethod().isEmpty()) {
                for (Map.Entry<String, BigDecimal> entry : s.salesByPaymentMethod().entrySet()) {
                    aggregatedByMethod.merge(
                        entry.getKey().toUpperCase(),
                        zeroIfNull(entry.getValue()).setScale(2, RoundingMode.HALF_UP),
                        BigDecimal::add
                    );
                }
            }
        }

        return new ServiceSessionOverviewDto(
            session,
            shifts,
            openCount,
            closedCount,
            totalInitial.setScale(2, RoundingMode.HALF_UP),
            totalCashSales.setScale(2, RoundingMode.HALF_UP),
            totalCardSales.setScale(2, RoundingMode.HALF_UP),
            totalOtherSales.setScale(2, RoundingMode.HALF_UP),
            totalExpenses.setScale(2, RoundingMode.HALF_UP),
            totalRefunds.setScale(2, RoundingMode.HALF_UP),
            totalExpected.setScale(2, RoundingMode.HALF_UP),
            totalActual.setScale(2, RoundingMode.HALF_UP),
            totalDiff.setScale(2, RoundingMode.HALF_UP),
            Map.copyOf(aggregatedByMethod)
        );
    }

    private BigDecimal zeroIfNull(BigDecimal val) {
        return val != null ? val : BigDecimal.ZERO;
    }
}
