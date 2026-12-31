package com.restaurant.app.modules.finance.internal.application;

import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.common.exception.ResourceConflictException;
import com.restaurant.app.core.common.exception.UnauthorizedOperationException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.modules.finance.api.CashShiftDto;
import com.restaurant.app.modules.finance.api.CloseShiftRequest;
import com.restaurant.app.modules.finance.api.OpenShiftRequest;
import com.restaurant.app.modules.finance.internal.domain.CashShift;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

/** Abrir, cerrar, consolidar y reabrir un turno. */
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

    ShiftLifecycleService(
        CashShiftStore shifts,
        ShiftExpenses expenses,
        ShiftSettings settings,
        ServiceSessions serviceSessions,
        PlanGuard planGuard,
        ShiftAuthorizationService authorizations,
        ShiftDtoAssembler assembler
    ) {
        this.shifts = shifts;
        this.expenses = expenses;
        this.settings = settings;
        this.serviceSessions = serviceSessions;
        this.planGuard = planGuard;
        this.authorizations = authorizations;
        this.assembler = assembler;
    }

    public CashShiftDto openShift(OpenShiftRequest request) {
        UUID tenantId = Caller.tenantId();
        UUID userId = Caller.userId();
        planGuard.assertCashOperationsAllowed(tenantId);
        if (request.branchId() == null) {
            throw new ValidationException("El branchId es obligatorio para abrir un turno");
        }
        assertMayOpen(tenantId, request.branchId());
        assertNoneOpen(tenantId, request.branchId(), userId);

        boolean fullCatalogByDefault = settings.opensFullCatalogByDefault(tenantId, request.branchId());
        CashShift shift = shifts.save(
            CashShift.open(tenantId, request.branchId(), userId, request.initialCash(), Instant.now())
        );
        UUID sessionId = serviceSessions.attach(shift, request, fullCatalogByDefault).orElse(null);
        if (sessionId != null) {
            shift.attachToServiceSession(sessionId);
            shift = shifts.save(shift);
        }
        return assembler.justOpened(shift);
    }

    /** Política de apertura (ADR-0013). */
    private void assertMayOpen(UUID tenantId, UUID branchId) {
        if (settings.onlySupervisorsOpen(tenantId, branchId) && !Caller.supervisesShifts()) {
            throw new UnauthorizedOperationException(
                "Caja Cerrada — Esperando apertura de turno por parte de un supervisor"
            );
        }
    }

    /** Un turno por cajero o uno por sucursal (ADR-0016). */
    private void assertNoneOpen(UUID tenantId, UUID branchId, UUID userId) {
        if (settings.oneShiftPerCashier(tenantId, branchId)) {
            if (shifts.findSingleOpenOf(tenantId, branchId, userId).isPresent()) {
                throw new ResourceConflictException("Ya tienes un turno de caja abierto en esta sucursal");
            }
        } else if (shifts.findSingleOpen(tenantId, branchId).isPresent()) {
            throw new ResourceConflictException("Ya existe un turno de caja abierto en esta sucursal");
        }
    }

    public CashShiftDto closeShift(UUID shiftId, CloseShiftRequest request) {
        UUID tenantId = Caller.tenantId();
        UUID userId = Caller.userId();
        CashShift shift = require(tenantId, shiftId);
        shift.assertCanClose();
        authorizations.assertNonePendingInShift(tenantId, shiftId);

        shift.close(userId, request.actualCash(), expenses.approvedFromDrawer(tenantId, shiftId), Instant.now());
        return assembler.toDto(shifts.save(shift));
    }

    public CashShiftDto consolidateShift(UUID shiftId, String notes) {
        UUID tenantId = Caller.tenantId();
        UUID adminId = Caller.userId();
        CashShift shift = require(tenantId, shiftId);
        shift.consolidate(adminId, notes, Instant.now());
        return assembler.toDto(shifts.save(shift));
    }

    public CashShiftDto reopenShift(UUID shiftId) {
        UUID tenantId = Caller.tenantId();
        planGuard.assertCashOperationsAllowed(tenantId);
        CashShift shift = require(tenantId, shiftId);
        shift.reopenToClosed();
        return assembler.toDto(shifts.save(shift));
    }

    private CashShift require(UUID tenantId, UUID shiftId) {
        return shifts.find(tenantId, shiftId).orElseThrow(() -> new EntityNotFoundException("Turno de caja", shiftId));
    }
}
