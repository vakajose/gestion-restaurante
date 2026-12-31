package com.restaurant.app.modules.finance.internal;

import com.restaurant.app.modules.finance.api.CreateExpenseRequest;
import com.restaurant.app.modules.finance.api.ExpenseApprovalRequest;
import com.restaurant.app.modules.finance.api.ExpenseDto;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/finance")
class ExpenseController {

    private final ExpenseService expenseService;

    ExpenseController(ExpenseService expenseService) {
        this.expenseService = expenseService;
    }

    @PostMapping("/expenses")
    @PreAuthorize("hasAuthority('finance:expenses_create') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<ExpenseDto> createExpense(@Valid @RequestBody CreateExpenseRequest request) {
        ExpenseDto expense = expenseService.createExpense(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(expense);
    }

    @GetMapping("/expenses")
    @PreAuthorize("hasAnyAuthority('finance:expenses_create', 'finance:expenses_approve', 'finance:shifts', 'finance:reports') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<List<ExpenseDto>> getExpenses(
        @RequestParam(required = false) UUID branchId,
        @RequestParam(required = false) UUID cashShiftId,
        @RequestParam(required = false) String approvalStatus,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate
    ) {
        List<ExpenseDto> list = expenseService.getExpenses(branchId, cashShiftId, approvalStatus, startDate, endDate);
        return ResponseEntity.ok(list);
    }

    @GetMapping("/expenses/{expenseId}")
    @PreAuthorize("hasAnyAuthority('finance:expenses_create', 'finance:expenses_approve', 'finance:shifts', 'finance:reports') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<ExpenseDto> getExpenseById(@PathVariable UUID expenseId) {
        ExpenseDto expense = expenseService.getExpenseById(expenseId);
        return ResponseEntity.ok(expense);
    }

    @PostMapping("/expenses/{expenseId}/approve")
    @PreAuthorize("hasAuthority('finance:expenses_approve') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<ExpenseDto> approveExpense(
        @PathVariable UUID expenseId,
        @Valid @RequestBody ExpenseApprovalRequest request
    ) {
        ExpenseDto expense = expenseService.approveExpense(expenseId, request);
        return ResponseEntity.ok(expense);
    }
}
