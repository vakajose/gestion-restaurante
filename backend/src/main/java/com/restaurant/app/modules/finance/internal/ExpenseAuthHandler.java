package com.restaurant.app.modules.finance.internal;

import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.modules.finance.api.CreateShiftAuthorizationRequest;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;

/** La decisión sobre la autorización es la decisión sobre el gasto referenciado. */
@Component
class ExpenseAuthHandler implements AuthorizationActionHandler {

    static final String TYPE = "EXPENSE";

    private final ExpenseRepository expenseRepository;

    ExpenseAuthHandler(ExpenseRepository expenseRepository) {
        this.expenseRepository = expenseRepository;
    }

    @Override
    public String requestType() {
        return TYPE;
    }

    @Override
    public String label() {
        return "Gasto menor";
    }

    @Override
    public BigDecimal resolveAmount(UUID tenantId, CreateShiftAuthorizationRequest request) {
        if (request.amount() == null) {
            throw new ValidationException("El monto es obligatorio");
        }
        if (request.amount().signum() == 0) {
            throw new ValidationException("El monto debe ser mayor a 0");
        }
        return request.amount();
    }

    @Override
    public void onDecided(ShiftAuthorization authorization) {
        if (authorization.getReferenceId() == null) {
            return;
        }
        expenseRepository.findByIdAndTenantId(authorization.getReferenceId(), authorization.getTenantId())
            .filter(expense -> "PENDING_APPROVAL".equals(expense.getApprovalStatus()))
            .ifPresent(expense -> {
                expense.setApprovalStatus(authorization.getStatus());
                expense.setApprovedBy(authorization.getDecidedBy());
                expense.setApprovalNotes(authorization.getDecisionNotes());
            });
    }
}
