package com.restaurant.app.modules.finance.internal.application;

import com.restaurant.app.core.common.exception.UnauthorizedOperationException;
import com.restaurant.app.core.security.SystemPermissions;
import com.restaurant.app.core.security.TenantContext;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.finance.internal.domain.CashShift;
import com.restaurant.app.modules.finance.internal.domain.ShiftActor;

import java.util.UUID;

/** Quién ejecuta el caso de uso y qué puede ver. */
final class Caller {

    private Caller() {}

    static UUID tenantId() {
        UUID tenantId = TenantContextHolder.getTenantId();
        if (tenantId == null) {
            throw new UnauthorizedOperationException("Contexto de tenant requerido para esta operación");
        }
        return tenantId;
    }

    static UUID userId() {
        UUID userId = TenantContextHolder.getUserId();
        if (userId == null) {
            throw new UnauthorizedOperationException("Contexto de usuario requerido para operar la caja");
        }
        return userId;
    }

    static boolean isAdmin() {
        return TenantContextHolder.getContext().map(Caller::isAdmin).orElse(false);
    }

    private static boolean isAdmin(TenantContext context) {
        return "ADMIN_TENANT".equalsIgnoreCase(context.role()) || "SUPERADMIN".equalsIgnoreCase(context.role());
    }

    static boolean supervisesShifts() {
        return TenantContextHolder.getContext()
            .map(context -> isAdmin(context) || context.hasPermission(SystemPermissions.FINANCE_SHIFTS_SUPERVISOR))
            .orElse(false);
    }

    static ShiftActor actor() {
        return new ShiftActor(userId(), supervisesShifts());
    }

    /** Sin permiso de supervisión, solo se operan turnos de la propia sucursal. */
    static boolean mayOperate(CashShift shift) {
        UUID ownBranchId = TenantContextHolder.getBranchId();
        return supervisesShifts() || ownBranchId == null || ownBranchId.equals(shift.branchId());
    }

    /** Un administrador elige la sucursal; los demás consultan siempre la suya. */
    static UUID branchToQuery(UUID requestedBranchId) {
        UUID ownBranchId = TenantContextHolder.getBranchId();
        return isAdmin() || ownBranchId == null ? requestedBranchId : ownBranchId;
    }

    /** Sin permiso de supervisión ni de reportes, un usuario solo consulta sus propios turnos. */
    static boolean seesOnlyOwnShifts() {
        return TenantContextHolder.getContext()
            .map(context -> !context.hasPermission(SystemPermissions.FINANCE_SHIFTS_SUPERVISOR)
                && !context.hasPermission(SystemPermissions.FINANCE_REPORTS))
            .orElse(false);
    }

    /** Un turno en curso es visible para toda la sucursal: varios cajeros pueden operarlo. */
    static boolean canSee(CashShift shift) {
        return !seesOnlyOwnShifts() || !shift.isCounted() || shift.wasOperatedBy(userId());
    }
}
