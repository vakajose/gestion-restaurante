package com.restaurant.app.modules.finance.internal;

import com.restaurant.app.modules.finance.api.ExpenseDto;
import com.restaurant.app.modules.finance.internal.application.ShiftExpenses;
import com.restaurant.app.modules.finance.internal.application.UserDirectory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.UUID;

/** Gastos de un turno. Vive junto a los gastos, que conservan su estructura. */
@Component
class ShiftExpensesAdapter implements ShiftExpenses {

    private final ExpenseRepository expenseRepository;
    private final UserDirectory users;

    ShiftExpensesAdapter(ExpenseRepository expenseRepository, UserDirectory users) {
        this.expenseRepository = expenseRepository;
        this.users = users;
    }

    @Override
    public BigDecimal approvedFromDrawer(UUID tenantId, UUID shiftId) {
        return expenseRepository
            .findByTenantIdAndCashShiftIdAndPaidFromCashDrawerTrueAndApprovalStatus(tenantId, shiftId, "APPROVED")
            .stream()
            .map(Expense::getAmount)
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .setScale(2, RoundingMode.HALF_UP);
    }

    @Override
    public int countApproved(UUID tenantId, UUID shiftId) {
        return expenseRepository.countByTenantIdAndCashShiftIdAndApprovalStatus(tenantId, shiftId, "APPROVED");
    }

    @Override
    public int countPending(UUID tenantId, UUID shiftId) {
        return expenseRepository.countByTenantIdAndCashShiftIdAndApprovalStatus(tenantId, shiftId, "PENDING_APPROVAL");
    }

    @Override
    public List<ExpenseDto> list(UUID tenantId, UUID shiftId) {
        return expenseRepository.findByTenantIdAndCashShiftIdOrderByCreatedAtDesc(tenantId, shiftId)
            .stream()
            .map(this::toDto)
            .toList();
    }

    private ExpenseDto toDto(Expense expense) {
        return new ExpenseDto(
            expense.getId(),
            expense.getTenantId(),
            expense.getBranchId(),
            expense.getCashShiftId(),
            expense.getExpenseType(),
            expense.getDescription(),
            expense.getAmount(),
            expense.isPaidFromCashDrawer(),
            expense.getApprovalStatus(),
            expense.getApprovedBy(),
            nameOf(expense.getApprovedBy()),
            expense.getEvidenceUrl(),
            expense.getApprovalNotes(),
            expense.getExpenseDate(),
            expense.getCreatedBy(),
            nameOf(expense.getCreatedBy()),
            expense.getCreatedAt()
        );
    }

    private String nameOf(UUID userId) {
        return userId == null ? null : users.nameOf(userId).orElse("Usuario");
    }
}
