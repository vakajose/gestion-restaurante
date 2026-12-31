package com.restaurant.app.modules.finance.internal;

import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.modules.finance.api.CreateShiftAuthorizationRequest;
import com.restaurant.app.modules.finance.internal.application.AuthorizationActionHandler;
import com.restaurant.app.modules.finance.internal.domain.ShiftAuthorization;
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
        if (authorization.referenceId() == null) {
            return;
        }
        expenseRepository.findByIdAndTenantId(authorization.referenceId(), authorization.tenantId())
            .filter(expense -> "PENDING_APPROVAL".equals(expense.getApprovalStatus()))
            .ifPresent(expense -> {
                expense.setApprovalStatus(authorization.status().name());
                expense.setApprovedBy(authorization.decision().by());
                expense.setApprovalNotes(authorization.decision().notes());
            });
    }
}
