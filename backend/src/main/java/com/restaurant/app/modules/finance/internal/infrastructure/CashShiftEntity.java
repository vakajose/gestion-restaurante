package com.restaurant.app.modules.finance.internal.infrastructure;

import com.restaurant.app.modules.finance.internal.domain.CashCount;
import com.restaurant.app.modules.finance.internal.domain.CashShift;
import com.restaurant.app.modules.finance.internal.domain.Consolidation;
import com.restaurant.app.modules.finance.internal.domain.ShiftSales;
import com.restaurant.app.modules.finance.internal.domain.ShiftStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "cash_shifts")
class CashShiftEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "branch_id", nullable = false)
    private UUID branchId;

    @Column(name = "opened_by", nullable = false)
    private UUID openedBy;

    @Column(name = "closed_by")
    private UUID closedBy;

    @CreationTimestamp
    @Column(name = "opened_at", nullable = false, updatable = false)
    private Instant openedAt;

    @Column(name = "closed_at")
    private Instant closedAt;

    @Column(name = "initial_cash", nullable = false, precision = 12, scale = 2)
    private BigDecimal initialCash = BigDecimal.ZERO;

    @Column(name = "total_cash_sales", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalCashSales = BigDecimal.ZERO;

    @Column(name = "total_card_sales", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalCardSales = BigDecimal.ZERO;

    @Column(name = "total_other_sales", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalOtherSales = BigDecimal.ZERO;

    @Column(name = "total_cash_expenses", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalCashExpenses = BigDecimal.ZERO;

    @Column(name = "total_cash_refunds", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalCashRefunds = BigDecimal.ZERO;

    @Column(name = "expected_cash", precision = 12, scale = 2)
    private BigDecimal expectedCash;

    @Column(name = "actual_cash", precision = 12, scale = 2)
    private BigDecimal actualCash;

    @Column(name = "difference", precision = 12, scale = 2)
    private BigDecimal difference;

    @Column(name = "status", nullable = false, length = 15)
    private String status = "OPEN";

    @Column(name = "consolidated_by")
    private UUID consolidatedBy;

    @Column(name = "consolidated_at")
    private Instant consolidatedAt;

    @Column(name = "consolidation_notes")
    private String consolidationNotes;

    @Column(name = "service_session_id")
    private UUID serviceSessionId;

    CashShiftEntity() {
    }

    void copyFrom(CashShift.Snapshot state) {
        tenantId = state.tenantId();
        branchId = state.branchId();
        serviceSessionId = state.serviceSessionId();
        openedBy = state.openedBy();
        openedAt = state.openedAt();
        closedBy = state.closedBy();
        closedAt = state.closedAt();
        status = state.status().name();
        initialCash = state.initialCash();
        totalCashSales = state.sales().cash();
        totalCardSales = state.sales().card();
        totalOtherSales = state.sales().other();
        totalCashExpenses = state.cashExpenses();
        totalCashRefunds = state.cashRefunds();
        expectedCash = state.cashCount().expected();
        actualCash = state.cashCount().actual();
        difference = state.cashCount().difference();
        consolidatedBy = state.consolidation().by();
        consolidatedAt = state.consolidation().at();
        consolidationNotes = state.consolidation().notes();
    }

    CashShift toDomain() {
        return CashShift.restore(new CashShift.Snapshot(
            id,
            tenantId,
            branchId,
            serviceSessionId,
            openedBy,
            openedAt,
            closedBy,
            closedAt,
            ShiftStatus.valueOf(status),
            initialCash,
            new ShiftSales(totalCashSales, totalCardSales, totalOtherSales),
            totalCashExpenses,
            totalCashRefunds,
            new CashCount(expectedCash, actualCash, difference),
            new Consolidation(consolidatedBy, consolidatedAt, consolidationNotes)
        ));
    }
}
