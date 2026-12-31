package com.restaurant.app.modules.finance.internal.application;

import com.restaurant.app.core.common.exception.ShiftRequiredException;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.finance.api.CashShiftDto;
import com.restaurant.app.modules.finance.internal.domain.CashShift;
import com.restaurant.app.modules.finance.internal.domain.ShiftStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Ventas y devoluciones que se acumulan en el turno. */
@Service
@Transactional
public class ShiftMovementService {

    private final CashShiftStore shifts;
    private final ShiftsInCourse shiftsInCourse;
    private final ShiftDtoAssembler assembler;

    ShiftMovementService(CashShiftStore shifts, ShiftsInCourse shiftsInCourse, ShiftDtoAssembler assembler) {
        this.shifts = shifts;
        this.shiftsInCourse = shiftsInCourse;
        this.assembler = assembler;
    }

    /**
     * Turno al que pertenece una venta, bloqueado hasta terminar la transacción para que no se cierre a mitad.
     * Una venta en vivo exige un turno abierto; una venta sin conexión conserva su turno original.
     */
    public Optional<CashShiftDto> shiftForSale(UUID tenantId, UUID branchId, UUID requestedShiftId, boolean late) {
        UUID sellerId = TenantContextHolder.getUserId();
        Optional<CashShift> requested = requestedShiftId == null
            ? Optional.empty()
            : shifts.lock(tenantId, requestedShiftId).filter(shift -> shift.branchId().equals(branchId));
        if (late && requested.isPresent()) {
            return requested.map(assembler::toDto);
        }
        Optional<CashShift> shift = requested.or(() -> shiftsInCourse.of(tenantId, branchId, sellerId)
            .flatMap(found -> shifts.lock(tenantId, found.id())));
        shift.ifPresent(found -> assertAcceptsSale(found, sellerId));
        return shift.map(assembler::toDto);
    }

    private static void assertAcceptsSale(CashShift shift, UUID sellerId) {
        if (shift.acceptsSalesFrom(sellerId)) {
            return;
        }
        if (shift.status() == ShiftStatus.CLOSING) {
            throw new ShiftRequiredException("El turno está en cierre: las ventas están pausadas hasta terminarlo o cancelarlo.");
        }
        throw new ShiftRequiredException(shift.isOpen()
            ? "Este turno pertenece a otro cajero. Abre tu propio turno para vender."
            : "El turno de esta venta ya se cerró. Actualiza la pantalla para continuar.");
    }

    public void recordSale(UUID tenantId, UUID branchId, UUID cashShiftId, String paymentMethod, BigDecimal amount) {
        if (isPositive(amount)) {
            UUID sellerId = TenantContextHolder.getUserId();
            lockShift(tenantId, branchId, cashShiftId).ifPresent(shift -> {
                shift.recordSale(sellerId, paymentMethod, amount, Instant.now());
                shifts.save(shift);
            });
        }
    }

    public void recordRefund(UUID tenantId, UUID branchId, UUID cashShiftId, BigDecimal amount) {
        if (isPositive(amount)) {
            lockShift(tenantId, branchId, cashShiftId).ifPresent(shift -> {
                shift.recordRefund(amount);
                shifts.save(shift);
            });
        }
    }

    private static boolean isPositive(BigDecimal amount) {
        return amount != null && amount.signum() > 0;
    }

    private Optional<CashShift> lockShift(UUID tenantId, UUID branchId, UUID cashShiftId) {
        UUID shiftId = cashShiftId != null
            ? cashShiftId
            : shiftsInCourse.openFor(tenantId, branchId, TenantContextHolder.getUserId()).map(CashShift::id).orElse(null);
        return shiftId == null ? Optional.empty() : shifts.lock(tenantId, shiftId);
    }
}
