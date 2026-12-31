package com.restaurant.app.modules.finance.internal.application;

import com.restaurant.app.core.common.exception.ShiftRequiredException;
import com.restaurant.app.modules.finance.api.RegisterRefundCommand;
import com.restaurant.app.modules.finance.internal.domain.CashShift;
import com.restaurant.app.modules.finance.internal.domain.Refund;
import com.restaurant.app.modules.finance.internal.domain.RefundMethod;
import com.restaurant.app.modules.finance.internal.domain.RefundSource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/** Registra cada devolución en el turno abierto de quien la ejecuta (§3.2 P5 y §3.3). */
@Service
@Transactional
public class RefundService {

    private final RefundStore refunds;
    private final CashShiftStore shifts;
    private final ShiftsInCourse shiftsInCourse;

    RefundService(RefundStore refunds, CashShiftStore shifts, ShiftsInCourse shiftsInCourse) {
        this.refunds = refunds;
        this.shifts = shifts;
        this.shiftsInCourse = shiftsInCourse;
    }

    public void register(RegisterRefundCommand command) {
        if (command.amount() == null || command.amount().signum() <= 0) {
            return;
        }
        RefundMethod method = RefundMethod.parse(command.method());
        RefundSource source = RefundSource.of(method, command.source());
        CashShift shift = openShiftOf(command);

        Refund refund = new Refund(
            null, command.tenantId(), command.branchId(), command.orderId(), command.ticketNumber(), shift.id(),
            command.saleShiftId(), method, source, command.amount(), command.reason(), command.authorizationId(),
            command.requestedBy(), command.authorizedBy(), Instant.now()
        );
        if (refund.leavesTheDrawer()) {
            shift.recordRefund(refund.amount());
            shifts.save(shift);
        }
        refunds.save(refund);
    }

    private CashShift openShiftOf(RegisterRefundCommand command) {
        CashShift shift = shiftsInCourse.of(command.tenantId(), command.branchId(), command.requestedBy())
            .flatMap(found -> shifts.lock(command.tenantId(), found.id()))
            .orElseThrow(() -> new ShiftRequiredException("Abre un turno de caja para registrar la devolución."));
        shift.assertAcceptsMovements();
        return shift;
    }
}
