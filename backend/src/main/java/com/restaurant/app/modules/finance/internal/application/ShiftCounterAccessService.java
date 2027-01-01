package com.restaurant.app.modules.finance.internal.application;

import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.modules.finance.api.ShiftAuthorizationDto;
import com.restaurant.app.modules.finance.api.ShiftCounterAccess;
import com.restaurant.app.modules.finance.api.SellingCounters;
import com.restaurant.app.modules.finance.api.ShiftForCounterDto;
import com.restaurant.app.modules.finance.internal.domain.CashShift;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
class ShiftCounterAccessService implements ShiftCounterAccess, SellingCounters {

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
    public Optional<UUID> ofShift(UUID tenantId, UUID shiftId) {
        return shifts.find(tenantId, shiftId).map(CashShift::counterId);
    }

    @Override
    public Optional<UUID> ofSeller(UUID tenantId, UUID branchId, UUID userId) {
        return shifts.listInCourse(tenantId, branchId).stream()
            .filter(shift -> shift.openedBy().equals(userId) && shift.counterId() != null)
            .map(CashShift::counterId)
            .findFirst();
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
            Caller.mayOperate(shift),
            shift.counterId());
    }
}
