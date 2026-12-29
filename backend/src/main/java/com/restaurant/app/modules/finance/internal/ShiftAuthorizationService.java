package com.restaurant.app.modules.finance.internal;

import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.core.security.api.UserPublicApi;
import com.restaurant.app.core.security.api.UserSummaryDto;
import com.restaurant.app.modules.finance.api.CreateShiftAuthorizationRequest;
import com.restaurant.app.modules.finance.api.ShiftAuthorizationDto;
import com.restaurant.app.modules.finance.api.ValidatePinResponse;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Service
class ShiftAuthorizationService {

    private final ShiftAuthorizationRepository repository;
    private final UserPublicApi userPublicApi;
    private final JdbcClient jdbcClient;

    ShiftAuthorizationService(
        ShiftAuthorizationRepository repository,
        UserPublicApi userPublicApi,
        JdbcClient jdbcClient
    ) {
        this.repository = repository;
        this.userPublicApi = userPublicApi;
        this.jdbcClient = jdbcClient;
    }

    @Transactional
    public ShiftAuthorizationDto createRequest(UUID tenantId, UUID userId, CreateShiftAuthorizationRequest request) {
        String normalizedType = request.requestType() != null
            ? request.requestType().trim().toUpperCase(Locale.ROOT)
            : "";
        BigDecimal resolvedAmount = resolveAmount(tenantId, normalizedType, request);

        ShiftAuthorization auth = new ShiftAuthorization(
            tenantId,
            request.branchId(),
            request.cashShiftId(),
            normalizedType,
            request.referenceId(),
            userId,
            resolvedAmount,
            request.justification()
        );
        ShiftAuthorization saved = repository.save(auth);
        return toDto(saved);
    }

    private BigDecimal resolveAmount(UUID tenantId, String requestType, CreateShiftAuthorizationRequest request) {
        if (!"EXPENSE".equals(requestType)
            && !"ORDER_CANCELLATION".equals(requestType)
            && !"SUBSCRIPTION_UNPAID".equals(requestType)) {
            throw new ValidationException("Tipo de solicitud inválido: " + request.requestType());
        }

        BigDecimal requestedAmount = request.amount();
        if ("SUBSCRIPTION_UNPAID".equals(requestType) && requestedAmount == null) {
            return BigDecimal.ZERO;
        }
        if (requestedAmount != null) {
            if ("EXPENSE".equals(requestType) && requestedAmount.compareTo(new BigDecimal("0.01")) < 0) {
                throw new ValidationException("El monto debe ser mayor a 0");
            }
            if (requestedAmount.compareTo(BigDecimal.ZERO) < 0) {
                throw new ValidationException("El monto no puede ser negativo");
            }
            return requestedAmount;
        }

        if ("ORDER_CANCELLATION".equals(requestType)) {
            if (request.referenceId() == null) {
                throw new ValidationException("El monto o la orden referenciada son obligatorios para cancelar una orden");
            }
            BigDecimal orderTotal = jdbcClient.sql("""
                    SELECT total_amount
                    FROM orders
                    WHERE tenant_id = :tenantId AND id = :orderId
                """)
                .param("tenantId", tenantId)
                .param("orderId", request.referenceId())
                .query(BigDecimal.class)
                .optional()
                .orElseThrow(() -> new EntityNotFoundException("Order", request.referenceId()));

            if (orderTotal.compareTo(BigDecimal.ZERO) < 0) {
                throw new ValidationException("El monto de la orden no puede ser negativo");
            }
            return orderTotal;
        }

        throw new ValidationException("El monto es obligatorio");
    }

    @Transactional(readOnly = true)
    public ValidatePinResponse validateSupervisorPin(UUID tenantId, UUID branchId, String pin) {
        Optional<UserSummaryDto> supervisorOpt = userPublicApi.validateSupervisorPin(tenantId, branchId, pin);
        if (supervisorOpt.isPresent()) {
            UserSummaryDto supervisor = supervisorOpt.get();
            String name = supervisor.fullName() != null && !supervisor.fullName().isBlank()
                ? supervisor.fullName()
                : supervisor.username();
            return new ValidatePinResponse(true, supervisor.id(), name);
        }
        return new ValidatePinResponse(false, null, null);
    }

    @Transactional
    public ShiftAuthorizationDto approve(UUID tenantId, UUID supervisorId, UUID authorizationId, String notes, String decisionChannel) {
        ShiftAuthorization auth = repository.findByTenantIdAndId(tenantId, authorizationId)
            .orElseThrow(() -> new EntityNotFoundException("ShiftAuthorization", authorizationId));

        if (!"PENDING".equalsIgnoreCase(auth.getStatus())) {
            throw new ValidationException("La solicitud ya se encuentra en estado " + auth.getStatus());
        }

        String channel = decisionChannel != null ? decisionChannel : "REMOTE_SESSION";
        auth.approve(supervisorId, notes, channel);
        ShiftAuthorization saved = repository.save(auth);
        return toDto(saved);
    }

    @Transactional
    public ShiftAuthorizationDto reject(UUID tenantId, UUID supervisorId, UUID authorizationId, String notes, String decisionChannel) {
        ShiftAuthorization auth = repository.findByTenantIdAndId(tenantId, authorizationId)
            .orElseThrow(() -> new EntityNotFoundException("ShiftAuthorization", authorizationId));

        if (!"PENDING".equalsIgnoreCase(auth.getStatus())) {
            throw new ValidationException("La solicitud ya se encuentra en estado " + auth.getStatus());
        }

        String channel = decisionChannel != null ? decisionChannel : "REMOTE_SESSION";
        auth.reject(supervisorId, notes, channel);
        ShiftAuthorization saved = repository.save(auth);
        return toDto(saved);
    }

    @Transactional(readOnly = true)
    public List<ShiftAuthorizationDto> list(UUID tenantId, UUID branchId, String status) {
        List<ShiftAuthorization> list;
        boolean hasStatus = status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status);

        if (branchId != null) {
            if (hasStatus) {
                list = repository.findByTenantIdAndBranchIdAndStatusOrderByCreatedAtDesc(tenantId, branchId, status.toUpperCase());
            } else {
                list = repository.findByTenantIdAndBranchIdOrderByCreatedAtDesc(tenantId, branchId);
            }
        } else {
            if (hasStatus) {
                list = repository.findByTenantIdAndStatusOrderByCreatedAtDesc(tenantId, status.toUpperCase());
            } else {
                list = repository.findByTenantIdOrderByCreatedAtDesc(tenantId);
            }
        }

        return list.stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public Optional<ShiftAuthorizationDto> getById(UUID tenantId, UUID id) {
        return repository.findByTenantIdAndId(tenantId, id).map(this::toDto);
    }

    private ShiftAuthorizationDto toDto(ShiftAuthorization auth) {
        String requestedByName = resolveUserName(auth.getRequestedBy());
        String decidedByName = auth.getDecidedBy() != null ? resolveUserName(auth.getDecidedBy()) : null;

        return new ShiftAuthorizationDto(
            auth.getId(),
            auth.getTenantId(),
            auth.getBranchId(),
            auth.getCashShiftId(),
            auth.getRequestType(),
            auth.getReferenceId(),
            auth.getRequestedBy(),
            requestedByName,
            auth.getAmount(),
            auth.getStatus(),
            auth.getJustification(),
            auth.getDecidedBy(),
            decidedByName,
            auth.getDecisionNotes(),
            auth.getDecisionChannel(),
            auth.getCreatedAt(),
            auth.getDecidedAt()
        );
    }

    private String resolveUserName(UUID userId) {
        if (userId == null) return null;
        return userPublicApi.findUserSummary(userId)
            .map(u -> (u.fullName() != null && !u.fullName().isBlank()) ? u.fullName() : u.username())
            .orElse(userId.toString());
    }
}
