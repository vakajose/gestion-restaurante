package com.restaurant.app.modules.finance.internal.application;

import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.common.exception.ResourceConflictException;
import com.restaurant.app.core.common.exception.UnauthorizedOperationException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.modules.finance.api.CashShiftDto;
import com.restaurant.app.modules.finance.api.CloseShiftRequest;
import com.restaurant.app.modules.finance.api.OpenShiftRequest;
import com.restaurant.app.modules.finance.api.ShiftCounterOptionsDto;
import com.restaurant.app.modules.finance.api.SaveShiftCountRequest;
import com.restaurant.app.modules.finance.internal.domain.CashShift;
import com.restaurant.app.modules.finance.internal.domain.ReconciliationKind;
import com.restaurant.app.modules.finance.internal.domain.SharingMode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/** Abrir, cerrar, revisar y consolidar un turno. */
@Service
@Transactional
public class ShiftLifecycleService {

    private final CashShiftStore shifts;
    private final ShiftExpenses expenses;
    private final ShiftSettings settings;
    private final ServiceSessions serviceSessions;
    private final PlanGuard planGuard;
    private final ShiftAuthorizationService authorizations;
    private final ShiftDtoAssembler assembler;
    private final CounterReconciliations counters;

    private final ShiftCounterChoice counterChoice;

    ShiftLifecycleService(
        CashShiftStore shifts,
        ShiftExpenses expenses,
        ShiftSettings settings,
        ServiceSessions serviceSessions,
        PlanGuard planGuard,
        ShiftAuthorizationService authorizations,
        ShiftDtoAssembler assembler,
        CounterReconciliations counters,
        ShiftCounterChoice counterChoice
    ) {
        this.counterChoice = counterChoice;
        this.shifts = shifts;
        this.expenses = expenses;
        this.settings = settings;
        this.serviceSessions = serviceSessions;
        this.planGuard = planGuard;
        this.authorizations = authorizations;
        this.assembler = assembler;
        this.counters = counters;
    }

    public CashShiftDto openShift(OpenShiftRequest request) {
        UUID tenantId = Caller.tenantId();
        UUID userId = Caller.userId();
        planGuard.assertCashOperationsAllowed(tenantId);
        if (request.branchId() == null) {
            throw new ValidationException("El branchId es obligatorio para abrir un turno");
        }
        assertMayOpen(tenantId, request.branchId());
        SharingMode sharingMode = settings.oneShiftPerCashier(tenantId, request.branchId())
            ? SharingMode.INDIVIDUAL
            : SharingMode.SHARED;
        assertDrawerIsFree(sharingMode, shifts.listInCourse(tenantId, request.branchId()), userId);

        boolean fullCatalogByDefault = settings.opensFullCatalogByDefault(tenantId, request.branchId());
        CashShift opening =
            CashShift.open(tenantId, request.branchId(), userId, sharingMode, request.initialCash(), Instant.now());
        counterChoice.assign(tenantId, request.branchId(), userId, sharingMode, request.counterId())
            .ifPresent(opening::takeCounter);
        CashShift shift = shifts.save(opening);
        if (counters.shiftOpened(shift)) {
            shift.includeCounter();
            shift = shifts.save(shift);
        }
        UUID sessionId = serviceSessions.attach(shift, request, fullCatalogByDefault).orElse(null);
        if (sessionId != null) {
            shift.attachToServiceSession(sessionId);
            shift = shifts.save(shift);
        }
        return assembler.toDto(shift);
    }

    /** Política de apertura (ADR-0013). */
    private void assertMayOpen(UUID tenantId, UUID branchId) {
        if (settings.onlySupervisorsOpen(tenantId, branchId) && !Caller.supervisesShifts()) {
            throw new UnauthorizedOperationException(
                "Caja Cerrada — Esperando apertura de turno por parte de un supervisor"
            );
        }
    }

    /** Un turno por cajero o uno por sucursal (ADR-0016). Un turno en cierre todavía ocupa la caja. */
    private static void assertDrawerIsFree(SharingMode mode, List<CashShift> inCourse, UUID userId) {
        if (mode == SharingMode.INDIVIDUAL) {
            if (inCourse.stream().anyMatch(shift -> shift.openedBy().equals(userId))) {
                throw new ResourceConflictException("Ya tienes un turno de caja abierto en esta sucursal");
            }
        } else if (!inCourse.isEmpty()) {
            throw new ResourceConflictException("Ya existe un turno de caja abierto en esta sucursal");
        }
    }

    @Transactional(readOnly = true)
    public ShiftCounterOptionsDto counterOptions(UUID branchId) {
        UUID tenantId = Caller.tenantId();
        SharingMode sharingMode = settings.oneShiftPerCashier(tenantId, branchId)
            ? SharingMode.INDIVIDUAL
            : SharingMode.SHARED;
        return counterChoice.options(tenantId, branchId, Caller.userId(), sharingMode);
    }

    public CashShiftDto startClosing(UUID shiftId) {
        return change(shiftId, shift -> {
            authorizations.assertNonePendingInShift(shift.tenantId(), shiftId);
            shift.startClosing(Caller.actor(), Instant.now());
        });
    }

    public CashShiftDto saveCount(UUID shiftId, SaveShiftCountRequest request) {
        return change(shiftId, shift ->
            shift.saveCount(Caller.actor(), request.actualCash(), request.notes(), request.counterNotes()));
    }

    public CashShiftDto cancelClosing(UUID shiftId, String reason) {
        return change(shiftId, shift -> {
            shift.cancelClosing(Caller.actor(), reason, Instant.now());
            counters.discardCount(shift);
        });
    }

    /** Confirma el conteo del cierre o la corrección de un turno devuelto: caja y mostrador a la vez. */
    public CashShiftDto closeShift(UUID shiftId, CloseShiftRequest request) {
        return change(shiftId, shift -> {
            boolean countsCounter = shift.needsCounterCount();
            shift.confirmCount(
                Caller.actor(),
                request.actualCash(),
                request.notes(),
                request.counterNotes(),
                expenses.approvedFromDrawer(shift.tenantId(), shiftId),
                Instant.now()
            );
            // Dentro de la misma transacción: si falta contar algo, tampoco se confirma la caja.
            if (countsCounter) {
                counters.confirmCount(shift);
            }
        });
    }

    public CashShiftDto returnShift(UUID shiftId, String reason) {
        return returnShift(shiftId, reason, null);
    }

    public CashShiftDto returnShift(UUID shiftId, String reason, String kind) {
        ReconciliationKind returned = "COUNTER".equalsIgnoreCase(kind)
            ? ReconciliationKind.COUNTER
            : ReconciliationKind.CASH;
        return change(shiftId, shift -> {
            shift.returnToCashier(Caller.userId(), returned, reason, Instant.now());
            if (returned == ReconciliationKind.COUNTER) {
                counters.returnCount(shift);
            }
        });
    }

    public CashShiftDto consolidateShift(UUID shiftId, String notes) {
        return change(shiftId, shift -> consolidate(shift, Caller.userId(), notes, Instant.now()));
    }

    private void consolidate(CashShift shift, UUID supervisorId, String notes, Instant now) {
        shift.consolidate(supervisorId, notes, counters.differs(shift), now);
        counters.settle(shift, supervisorId);
    }

    /** Consolida de una vez los turnos cuadrados; los demás se revisan uno a uno y se ignoran aquí. */
    public List<CashShiftDto> consolidateBalanced(Collection<UUID> shiftIds) {
        UUID tenantId = Caller.tenantId();
        UUID supervisorId = Caller.userId();
        Instant now = Instant.now();
        // Se bloquean siempre en el mismo orden para que dos consolidaciones no se esperen entre sí.
        return shiftIds.stream()
            .distinct()
            .sorted()
            .flatMap(shiftId -> shifts.lock(tenantId, shiftId).stream())
            .filter(shift -> Caller.mayOperate(shift) && shift.isBalancedInReview(counters.differs(shift)))
            .map(shift -> {
                consolidate(shift, supervisorId, null, now);
                return assembler.toDto(shifts.save(shift));
            })
            .toList();
    }

    public CashShiftDto reopenShift(UUID shiftId, String reason) {
        planGuard.assertCashOperationsAllowed(Caller.tenantId());
        return change(shiftId, shift -> shift.reopenForReview(Caller.userId(), reason, Instant.now()));
    }

    private CashShiftDto change(UUID shiftId, Consumer<CashShift> transition) {
        CashShift shift = shifts.lock(Caller.tenantId(), shiftId)
            .filter(Caller::mayOperate)
            .orElseThrow(() -> new EntityNotFoundException("Turno de caja", shiftId));
        transition.accept(shift);
        return assembler.toDto(shifts.save(shift));
    }
}
