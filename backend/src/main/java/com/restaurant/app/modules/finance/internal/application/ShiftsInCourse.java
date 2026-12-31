package com.restaurant.app.modules.finance.internal.application;

import com.restaurant.app.modules.finance.internal.domain.CashShift;
import com.restaurant.app.modules.finance.internal.domain.SharingMode;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Turno en curso (abierto o en cierre) que le corresponde a una persona: el propio o el común de la sucursal. */
@Component
public class ShiftsInCourse {

    private final CashShiftStore shifts;

    ShiftsInCourse(CashShiftStore shifts) {
        this.shifts = shifts;
    }

    public Optional<CashShift> of(UUID tenantId, UUID branchId, UUID userId) {
        List<CashShift> inCourse = shifts.listInCourse(tenantId, branchId);
        return inCourse.stream()
            .filter(shift -> shift.openedBy().equals(userId))
            .findFirst()
            .or(() -> inCourse.stream().filter(shift -> shift.sharingMode() == SharingMode.SHARED).findFirst());
    }

    public Optional<CashShift> openFor(UUID tenantId, UUID branchId, UUID userId) {
        return of(tenantId, branchId, userId).filter(CashShift::isOpen);
    }
}
