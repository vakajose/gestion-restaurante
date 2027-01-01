package com.restaurant.app.modules.finance.internal.domain;

import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.UnauthorizedOperationException;
import com.restaurant.app.core.common.exception.ValidationException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Turno de caja. Ciclo: abierto, en cierre (conteo ciego), en revisión, devuelto y consolidado.
 * Cada transición deja un hecho en su historial.
 */
public final class CashShift {

    /** Estado completo, para guardar el turno y volver a cargarlo. */
    public record Snapshot(
        UUID id,
        UUID tenantId,
        UUID branchId,
        UUID serviceSessionId,
        SharingMode sharingMode,
        UUID openedBy,
        Instant openedAt,
        UUID closedBy,
        Instant closedAt,
        ShiftStatus status,
        BigDecimal initialCash,
        ShiftSales sales,
        BigDecimal cashExpenses,
        BigDecimal cashRefunds,
        CashCount cashCount,
        Reconciliation reconciliation,
        Consolidation consolidation,
        Set<UUID> participants,
        Reconciliation counterReconciliation,
        UUID counterId
    ) {
        public Snapshot {
            participants = Set.copyOf(participants);
        }
    }

    private final UUID id;
    private final UUID tenantId;
    private final UUID branchId;
    private final SharingMode sharingMode;
    private final UUID openedBy;
    private final Instant openedAt;
    private final BigDecimal initialCash;
    private UUID serviceSessionId;
    private UUID closedBy;
    private Instant closedAt;
    private ShiftStatus status;
    private ShiftSales sales;
    private BigDecimal cashExpenses;
    private BigDecimal cashRefunds;
    private CashCount cashCount;
    private Reconciliation reconciliation;
    /** Nulo cuando el turno no cuadra mostrador. */
    private Reconciliation counterReconciliation;
    private Consolidation consolidation;
    /** Mostrador propio; nulo si vende desde el principal. */
    private UUID counterId;
    private final Set<UUID> participants;
    private final List<ShiftEvent> newEvents = new ArrayList<>();

    private CashShift(Snapshot state) {
        this.id = state.id();
        this.tenantId = state.tenantId();
        this.branchId = state.branchId();
        this.serviceSessionId = state.serviceSessionId();
        this.sharingMode = state.sharingMode();
        this.openedBy = state.openedBy();
        this.openedAt = state.openedAt();
        this.closedBy = state.closedBy();
        this.closedAt = state.closedAt();
        this.status = state.status();
        this.initialCash = Money.orZero(state.initialCash());
        this.sales = state.sales();
        this.cashExpenses = Money.orZero(state.cashExpenses());
        this.cashRefunds = Money.orZero(state.cashRefunds());
        this.cashCount = state.cashCount();
        this.reconciliation = state.reconciliation();
        this.counterReconciliation = state.counterReconciliation();
        this.counterId = state.counterId();
        this.consolidation = state.consolidation();
        this.participants = new HashSet<>(state.participants());
    }

    public static CashShift open(
        UUID tenantId, UUID branchId, UUID openedBy, SharingMode sharingMode, BigDecimal initialCash, Instant now
    ) {
        CashShift shift = new CashShift(new Snapshot(
            null, tenantId, branchId, null, sharingMode, openedBy, now, null, null, ShiftStatus.OPEN,
            initialCash == null ? BigDecimal.ZERO : Money.of(initialCash),
            ShiftSales.NONE, BigDecimal.ZERO, BigDecimal.ZERO, CashCount.PENDING, Reconciliation.PENDING,
            Consolidation.NONE, Set.of(), null, null
        ));
        shift.log(ShiftEventType.OPENED, openedBy, null, now);
        return shift;
    }

    public static CashShift restore(Snapshot state) {
        return new CashShift(state);
    }

    public Snapshot snapshot() {
        return new Snapshot(
            id, tenantId, branchId, serviceSessionId, sharingMode, openedBy, openedAt, closedBy, closedAt, status,
            initialCash, sales, cashExpenses, cashRefunds, cashCount, reconciliation, consolidation, participants,
            counterReconciliation, counterId
        );
    }

    /** Se fija al abrir y no cambia. */
    public void takeCounter(UUID counterId) {
        this.counterId = counterId;
    }

    public UUID counterId() {
        return counterId;
    }

    public void attachToServiceSession(UUID sessionId) {
        this.serviceSessionId = sessionId;
    }

    /** El turno cuadra además el mostrador desde el que vende. */
    public void includeCounter() {
        counterReconciliation = Reconciliation.PENDING;
    }

    /** Falta confirmar el conteo del mostrador: al cerrar, o al corregirlo si se devolvió. */
    public boolean needsCounterCount() {
        if (counterReconciliation == null) {
            return false;
        }
        return status == ShiftStatus.CLOSING
            || status == ShiftStatus.RETURNED && counterReconciliation.status() == ReconciliationStatus.RETURNED;
    }

    /** Venta en vivo: el turno debe estar abierto y, si es propio, ser del vendedor. */
    public boolean acceptsSalesFrom(UUID userId) {
        return isOpen() && belongsTo(userId);
    }

    /**
     * Suma una venta. Si llega después del cierre (venta sin conexión), recalcula el cuadre en revisión;
     * un turno consolidado no cambia y la venta queda como incidencia.
     */
    public void recordSale(UUID sellerId, String paymentMethod, BigDecimal amount, Instant now) {
        if (isCounted()) {
            log(ShiftEventType.LATE_SALE, sellerId, "Venta de Bs. " + Money.of(amount) + " (" + paymentMethod + ")", now);
        }
        if (status == ShiftStatus.CONSOLIDATED) {
            return;
        }
        if (sellerId != null) {
            participants.add(sellerId);
        }
        sales = sales.plus(paymentMethod, amount);
        if (isCounted()) {
            cashCount = CashCount.of(expectedCash(cashExpenses), cashCount.actual());
        }
    }

    public void recordRefund(BigDecimal amount) {
        assertAcceptsMovements();
        cashRefunds = Money.of(cashRefunds.add(amount));
    }

    public BigDecimal expectedCash(BigDecimal approvedDrawerExpenses) {
        return Money.of(initialCash.add(sales.cash()).subtract(approvedDrawerExpenses).subtract(cashRefunds));
    }

    public void assertAcceptsMovements() {
        if (status == ShiftStatus.CLOSING) {
            throw new BusinessRuleException("El turno está en cierre: no admite movimientos hasta terminarlo o cancelarlo");
        }
    }

    /** Pausa ventas y movimientos hasta confirmar el conteo o cancelar. */
    public void startClosing(ShiftActor actor, Instant now) {
        requireStatus(ShiftStatus.OPEN, "Solo se puede cerrar un turno abierto");
        assertMayClose(actor);
        status = ShiftStatus.CLOSING;
        closedBy = actor.userId();
        log(ShiftEventType.CLOSING_STARTED, actor.userId(), null, now);
    }

    /** Guarda el avance del conteo para retomarlo después. */
    public void saveCount(ShiftActor actor, BigDecimal countedCash, String notes) {
        saveCount(actor, countedCash, notes, null);
    }

    public void saveCount(ShiftActor actor, BigDecimal countedCash, String notes, String counterNotes) {
        requireStatus(ShiftStatus.CLOSING, "El turno no está en cierre");
        assertMayClose(actor);
        cashCount = CashCount.draft(countedCash);
        reconciliation = Reconciliation.draft(notes);
        if (counterReconciliation != null) {
            counterReconciliation = Reconciliation.draft(counterNotes);
        }
    }

    /** Cancela quien inició el cierre; un supervisor puede liberar el de otra persona, con motivo. */
    public void cancelClosing(ShiftActor actor, String reason, Instant now) {
        requireStatus(ShiftStatus.CLOSING, "El turno no está en cierre");
        String recordedReason = Text.trimToNull(reason);
        if (!actor.userId().equals(closedBy)) {
            if (!actor.supervisor()) {
                throw new UnauthorizedOperationException("Solo quien inició el cierre o un supervisor puede cancelarlo");
            }
            recordedReason = Text.require(reason, "Indica el motivo para liberar el cierre de otra persona");
        }
        status = ShiftStatus.OPEN;
        closedBy = null;
        cashCount = CashCount.PENDING;
        reconciliation = Reconciliation.PENDING;
        if (counterReconciliation != null) {
            counterReconciliation = Reconciliation.PENDING;
        }
        log(ShiftEventType.CLOSING_CANCELLED, actor.userId(), recordedReason, now);
    }

    public void confirmCount(
        ShiftActor actor, BigDecimal countedCash, String notes, BigDecimal approvedDrawerExpenses, Instant now
    ) {
        confirmCount(actor, countedCash, notes, null, approvedDrawerExpenses, now);
    }

    /**
     * Confirma el conteo del cierre o la corrección de un turno devuelto. Al corregir, el cuadre que no se
     * devolvió queda como estaba.
     */
    public void confirmCount(
        ShiftActor actor,
        BigDecimal countedCash,
        String notes,
        String counterNotes,
        BigDecimal approvedDrawerExpenses,
        Instant now
    ) {
        boolean closing = status == ShiftStatus.CLOSING;
        if (closing) {
            assertMayClose(actor);
        } else {
            requireStatus(ShiftStatus.RETURNED, "Inicia el cierre del turno antes de confirmar el conteo");
            assertMayCorrect(actor);
        }
        boolean confirmsCash = closing || reconciliation.status() == ReconciliationStatus.RETURNED;
        boolean confirmsCounter = needsCounterCount();
        if (confirmsCash && (countedCash == null || countedCash.signum() < 0)) {
            throw new ValidationException("Ingresa el efectivo contado");
        }
        String confirmedCounterNotes = confirmsCounter && !closing
            ? Text.require(counterNotes, "Explica la corrección del conteo del mostrador")
            : counterNotes;
        if (closedAt == null) {
            closedBy = actor.userId();
            closedAt = now;
        }
        if (confirmsCash) {
            cashExpenses = Money.of(approvedDrawerExpenses);
            cashCount = CashCount.of(expectedCash(cashExpenses), countedCash);
            reconciliation = Reconciliation.confirmed(notes);
        }
        if (confirmsCounter) {
            counterReconciliation = Reconciliation.confirmed(confirmedCounterNotes);
        }
        status = ShiftStatus.IN_REVIEW;
        log(ShiftEventType.COUNT_CONFIRMED, actor.userId(),
            confirmsCash ? reconciliation.cashierNotes() : counterReconciliation.cashierNotes(), now);
    }

    public void returnToCashier(UUID supervisorId, String reason, Instant now) {
        returnToCashier(supervisorId, ReconciliationKind.CASH, reason, now);
    }

    /** Cada cuadre se devuelve por separado; el segundo puede devolverse mientras el primero espera. */
    public void returnToCashier(UUID supervisorId, ReconciliationKind kind, String reason, Instant now) {
        if (status != ShiftStatus.IN_REVIEW && status != ShiftStatus.RETURNED) {
            throw new BusinessRuleException("Solo se puede devolver un turno en revisión");
        }
        Reconciliation returned = kind == ReconciliationKind.COUNTER ? counterReconciliation : reconciliation;
        if (returned == null) {
            throw new BusinessRuleException("Este turno no tiene cuadre de mostrador");
        }
        if (returned.status() == ReconciliationStatus.RETURNED) {
            throw new BusinessRuleException("Ese cuadre ya se devolvió");
        }
        String requiredReason = Text.require(reason, "Indica el motivo de la devolución");
        if (kind == ReconciliationKind.COUNTER) {
            counterReconciliation = returned.returned(requiredReason);
        } else {
            reconciliation = returned.returned(requiredReason);
        }
        status = ShiftStatus.RETURNED;
        log(ShiftEventType.RETURNED, supervisorId, requiredReason, now);
    }

    public void consolidate(UUID supervisorId, String notes, Instant now) {
        consolidate(supervisorId, notes, false, now);
    }

    public void consolidate(UUID supervisorId, String notes, boolean counterDiffers, Instant now) {
        requireStatus(ShiftStatus.IN_REVIEW, "Solo se puede consolidar un turno en revisión");
        String recordedNotes = cashCount.difference().signum() == 0 && !counterDiffers
            ? Text.trimToNull(notes)
            : Text.require(notes, "El turno tiene diferencia: agrega una nota para consolidarlo");
        status = ShiftStatus.CONSOLIDATED;
        consolidation = new Consolidation(supervisorId, now, recordedNotes);
        log(ShiftEventType.CONSOLIDATED, supervisorId, recordedNotes, now);
    }

    /** En revisión y sin diferencia: se puede consolidar sin revisarlo uno a uno. */
    public boolean isBalancedInReview() {
        return isBalancedInReview(false);
    }

    public boolean isBalancedInReview(boolean counterDiffers) {
        return status == ShiftStatus.IN_REVIEW && cashCount.difference().signum() == 0 && !counterDiffers;
    }

    /** Conserva la nota de la consolidación anulada. */
    public void reopenForReview(UUID supervisorId, String reason, Instant now) {
        requireStatus(ShiftStatus.CONSOLIDATED, "Solo se puede reabrir un turno consolidado");
        String requiredReason = Text.require(reason, "Indica el motivo para reabrir el turno");
        status = ShiftStatus.IN_REVIEW;
        consolidation = new Consolidation(null, null, consolidation.notes());
        log(ShiftEventType.REOPENED, supervisorId, requiredReason, now);
    }

    private void requireStatus(ShiftStatus required, String message) {
        if (status != required) {
            throw new BusinessRuleException(message);
        }
    }

    private void assertMayClose(ShiftActor actor) {
        if (!belongsTo(actor.userId()) && !actor.supervisor()) {
            throw new UnauthorizedOperationException("Solo el dueño del turno o un supervisor puede cerrarlo");
        }
    }

    private void assertMayCorrect(ShiftActor actor) {
        if (!wasOperatedBy(actor.userId()) && !actor.supervisor()) {
            throw new UnauthorizedOperationException("Solo quien operó el turno o un supervisor puede corregirlo");
        }
    }

    private boolean belongsTo(UUID userId) {
        return sharingMode == SharingMode.SHARED || openedBy.equals(userId);
    }

    private void log(ShiftEventType type, UUID actorId, String reason, Instant now) {
        newEvents.add(new ShiftEvent(type, actorId, reason, now));
    }

    /** Hechos ocurridos desde que se cargó el turno, pendientes de guardar. */
    public List<ShiftEvent> newEvents() {
        return List.copyOf(newEvents);
    }

    public boolean isOpen() {
        return status == ShiftStatus.OPEN;
    }

    /** Lo esperado y la diferencia existen solo después de confirmar el conteo. */
    public boolean isCounted() {
        return !status.occupiesDrawer();
    }

    public boolean wasOperatedBy(UUID userId) {
        return openedBy.equals(userId) || userId.equals(closedBy) || participants.contains(userId);
    }

    public UUID id() {
        return id;
    }

    public UUID tenantId() {
        return tenantId;
    }

    public UUID branchId() {
        return branchId;
    }

    public UUID serviceSessionId() {
        return serviceSessionId;
    }

    public SharingMode sharingMode() {
        return sharingMode;
    }

    public UUID openedBy() {
        return openedBy;
    }

    public Instant openedAt() {
        return openedAt;
    }

    public UUID closedBy() {
        return closedBy;
    }

    public Instant closedAt() {
        return closedAt;
    }

    public ShiftStatus status() {
        return status;
    }

    public BigDecimal initialCash() {
        return initialCash;
    }

    public ShiftSales sales() {
        return sales;
    }

    public BigDecimal cashExpenses() {
        return cashExpenses;
    }

    public BigDecimal cashRefunds() {
        return cashRefunds;
    }

    public CashCount cashCount() {
        return cashCount;
    }

    public Reconciliation reconciliation() {
        return reconciliation;
    }

    public Reconciliation counterReconciliation() {
        return counterReconciliation;
    }

    public Consolidation consolidation() {
        return consolidation;
    }
}
