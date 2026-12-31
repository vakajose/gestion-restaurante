package com.restaurant.app.modules.finance.internal.domain;

import com.restaurant.app.core.common.exception.BusinessRuleException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Turno de caja: abre, acumula ventas y devoluciones, se cierra con arqueo y se consolida. */
public final class CashShift {

    /** Estado completo, para guardar el turno y volver a cargarlo. */
    public record Snapshot(
        UUID id,
        UUID tenantId,
        UUID branchId,
        UUID serviceSessionId,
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
        Consolidation consolidation
    ) {}

    private final UUID id;
    private final UUID tenantId;
    private final UUID branchId;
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
    private Consolidation consolidation;

    private CashShift(Snapshot state) {
        this.id = state.id();
        this.tenantId = state.tenantId();
        this.branchId = state.branchId();
        this.serviceSessionId = state.serviceSessionId();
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
        this.consolidation = state.consolidation();
    }

    public static CashShift open(UUID tenantId, UUID branchId, UUID openedBy, BigDecimal initialCash, Instant now) {
        return new CashShift(new Snapshot(
            null, tenantId, branchId, null, openedBy, now, null, null, ShiftStatus.OPEN,
            initialCash == null ? BigDecimal.ZERO : Money.of(initialCash),
            ShiftSales.NONE, BigDecimal.ZERO, BigDecimal.ZERO, CashCount.PENDING, Consolidation.NONE
        ));
    }

    public static CashShift restore(Snapshot state) {
        return new CashShift(state);
    }

    public Snapshot snapshot() {
        return new Snapshot(
            id, tenantId, branchId, serviceSessionId, openedBy, openedAt, closedBy, closedAt, status,
            initialCash, sales, cashExpenses, cashRefunds, cashCount, consolidation
        );
    }

    public void attachToServiceSession(UUID sessionId) {
        this.serviceSessionId = sessionId;
    }

    /** Una venta tardía sobre un turno ya cerrado no altera su arqueo. */
    public void recordSale(String paymentMethod, BigDecimal amount) {
        if (isOpen()) {
            sales = sales.plus(paymentMethod, amount);
        }
    }

    public void recordRefund(BigDecimal amount) {
        cashRefunds = Money.of(cashRefunds.add(amount));
    }

    public BigDecimal expectedCash(BigDecimal approvedDrawerExpenses) {
        return Money.of(initialCash.add(sales.cash()).subtract(approvedDrawerExpenses).subtract(cashRefunds));
    }

    public void assertCanClose() {
        if (!isOpen()) {
            throw new BusinessRuleException("El turno de caja ya se encuentra cerrado");
        }
    }

    public void close(UUID userId, BigDecimal countedCash, BigDecimal approvedDrawerExpenses, Instant now) {
        assertCanClose();
        cashExpenses = Money.of(approvedDrawerExpenses);
        cashCount = CashCount.of(expectedCash(cashExpenses), countedCash);
        status = ShiftStatus.CLOSED;
        closedBy = userId;
        closedAt = now;
    }

    public void consolidate(UUID adminId, String notes, Instant now) {
        if (status != ShiftStatus.CLOSED) {
            throw new BusinessRuleException("Solo se pueden consolidar turnos en estado CERRADO");
        }
        status = ShiftStatus.CONSOLIDATED;
        consolidation = new Consolidation(adminId, now, notes);
    }

    /** Conserva la nota de la consolidación anulada. */
    public void reopenToClosed() {
        if (status != ShiftStatus.CONSOLIDATED) {
            throw new BusinessRuleException("Solo se pueden reabrir turnos en estado CONSOLIDADO");
        }
        status = ShiftStatus.CLOSED;
        consolidation = new Consolidation(null, null, consolidation.notes());
    }

    public boolean isOpen() {
        return status == ShiftStatus.OPEN;
    }

    public boolean wasOperatedBy(UUID userId) {
        return userId.equals(openedBy) || userId.equals(closedBy);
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

    public Consolidation consolidation() {
        return consolidation;
    }
}
