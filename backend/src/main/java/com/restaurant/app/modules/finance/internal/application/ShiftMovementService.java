package com.restaurant.app.modules.finance.internal.application;

import com.restaurant.app.modules.finance.internal.domain.CashShift;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

/** Ventas y devoluciones que se acumulan en el turno. */
@Service
@Transactional
public class ShiftMovementService {

    private final CashShiftStore shifts;

    ShiftMovementService(CashShiftStore shifts) {
        this.shifts = shifts;
    }

    public void recordSale(UUID tenantId, UUID branchId, UUID cashShiftId, String paymentMethod, BigDecimal amount) {
        if (isPositive(amount)) {
            findShift(tenantId, branchId, cashShiftId).filter(CashShift::isOpen).ifPresent(shift -> {
                shift.recordSale(paymentMethod, amount);
                shifts.save(shift);
            });
        }
    }

    public void recordRefund(UUID tenantId, UUID branchId, UUID cashShiftId, BigDecimal amount) {
        if (isPositive(amount)) {
            findShift(tenantId, branchId, cashShiftId).ifPresent(shift -> {
                shift.recordRefund(amount);
                shifts.save(shift);
            });
        }
    }

    private static boolean isPositive(BigDecimal amount) {
        return amount != null && amount.signum() > 0;
    }

    private Optional<CashShift> findShift(UUID tenantId, UUID branchId, UUID cashShiftId) {
        return cashShiftId != null
            ? shifts.find(tenantId, cashShiftId)
            : shifts.findSingleOpen(tenantId, branchId);
    }
}
