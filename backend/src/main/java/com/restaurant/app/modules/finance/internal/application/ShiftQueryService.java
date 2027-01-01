package com.restaurant.app.modules.finance.internal.application;

import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.finance.api.CashShiftDto;
import com.restaurant.app.modules.finance.api.CashShiftSummaryDto;
import com.restaurant.app.modules.finance.api.OrderAuditSummaryDto;
import com.restaurant.app.modules.finance.api.OrderPaymentSummaryDto;
import com.restaurant.app.modules.finance.api.ShiftAuditDetailDto;
import com.restaurant.app.modules.finance.api.ShiftStockIncidents;
import com.restaurant.app.modules.finance.api.StockIncidentDto;
import org.springframework.beans.factory.ObjectProvider;
import com.restaurant.app.modules.finance.api.ShiftEventDto;
import com.restaurant.app.modules.finance.internal.application.ShiftSalesReader.SoldOrder;
import com.restaurant.app.modules.finance.api.RefundDto;
import com.restaurant.app.modules.finance.internal.domain.Refund;
import com.restaurant.app.modules.finance.internal.domain.AuditedSales;
import com.restaurant.app.modules.finance.internal.domain.CashShift;
import com.restaurant.app.modules.finance.internal.domain.MethodAmount;
import com.restaurant.app.modules.finance.internal.domain.ShiftEvent;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Consultas de turnos: activos, historial, propios y revisión. */
@Service
@Transactional(readOnly = true)
public class ShiftQueryService {

    private static final int DEFAULT_HISTORY_LIMIT = 50;
    private static final int MAX_HISTORY_LIMIT = 200;

    private final CashShiftStore shifts;
    private final ShiftsInCourse shiftsInCourse;
    private final ShiftSalesReader salesReader;
    private final ShiftExpenses expenses;
    private final ShiftSettings settings;
    private final ShiftDtoAssembler assembler;
    private final RefundStore refunds;
    private final ObjectProvider<ShiftStockIncidents> stockIncidents;

    ShiftQueryService(
        CashShiftStore shifts,
        ShiftsInCourse shiftsInCourse,
        ShiftSalesReader salesReader,
        ShiftExpenses expenses,
        ShiftSettings settings,
        ShiftDtoAssembler assembler,
        RefundStore refunds,
        ObjectProvider<ShiftStockIncidents> stockIncidents
    ) {
        this.shifts = shifts;
        this.shiftsInCourse = shiftsInCourse;
        this.salesReader = salesReader;
        this.expenses = expenses;
        this.settings = settings;
        this.assembler = assembler;
        this.refunds = refunds;
        this.stockIncidents = stockIncidents;
    }

    /** Turno abierto del usuario actual: el propio o el común de la sucursal, nunca el de otro cajero. */
    public Optional<CashShiftDto> findActiveShift(UUID tenantId, UUID branchId) {
        if (tenantId == null || branchId == null) {
            return Optional.empty();
        }
        return shiftsInCourse.openFor(tenantId, branchId, TenantContextHolder.getUserId()).map(assembler::toDto);
    }

    public Optional<CashShiftDto> findActiveShiftForUser(UUID tenantId, UUID branchId, UUID userId) {
        if (tenantId == null || branchId == null || userId == null) {
            return Optional.empty();
        }
        return shifts.listInCourse(tenantId, branchId).stream()
            .filter(shift -> shift.isOpen() && shift.openedBy().equals(userId))
            .findFirst()
            .map(assembler::toDto);
    }

    public List<CashShiftDto> listActiveShifts(UUID tenantId, UUID branchId) {
        if (tenantId == null || branchId == null) {
            return List.of();
        }
        return toDtos(shifts.listInCourse(tenantId, branchId).stream().filter(CashShift::isOpen).toList());
    }

    /** Incluye el turno en cierre, para poder retomarlo. */
    public Optional<CashShiftDto> getCurrentShift(UUID branchId) {
        UUID tenantId = Caller.tenantId();
        return branchId == null
            ? Optional.empty()
            : shiftsInCourse.of(tenantId, branchId, TenantContextHolder.getUserId()).map(assembler::toDto);
    }

    public List<CashShiftDto> getActiveShifts(UUID branchId) {
        UUID tenantId = Caller.tenantId();
        return branchId == null ? List.of() : toDtos(shifts.listInCourse(tenantId, branchId));
    }

    public List<CashShiftDto> getShifts(UUID branchId) {
        return toDtos(shifts.list(Caller.tenantId(), branchId).stream().filter(Caller::canSee).toList());
    }

    public List<CashShiftDto> getShiftsHistory(
        UUID branchId,
        String startDate,
        String endDate,
        UUID cashierId,
        String status,
        String discrepancyType,
        int limit
    ) {
        UUID tenantId = Caller.tenantId();
        UUID queriedBranchId = Caller.branchToQuery(branchId);
        ZoneId zone = settings.timezoneOf(queriedBranchId);
        UUID ownerId = Caller.seesOnlyOwnShifts() ? Caller.userId() : null;
        return toDtos(shifts.search(new CashShiftStore.HistoryFilter(
            tenantId,
            queriedBranchId,
            ownerId,
            ownerId == null ? cashierId : null,
            isBlank(startDate) ? null : LocalDate.parse(startDate).atStartOfDay(zone).toInstant(),
            isBlank(endDate) ? null : LocalDate.parse(endDate).atTime(LocalTime.MAX).atZone(zone).toInstant(),
            choice(status),
            choice(discrepancyType),
            limit > 0 ? Math.min(limit, MAX_HISTORY_LIMIT) : DEFAULT_HISTORY_LIMIT
        )));
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    /** Vacío o "ALL" no filtra. */
    private static String choice(String value) {
        return isBlank(value) || "ALL".equalsIgnoreCase(value) ? null : value.trim().toUpperCase(Locale.ROOT);
    }

    /** Cierres del usuario actual: los turnos que abrió, operó o cerró (TASK-1126). */
    public PagedResult<CashShiftDto> getMyClosedShifts(int page, int size) {
        return shifts.listClosedOperatedBy(
            Caller.tenantId(), Caller.userId(), Math.max(0, page), Math.clamp(size, 1, 100)
        ).map(assembler::toDto);
    }

    public CashShiftDto getShiftById(UUID shiftId) {
        return assembler.toDto(requireVisible(Caller.tenantId(), shiftId));
    }

    public CashShiftSummaryDto getShiftSummary(UUID shiftId) {
        CashShiftDto shift = getShiftById(shiftId);
        return new CashShiftSummaryDto(
            shift,
            0,
            expenses.countApproved(shift.tenantId(), shiftId),
            expenses.countPending(shift.tenantId(), shiftId)
        );
    }

    public ShiftAuditDetailDto getShiftAuditDetail(UUID shiftId) {
        UUID tenantId = Caller.tenantId();
        CashShift shift = requireVisible(tenantId, shiftId);
        List<OrderAuditSummaryDto> orders = auditedOrders(tenantId, shiftId);
        AuditedSales sales = AuditedSales.of(
            orders.stream()
                // Una venta anulada se cobró: sigue contando y su devolución resta aparte.
                .filter(order -> !"PENDING".equalsIgnoreCase(order.orderStatus()))
                .flatMap(order -> order.payments().stream())
                .map(payment -> new MethodAmount(payment.paymentMethod(), payment.amount()))
                .toList(),
            shift.sales()
        );
        return new ShiftAuditDetailDto(
            assembler.toDto(shift),
            sales.cash(),
            sales.card(),
            sales.qr(),
            sales.transfer(),
            orders,
            expenses.list(tenantId, shiftId),
            refunds.listByShift(tenantId, shiftId).stream().map(this::toDto).toList(),
            shifts.history(tenantId, shiftId).stream().map(this::toDto).toList(),
            stockIncidentsOf(tenantId, orders)
        );
    }

    private List<StockIncidentDto> stockIncidentsOf(UUID tenantId, List<OrderAuditSummaryDto> orders) {
        ShiftStockIncidents port = stockIncidents.getIfAvailable();
        return port == null || orders.isEmpty()
            ? List.of()
            : port.ofOrders(tenantId, orders.stream().map(OrderAuditSummaryDto::id).toList());
    }

    private RefundDto toDto(Refund refund) {
        return new RefundDto(
            refund.id(), refund.orderId(), refund.ticketNumber(), refund.amount(), refund.method().name(),
            refund.source().name(), refund.reason(), refund.fromEarlierShift(),
            assembler.nameOf(refund.requestedBy()), assembler.nameOf(refund.authorizedBy()), refund.createdAt()
        );
    }

    private ShiftEventDto toDto(ShiftEvent event) {
        return new ShiftEventDto(
            event.type().name(), assembler.nameOf(event.actorId()), event.reason(), event.occurredAt()
        );
    }

    private List<OrderAuditSummaryDto> auditedOrders(UUID tenantId, UUID shiftId) {
        Map<UUID, List<OrderPaymentSummaryDto>> paymentsByOrder = new LinkedHashMap<>();
        for (ShiftSalesReader.OrderPayment payment : salesReader.payments(tenantId, shiftId)) {
            paymentsByOrder.computeIfAbsent(payment.orderId(), id -> new ArrayList<>())
                .add(new OrderPaymentSummaryDto(payment.paymentMethod(), payment.amount()));
        }
        return salesReader.orders(tenantId, shiftId).stream()
            .map(order -> toAuditDto(order, paymentsByOrder.getOrDefault(order.id(), List.of())))
            .toList();
    }

    private static OrderAuditSummaryDto toAuditDto(SoldOrder order, List<OrderPaymentSummaryDto> payments) {
        return new OrderAuditSummaryDto(
            order.id(),
            order.ticketNumber(),
            order.createdAt(),
            order.customerName(),
            order.paymentMethod(),
            order.totalAmount(),
            order.orderStatus(),
            order.orderType(),
            order.cancellationReason(),
            payments.isEmpty() ? impliedPayment(order) : payments,
            order.receiptPrintCount() != null ? order.receiptPrintCount() : 0,
            order.lastPrintedAt()
        );
    }

    /** Las órdenes antiguas sin detalle de pagos se cobraron por completo con su método. */
    private static List<OrderPaymentSummaryDto> impliedPayment(SoldOrder order) {
        boolean singleMethod = !isBlank(order.paymentMethod()) && !"MIXED".equalsIgnoreCase(order.paymentMethod());
        return singleMethod && order.totalAmount() != null && order.totalAmount().signum() > 0
            ? List.of(new OrderPaymentSummaryDto(order.paymentMethod().toUpperCase(Locale.ROOT), order.totalAmount()))
            : List.of();
    }

    private CashShift requireVisible(UUID tenantId, UUID shiftId) {
        return shifts.find(tenantId, shiftId)
            .filter(Caller::canSee)
            .orElseThrow(() -> new EntityNotFoundException("Turno de caja", shiftId));
    }

    private List<CashShiftDto> toDtos(List<CashShift> found) {
        return found.stream().map(assembler::toDto).toList();
    }
}
