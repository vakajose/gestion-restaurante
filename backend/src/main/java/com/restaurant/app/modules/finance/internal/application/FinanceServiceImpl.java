package com.restaurant.app.modules.finance.internal.application;

import com.restaurant.app.modules.finance.api.RegisterRefundCommand;
import com.restaurant.app.modules.finance.api.CashShiftDto;
import com.restaurant.app.modules.finance.api.CreateShiftAuthorizationRequest;
import com.restaurant.app.modules.finance.api.FinancePublicApi;
import com.restaurant.app.modules.finance.api.ShiftAuthorizationDto;
import com.restaurant.app.modules.finance.api.ValidatePinResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
class FinanceServiceImpl implements FinancePublicApi {

    private final ShiftLifecycleService lifecycleService;
    private final ShiftMovementService movementService;
    private final ShiftQueryService queryService;
    private final ShiftAuthorizationService shiftAuthorizationService;
    private final RefundService refundService;

    FinanceServiceImpl(
        ShiftLifecycleService lifecycleService,
        ShiftMovementService movementService,
        ShiftQueryService queryService,
        ShiftAuthorizationService shiftAuthorizationService,
        RefundService refundService
    ) {
        this.lifecycleService = lifecycleService;
        this.movementService = movementService;
        this.queryService = queryService;
        this.shiftAuthorizationService = shiftAuthorizationService;
        this.refundService = refundService;
    }

    @Override
    @Transactional
    public CashShiftDto openShift(com.restaurant.app.modules.finance.api.OpenShiftRequest request) {
        return lifecycleService.openShift(request);
    }

    @Override
    public Optional<CashShiftDto> findActiveShift(UUID tenantId, UUID branchId) {
        if (tenantId == null || branchId == null) {
            return Optional.empty();
        }
        return queryService.findActiveShift(tenantId, branchId);
    }

    @Override
    public Optional<CashShiftDto> findActiveShiftForUser(UUID tenantId, UUID branchId, UUID userId) {
        if (tenantId == null || branchId == null || userId == null) {
            return Optional.empty();
        }
        return queryService.findActiveShiftForUser(tenantId, branchId, userId);
    }

    @Override
    public java.util.List<CashShiftDto> listActiveShifts(UUID tenantId, UUID branchId) {
        if (tenantId == null || branchId == null) {
            return java.util.List.of();
        }
        return queryService.listActiveShifts(tenantId, branchId);
    }

    @Override
    public boolean hasActiveShift(UUID tenantId, UUID branchId) {
        return findActiveShift(tenantId, branchId).isPresent();
    }

    @Override
    @Transactional
    public Optional<CashShiftDto> findShiftForSale(UUID tenantId, UUID branchId, UUID requestedShiftId, boolean late) {
        return movementService.shiftForSale(tenantId, branchId, requestedShiftId, late);
    }

    @Override
    @Transactional
    public void recordSale(UUID tenantId, UUID branchId, UUID cashShiftId, String paymentMethod, BigDecimal amount) {
        movementService.recordSale(tenantId, branchId, cashShiftId, paymentMethod, amount);
    }

    @Override
    @Transactional
    public void registerRefund(RegisterRefundCommand command) {
        refundService.register(command);
    }

    @Override
    public ValidatePinResponse validateShiftSupervisorPin(UUID tenantId, UUID branchId, String pin) {
        return shiftAuthorizationService.validateShiftSupervisorPin(tenantId, branchId, pin);
    }

    @Override
    public Optional<UUID> selfAuthorizer(UUID tenantId, UUID branchId) {
        return shiftAuthorizationService.selfAuthorizer(tenantId, branchId);
    }

    @Override
    public ValidatePinResponse validateSupervisorPin(UUID tenantId, UUID branchId, String pin) {
        return shiftAuthorizationService.validateSupervisorPin(tenantId, branchId, pin);
    }

    @Override
    @Transactional
    public ShiftAuthorizationDto createAuthorizationRequest(UUID tenantId, UUID userId, CreateShiftAuthorizationRequest request) {
        return shiftAuthorizationService.createRequest(tenantId, userId, request);
    }

    @Override
    @Transactional
    public ShiftAuthorizationDto approveAuthorization(UUID tenantId, UUID supervisorId, UUID authorizationId, String notes, String decisionChannel, String refundSource) {
        return shiftAuthorizationService.approve(tenantId, supervisorId, authorizationId, notes, decisionChannel, refundSource);
    }

    @Override
    @Transactional
    public ShiftAuthorizationDto approveAuthorizationWithPin(UUID tenantId, UUID authorizationId, String pin, String notes, String refundSource) {
        return shiftAuthorizationService.approveWithPin(tenantId, authorizationId, pin, notes, refundSource);
    }

    @Override
    public Optional<ShiftAuthorizationDto> getAuthorization(UUID tenantId, UUID authorizationId) {
        return shiftAuthorizationService.getById(tenantId, authorizationId);
    }
}
