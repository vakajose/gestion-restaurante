package com.restaurant.app.modules.finance.internal.application;

import com.restaurant.app.modules.finance.api.CashShiftDto;
import com.restaurant.app.modules.finance.api.CounterStateDto;
import com.restaurant.app.modules.finance.api.CounterSummaryDto;
import com.restaurant.app.modules.finance.internal.domain.CashShift;
import com.restaurant.app.modules.finance.internal.domain.Reconciliation;
import com.restaurant.app.modules.finance.internal.domain.SalesByMethod;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

/** Turno tal como lo ven la API y la pantalla. */
@Component
class ShiftDtoAssembler {

    private final ShiftExpenses expenses;
    private final ShiftSalesReader salesReader;
    private final UserDirectory users;
    private final CounterReconciliations counters;

    ShiftDtoAssembler(
        ShiftExpenses expenses, ShiftSalesReader salesReader, UserDirectory users, CounterReconciliations counters
    ) {
        this.expenses = expenses;
        this.salesReader = salesReader;
        this.users = users;
        this.counters = counters;
    }

    /**
     * El conteo es ciego: lo esperado aparece al confirmarlo. Antes, solo lo ve quien supervisa
     * y mientras el turno siga abierto.
     */
    CashShiftDto toDto(CashShift shift) {
        if (shift.isCounted()) {
            return toDto(shift, shift.cashExpenses(), shift.cashCount().expected());
        }
        BigDecimal approvedExpenses = expenses.approvedFromDrawer(shift.tenantId(), shift.id());
        boolean showsExpected = shift.isOpen() && Caller.supervisesShifts();
        return toDto(shift, approvedExpenses, showsExpected ? shift.expectedCash(approvedExpenses) : null);
    }

    private CashShiftDto toDto(CashShift shift, BigDecimal cashExpenses, BigDecimal expectedCash) {
        return new CashShiftDto(
            shift.id(),
            shift.tenantId(),
            shift.branchId(),
            shift.openedBy(),
            nameOf(shift.openedBy()),
            shift.closedBy(),
            nameOf(shift.closedBy()),
            shift.openedAt(),
            shift.closedAt(),
            shift.initialCash(),
            shift.sales().cash(),
            shift.sales().card(),
            shift.sales().other(),
            cashExpenses,
            shift.cashRefunds(),
            expectedCash,
            shift.cashCount().actual(),
            shift.cashCount().difference(),
            shift.status().name(),
            shift.consolidation().by(),
            nameOf(shift.consolidation().by()),
            shift.consolidation().at(),
            shift.consolidation().notes(),
            shift.serviceSessionId(),
            SalesByMethod.of(salesReader.paidByMethod(shift.tenantId(), shift.id()), shift.sales()).asMap(),
            shift.sharingMode().name(),
            shift.reconciliation().cashierNotes(),
            shift.reconciliation().returnReason(),
            counterOf(shift),
            shift.counterId()
        );
    }

    private CounterStateDto counterOf(CashShift shift) {
        Reconciliation counter = shift.counterReconciliation();
        if (counter == null) {
            return null;
        }
        Optional<CounterSummaryDto> summary = counters.summaryOf(shift);
        return new CounterStateDto(
            counter.status().name(),
            summary.map(CounterSummaryDto::verified).orElse(false),
            shift.isCounted() ? summary.map(CounterSummaryDto::productsWithDifference).orElse(0) : null,
            counter.cashierNotes(),
            counter.returnReason()
        );
    }

    String nameOf(UUID userId) {
        return userId == null ? null : users.nameOf(userId).orElse("Usuario");
    }
}
