package com.restaurant.app.modules.finance.internal.application;

import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.modules.finance.api.ShiftAuthorizationDto;
import com.restaurant.app.modules.finance.api.ShiftCounterAccess;
import com.restaurant.app.modules.finance.api.ShiftForCounterDto;
import com.restaurant.app.modules.finance.internal.domain.CashShift;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
class ShiftCounterAccessService implements ShiftCounterAccess {

    private final CashShiftStore shifts;

    private final ShiftAuthorizationService authorizations;

    ShiftCounterAccessService(CashShiftStore shifts, ShiftAuthorizationService authorizations) {
        this.shifts = shifts;
        this.authorizations = authorizations;
    }

    @Override
    public List<ShiftAuthorizationDto> requestsOf(UUID shiftId, String requestType) {
        accessTo(shiftId);
        return authorizations.listOfShift(Caller.tenantId(), shiftId, requestType);
    }

    @Override
    public ShiftForCounterDto accessTo(UUID shiftId) {
        CashShift shift = shifts.find(Caller.tenantId(), shiftId)
            .filter(Caller::canSee)
            .orElseThrow(() -> new EntityNotFoundException("Turno de caja", shiftId));
        return new ShiftForCounterDto(
            shift.id(),
            shift.branchId(),
            shift.status().name(),
            shift.counterReconciliation() == null ? null : shift.counterReconciliation().status().name(),
            Caller.mayOperate(shift));
    }
}
