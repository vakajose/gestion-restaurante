package com.restaurant.app.modules.finance.internal;

import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.core.security.api.UserPublicApi;
import com.restaurant.app.core.security.api.UserSummaryDto;
import com.restaurant.app.modules.finance.api.AuthorizationApprovedEvent;
import com.restaurant.app.modules.finance.api.CreateShiftAuthorizationRequest;
import com.restaurant.app.modules.finance.api.ShiftAuthorizationDto;
import com.restaurant.app.modules.finance.api.ValidatePinResponse;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
class ShiftAuthorizationService {

    static final String CHANNEL_PIN = "IN_SITU_PIN";
    static final String CHANNEL_REMOTE = "REMOTE_SESSION";

    private final ShiftAuthorizationRepository repository;
    private final UserPublicApi userPublicApi;
    private final ApplicationEventPublisher eventPublisher;
    private final Map<String, AuthorizationActionHandler> handlers;

    ShiftAuthorizationService(
        ShiftAuthorizationRepository repository,
        UserPublicApi userPublicApi,
        ApplicationEventPublisher eventPublisher,
        List<AuthorizationActionHandler> handlers
    ) {
        this.repository = repository;
        this.userPublicApi = userPublicApi;
        this.eventPublisher = eventPublisher;
        this.handlers = handlers.stream()
            .collect(Collectors.toUnmodifiableMap(AuthorizationActionHandler::requestType, Function.identity()));
    }

    @Transactional
    public ShiftAuthorizationDto createRequest(UUID tenantId, UUID userId, CreateShiftAuthorizationRequest request) {
        AuthorizationActionHandler handler = request.requestType() != null
            ? handlers.get(request.requestType().trim().toUpperCase(Locale.ROOT))
            : null;
        if (handler == null) {
            throw new ValidationException("Tipo de solicitud inválido: " + request.requestType());
        }
        if (request.amount() != null && request.amount().signum() < 0) {
            throw new ValidationException("El monto no puede ser negativo");
        }

        ShiftAuthorization auth = new ShiftAuthorization(
            tenantId,
            request.branchId(),
            request.cashShiftId(),
            handler.requestType(),
            request.referenceId(),
            userId,
            handler.resolveAmount(tenantId, request),
            request.justification(),
            request.payload()
        );
        return toDto(repository.save(auth));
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

    /** Supervisor dueño del PIN en la sucursal, o rechazo de la operación. */
    @Transactional(readOnly = true)
    public UUID requireSupervisorByPin(UUID tenantId, UUID branchId, String pin) {
        ValidatePinResponse response = validateSupervisorPin(tenantId, branchId, pin);
        if (!response.valid()) {
            throw new ValidationException(
                "El PIN de supervisor ingresado es inválido o no cuenta con privilegios de autorización"
            );
        }
        return response.supervisorId();
    }

    @Transactional
    public ShiftAuthorizationDto approveWithPin(UUID tenantId, UUID authorizationId, String pin, String notes) {
        ShiftAuthorization auth = requirePending(tenantId, authorizationId);
        UUID supervisorId = requireSupervisorByPin(tenantId, auth.getBranchId(), pin);
        return approve(tenantId, supervisorId, authorizationId, notes, CHANNEL_PIN);
    }

    @Transactional
    public ShiftAuthorizationDto approve(UUID tenantId, UUID supervisorId, UUID authorizationId, String notes, String decisionChannel) {
        ShiftAuthorization auth = requirePending(tenantId, authorizationId);
        auth.approve(supervisorId, notes, decisionChannel != null ? decisionChannel : CHANNEL_REMOTE);
        ShiftAuthorization saved = applyDecision(auth);
        eventPublisher.publishEvent(new AuthorizationApprovedEvent(
            saved.getId(),
            saved.getTenantId(),
            saved.getBranchId(),
            saved.getCashShiftId(),
            saved.getRequestType(),
            saved.getReferenceId(),
            saved.getRequestedBy(),
            saved.getDecidedBy(),
            saved.getDecidedAt(),
            saved.getPayload()
        ));
        return toDto(saved);
    }

    @Transactional
    public ShiftAuthorizationDto reject(UUID tenantId, UUID supervisorId, UUID authorizationId, String notes, String decisionChannel) {
        ShiftAuthorization auth = requirePending(tenantId, authorizationId);
        auth.reject(supervisorId, notes, decisionChannel != null ? decisionChannel : CHANNEL_REMOTE);
        return toDto(applyDecision(auth));
    }

    private ShiftAuthorization applyDecision(ShiftAuthorization auth) {
        ShiftAuthorization saved = repository.save(auth);
        Optional.ofNullable(handlers.get(saved.getRequestType())).ifPresent(handler -> handler.onDecided(saved));
        return saved;
    }

    private ShiftAuthorization requirePending(UUID tenantId, UUID authorizationId) {
        ShiftAuthorization auth = repository.findByTenantIdAndId(tenantId, authorizationId)
            .orElseThrow(() -> new EntityNotFoundException("ShiftAuthorization", authorizationId));
        if (!"PENDING".equalsIgnoreCase(auth.getStatus())) {
            throw new ValidationException("La solicitud ya se encuentra en estado " + auth.getStatus());
        }
        return auth;
    }

    @Transactional(readOnly = true)
    public Optional<UUID> findPendingId(UUID tenantId, String requestType, UUID referenceId) {
        return repository.findFirstByTenantIdAndRequestTypeAndReferenceIdAndStatus(tenantId, requestType, referenceId, "PENDING")
            .map(ShiftAuthorization::getId);
    }

    @Transactional(readOnly = true)
    public void assertNonePendingInShift(UUID tenantId, UUID cashShiftId) {
        assertNonePending(repository.findByTenantIdAndCashShiftIdAndStatus(tenantId, cashShiftId, "PENDING"), "el turno");
    }

    @Transactional(readOnly = true)
    public void assertNonePendingInBranch(UUID tenantId, UUID branchId) {
        assertNonePending(
            repository.findByTenantIdAndBranchIdAndStatusOrderByCreatedAtDesc(tenantId, branchId, "PENDING"), "la jornada"
        );
    }

    private void assertNonePending(List<ShiftAuthorization> pending, String subject) {
        if (pending.isEmpty()) {
            return;
        }
        String detail = pending.stream()
            .collect(Collectors.groupingBy(a -> labelOf(a.getRequestType()), TreeMap::new, Collectors.counting()))
            .entrySet().stream()
            .map(entry -> entry.getKey() + ": " + entry.getValue())
            .collect(Collectors.joining(", "));
        String count = pending.size() == 1 ? "1 autorización pendiente" : pending.size() + " autorizaciones pendientes";
        throw new BusinessRuleException(
            "No se puede cerrar " + subject + " con " + count + " (" + detail + "). Resuélvelas en la pestaña Autorizaciones."
        );
    }

    private String labelOf(String requestType) {
        AuthorizationActionHandler handler = handlers.get(requestType);
        return handler != null ? handler.label() : "Otra solicitud";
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
            auth.getDecidedAt(),
            auth.getPayload()
        );
    }

    private String resolveUserName(UUID userId) {
        if (userId == null) return null;
        return userPublicApi.findUserSummary(userId)
            .map(u -> (u.fullName() != null && !u.fullName().isBlank()) ? u.fullName() : u.username())
            .orElse(userId.toString());
    }
}
