package com.restaurant.app.modules.finance.internal.application;

import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.catalog.api.BranchServiceSessionDto;
import com.restaurant.app.modules.catalog.api.ConfigureServiceSessionRequest;
import com.restaurant.app.modules.finance.api.CashShiftDto;
import com.restaurant.app.modules.finance.api.ServiceSessionOverviewDto;
import com.restaurant.app.modules.finance.internal.domain.CashShift;
import com.restaurant.app.modules.finance.internal.domain.SalesByMethod;
import com.restaurant.app.modules.finance.internal.domain.ShiftStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Jornadas de la sucursal con sus turnos y totales (TASK-812). */
@Service
@Transactional
public class ServiceSessionService {

    private static final int DEFAULT_LIMIT = 20;
    private static final int MAX_LIMIT = 50;

    private final ServiceSessions sessions;
    private final CashShiftStore shifts;
    private final PlanGuard planGuard;
    private final ShiftAuthorizationService authorizations;
    private final ShiftDtoAssembler assembler;
    private final ShiftLifecycleService lifecycle;

    ServiceSessionService(
        ServiceSessions sessions,
        CashShiftStore shifts,
        PlanGuard planGuard,
        ShiftAuthorizationService authorizations,
        ShiftDtoAssembler assembler,
        ShiftLifecycleService lifecycle
    ) {
        this.sessions = sessions;
        this.shifts = shifts;
        this.planGuard = planGuard;
        this.authorizations = authorizations;
        this.assembler = assembler;
        this.lifecycle = lifecycle;
    }

    @Transactional(readOnly = true)
    public List<ServiceSessionOverviewDto> listServiceSessions(UUID branchId, int limit) {
        UUID tenantId = Caller.tenantId();
        UUID queriedBranchId = branchId != null ? branchId : TenantContextHolder.getBranchId();
        if (queriedBranchId == null) {
            return List.of();
        }
        List<BranchServiceSessionDto> found = sessions.list(
            tenantId, queriedBranchId, limit > 0 ? Math.min(limit, MAX_LIMIT) : DEFAULT_LIMIT
        );
        if (found.isEmpty()) {
            return List.of();
        }
        Map<UUID, List<CashShiftDto>> shiftsBySession = shifts
            .listByServiceSessions(tenantId, queriedBranchId, found.stream().map(BranchServiceSessionDto::id).toList())
            .stream()
            .collect(Collectors.groupingBy(
                CashShift::serviceSessionId, Collectors.mapping(assembler::toDto, Collectors.toList())
            ));
        return found.stream()
            .map(session -> overview(session, shiftsBySession.getOrDefault(session.id(), List.of())))
            .toList();
    }

    public ServiceSessionOverviewDto openServiceSession(ConfigureServiceSessionRequest request) {
        UUID tenantId = Caller.tenantId();
        UUID userId = Caller.userId();
        planGuard.assertCashOperationsAllowed(tenantId);
        return overview(tenantId, sessions.configure(tenantId, userId, request));
    }

    /** Consolida los turnos cuadrados; los que tienen diferencia siguen en revisión con la jornada cerrada. */
    public ServiceSessionOverviewDto closeServiceSession(UUID sessionId) {
        UUID tenantId = Caller.tenantId();
        List<CashShift> dayShifts = shifts.listByServiceSession(tenantId, sessionId);
        if (dayShifts.stream().anyMatch(ServiceSessionService::isUnfinished)) {
            throw new BusinessRuleException(
                "No se puede cerrar la jornada mientras existan turnos de caja abiertos, en cierre o devueltos."
            );
        }
        BranchServiceSessionDto session = sessions.find(tenantId, sessionId)
            .orElseThrow(() -> new EntityNotFoundException("Jornada", sessionId));
        authorizations.assertNonePendingInBranch(tenantId, session.branchId());
        lifecycle.consolidateBalanced(dayShifts.stream().map(CashShift::id).toList());
        return overview(tenantId, sessions.close(tenantId, sessionId));
    }

    private static boolean isUnfinished(CashShift shift) {
        return !shift.isCounted() || shift.status() == ShiftStatus.RETURNED;
    }

    private ServiceSessionOverviewDto overview(UUID tenantId, BranchServiceSessionDto session) {
        return overview(
            session, shifts.listByServiceSession(tenantId, session.id()).stream().map(assembler::toDto).toList()
        );
    }

    private ServiceSessionOverviewDto overview(BranchServiceSessionDto session, List<CashShiftDto> shifts) {
        int openCount = (int) shifts.stream().filter(shift -> ShiftStatus.valueOf(shift.status()).occupiesDrawer()).count();
        SalesByMethod salesByMethod = shifts.stream()
            .map(CashShiftDto::salesByPaymentMethod)
            .reduce(SalesByMethod.empty(), SalesByMethod::plus, (left, right) -> left.plus(right.asMap()));
        return new ServiceSessionOverviewDto(
            session,
            shifts,
            openCount,
            shifts.size() - openCount,
            total(shifts, CashShiftDto::initialCash),
            total(shifts, CashShiftDto::totalCashSales),
            total(shifts, CashShiftDto::totalCardSales),
            total(shifts, CashShiftDto::totalOtherSales),
            total(shifts, CashShiftDto::totalCashExpenses),
            total(shifts, CashShiftDto::totalCashRefunds),
            total(shifts, CashShiftDto::expectedCash),
            total(shifts, CashShiftDto::actualCash),
            total(shifts, CashShiftDto::difference),
            salesByMethod.asMap(),
            assembler.nameOf(session.configuredBy())
        );
    }

    private static BigDecimal total(List<CashShiftDto> shifts, Function<CashShiftDto, BigDecimal> amount) {
        return shifts.stream()
            .map(amount)
            .filter(Objects::nonNull)
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .setScale(2, RoundingMode.HALF_UP);
    }
}
