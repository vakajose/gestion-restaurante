package com.restaurant.app.modules.finance.api;

import java.util.Optional;
import java.util.UUID;

public interface FinancePublicApi {

    /**
     * Abre un nuevo turno de caja en la sucursal (ADR-0013 / PB-034).
     */
    CashShiftDto openShift(OpenShiftRequest request);

    /**
     * Retorna el turno abierto que le corresponde al usuario autenticado: el propio o el común de la sucursal.
     */
    Optional<CashShiftDto> findActiveShift(UUID tenantId, UUID branchId);

    /**
     * Retorna el turno de caja abierto específicamente para un usuario en una sucursal.
     */
    Optional<CashShiftDto> findActiveShiftForUser(UUID tenantId, UUID branchId, UUID userId);

    /**
     * Lista todos los turnos abiertos concurrentes en una sucursal.
     */
    java.util.List<CashShiftDto> listActiveShifts(UUID tenantId, UUID branchId);

    /**
     * Indica si existe un turno de caja abierto en la sucursal.
     */
    boolean hasActiveShift(UUID tenantId, UUID branchId);

    /**
     * Turno al que pertenece una venta, bloqueado hasta terminar la transacción.
     * Una venta en vivo exige un turno abierto; una venta sin conexión ({@code late}) conserva su turno original.
     */
    Optional<CashShiftDto> findShiftForSale(UUID tenantId, UUID branchId, UUID requestedShiftId, boolean late);

    /**
     * Registra las ventas del cobro de una comanda en el turno de caja activo.
     */
    void recordSale(UUID tenantId, UUID branchId, UUID cashShiftId, String paymentMethod, java.math.BigDecimal amount);

    /**
     * Registra la devolución de una venta anulada en el turno abierto de quien la ejecuta. Solo el efectivo
     * resta de la caja (§3.3).
     */
    void registerRefund(RegisterRefundCommand command);

    /**
     * PIN de quien puede autorizar una anulación: debe supervisar turnos.
     */
    ValidatePinResponse validateShiftSupervisorPin(UUID tenantId, UUID branchId, String pin);

    /**
     * Quien ejecuta, si su autorización es automática.
     */
    Optional<UUID> selfAuthorizer(UUID tenantId, UUID branchId);

    /**
     * Valida el PIN numérico de un supervisor para operaciones in-situ.
     */
    ValidatePinResponse validateSupervisorPin(UUID tenantId, UUID branchId, String pin);

    /**
     * Crea una solicitud de autorización de turno (Cancelación o Gasto).
     */
    ShiftAuthorizationDto createAuthorizationRequest(UUID tenantId, UUID userId, CreateShiftAuthorizationRequest request);

    /**
     * Aprueba una autorización de turno.
     */
    default ShiftAuthorizationDto approveAuthorization(UUID tenantId, UUID supervisorId, UUID authorizationId, String notes, String decisionChannel) {
        return approveAuthorization(tenantId, supervisorId, authorizationId, notes, decisionChannel, null);
    }

    /**
     * Aprueba indicando de dónde sale el dinero de una devolución digital.
     */
    ShiftAuthorizationDto approveAuthorization(UUID tenantId, UUID supervisorId, UUID authorizationId, String notes, String decisionChannel, String refundSource);

    /**
     * Aprueba in-situ una autorización pendiente con el PIN de un supervisor de la sucursal.
     */
    default ShiftAuthorizationDto approveAuthorizationWithPin(UUID tenantId, UUID authorizationId, String pin, String notes) {
        return approveAuthorizationWithPin(tenantId, authorizationId, pin, notes, null);
    }

    ShiftAuthorizationDto approveAuthorizationWithPin(UUID tenantId, UUID authorizationId, String pin, String notes, String refundSource);

    /**
     * Obtiene una autorización de turno por ID.
     */
    Optional<ShiftAuthorizationDto> getAuthorization(UUID tenantId, UUID authorizationId);
}
