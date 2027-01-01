package com.restaurant.app.modules.finance.internal.application;

import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.common.exception.UnauthorizedOperationException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.modules.finance.api.AuthorizationApprovedEvent;
import com.restaurant.app.modules.finance.api.CreateShiftAuthorizationRequest;
import com.restaurant.app.modules.finance.api.ShiftAuthorizationDto;
import com.restaurant.app.modules.finance.api.ShiftRequestType;
import com.restaurant.app.modules.finance.api.ValidatePinResponse;
import com.restaurant.app.modules.finance.internal.domain.AuthorizationStatus;
import com.restaurant.app.modules.finance.internal.domain.Decision;
import com.restaurant.app.modules.finance.internal.domain.CashShift;
import com.restaurant.app.modules.finance.internal.domain.ShiftAuthorization;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
public class ShiftAuthorizationService {

    public static final String CHANNEL_PIN = "IN_SITU_PIN";
    public static final String CHANNEL_REMOTE = "REMOTE_SESSION";

    private final ShiftAuthorizationStore store;
    private final CashShiftStore shifts;
    private final UserDirectory users;
    private final ApplicationEventPublisher eventPublisher;
    private final ShiftSettings settings;
    private final Map<String, AuthorizationActionHandler> handlers;

    ShiftAuthorizationService(
        ShiftAuthorizationStore store,
        CashShiftStore shifts,
        UserDirectory users,
        ApplicationEventPublisher eventPublisher,
        ShiftSettings settings,
        List<AuthorizationActionHandler> handlers,
        List<ShiftRequestType> externalTypes
    ) {
        this.store = store;
        this.shifts = shifts;
        this.users = users;
        this.eventPublisher = eventPublisher;
        this.settings = settings;
        this.handlers = Stream.concat(handlers.stream(), externalTypes.stream().map(ExternalRequestHandler::new))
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
        assertShiftAcceptsMovements(tenantId, request.cashShiftId());

        ShiftAuthorization auth = ShiftAuthorization.request(
            tenantId,
            request.branchId(),
            request.cashShiftId(),
            handler.requestType(),
            request.referenceId(),
            userId,
            handler.resolveAmount(tenantId, request),
            request.justification(),
            handler.payload(tenantId, request),
            Instant.now()
        );
        return toDto(store.save(auth));
    }

    /** Durante el cierre no entran gastos ni solicitudes: quedarían fuera del conteo. */
    @Transactional(readOnly = true)
    public void assertShiftAcceptsMovements(UUID tenantId, UUID cashShiftId) {
        if (cashShiftId != null) {
            shifts.find(tenantId, cashShiftId).ifPresent(CashShift::assertAcceptsMovements);
        }
    }

    @Transactional(readOnly = true)
    public ValidatePinResponse validateSupervisorPin(UUID tenantId, UUID branchId, String pin) {
        return users.supervisorByPin(tenantId, branchId, pin)
            .map(supervisor -> new ValidatePinResponse(true, supervisor.id(), supervisor.name()))
            .orElseGet(() -> new ValidatePinResponse(false, null, null));
    }

    /** Supervisor dueño del PIN en la sucursal, o rechazo de la operación. */
    @Transactional(readOnly = true)
    public UUID requireSupervisorByPin(UUID tenantId, UUID branchId, String pin) {
        return requireValid(validateSupervisorPin(tenantId, branchId, pin));
    }

    private boolean requiresShiftSupervisor(ShiftAuthorization auth) {
        AuthorizationActionHandler handler = handlers.get(auth.type());
        return handler != null && handler.requiresShiftSupervisor();
    }

    private static UUID requireValid(ValidatePinResponse response) {
        if (!response.valid()) {
            throw new ValidationException(
                "El PIN de supervisor ingresado es inválido o no cuenta con privilegios de autorización"
            );
        }
        return response.supervisorId();
    }

    @Transactional(readOnly = true)
    public ValidatePinResponse validateShiftSupervisorPin(UUID tenantId, UUID branchId, String pin) {
        return users.shiftSupervisorByPin(tenantId, branchId, pin)
            .map(supervisor -> new ValidatePinResponse(true, supervisor.id(), supervisor.name()))
            .orElseGet(() -> new ValidatePinResponse(false, null, null));
    }

    /**
     * Quien ejecuta, cuando su autorización es automática: el administrador siempre; quien supervisa turnos,
     * solo si la sucursal permite la autoaprobación, igual que con los gastos.
     */
    @Transactional(readOnly = true)
    public Optional<UUID> selfAuthorizer(UUID tenantId, UUID branchId) {
        boolean authorized = Caller.isAdmin()
            || (Caller.supervisesShifts() && settings.allowsSelfApproval(tenantId, branchId));
        return authorized ? Optional.of(Caller.userId()) : Optional.empty();
    }

    /** La sesión remota debe tener el permiso que pide el tipo de solicitud. */
    @Transactional(readOnly = true)
    public void assertCallerMayDecide(UUID tenantId, UUID authorizationId) {
        if (requiresShiftSupervisor(requirePending(tenantId, authorizationId)) && !Caller.supervisesShifts()) {
            throw new UnauthorizedOperationException("Solo quien supervisa turnos puede decidir esta solicitud");
        }
    }

    @Transactional
    public ShiftAuthorizationDto approveWithPin(
        UUID tenantId, UUID authorizationId, String pin, String notes, String refundSource
    ) {
        ShiftAuthorization auth = requirePending(tenantId, authorizationId);
        ValidatePinResponse owner = requiresShiftSupervisor(auth)
            ? validateShiftSupervisorPin(tenantId, auth.branchId(), pin)
            : validateSupervisorPin(tenantId, auth.branchId(), pin);
        return approve(tenantId, requireValid(owner), authorizationId, notes, CHANNEL_PIN, refundSource);
    }

    @Transactional
    public ShiftAuthorizationDto approve(UUID tenantId, UUID supervisorId, UUID authorizationId, String notes, String decisionChannel) {
        return approve(tenantId, supervisorId, authorizationId, notes, decisionChannel, null);
    }

    @Transactional
    public ShiftAuthorizationDto approve(
        UUID tenantId, UUID supervisorId, UUID authorizationId, String notes, String decisionChannel, String refundSource
    ) {
        ShiftAuthorization auth = requirePending(tenantId, authorizationId);
        AuthorizationActionHandler handler = handlers.get(auth.type());
        auth.approve(
            supervisorId, notes, decisionChannel != null ? decisionChannel : CHANNEL_REMOTE, Instant.now(),
            handler == null ? null : handler.refundSource(auth, refundSource)
        );
        ShiftAuthorization saved = applyDecision(auth);
        eventPublisher.publishEvent(new AuthorizationApprovedEvent(
            saved.id(),
            saved.tenantId(),
            saved.branchId(),
            saved.cashShiftId(),
            saved.type(),
            saved.referenceId(),
            saved.request().requestedBy(),
            saved.decision().by(),
            saved.decision().at(),
            saved.payload()
        ));
        return toDto(saved);
    }

    @Transactional
    public ShiftAuthorizationDto reject(UUID tenantId, UUID supervisorId, UUID authorizationId, String notes, String decisionChannel) {
        ShiftAuthorization auth = requirePending(tenantId, authorizationId);
        auth.reject(supervisorId, notes, decisionChannel != null ? decisionChannel : CHANNEL_REMOTE, Instant.now());
        return toDto(applyDecision(auth));
    }

    private ShiftAuthorization applyDecision(ShiftAuthorization auth) {
        ShiftAuthorization saved = store.save(auth);
        Optional.ofNullable(handlers.get(saved.type())).ifPresent(handler -> handler.onDecided(saved));
        return saved;
    }

    private ShiftAuthorization requirePending(UUID tenantId, UUID authorizationId) {
        ShiftAuthorization auth = store.find(tenantId, authorizationId)
            .orElseThrow(() -> new EntityNotFoundException("ShiftAuthorization", authorizationId));
        auth.assertPending();
        return auth;
    }

    @Transactional(readOnly = true)
    public Optional<UUID> findPendingId(UUID tenantId, String requestType, UUID referenceId) {
        return store.findPendingFor(tenantId, requestType, referenceId).map(ShiftAuthorization::id);
    }

    @Transactional(readOnly = true)
    public void assertNonePendingInShift(UUID tenantId, UUID cashShiftId) {
        assertNonePending(store.listByShift(tenantId, cashShiftId, AuthorizationStatus.PENDING), "el turno");
    }

    @Transactional(readOnly = true)
    public void assertNonePendingInBranch(UUID tenantId, UUID branchId) {
        assertNonePending(store.list(tenantId, branchId, AuthorizationStatus.PENDING.name()), "la jornada");
    }

    private void assertNonePending(List<ShiftAuthorization> pending, String subject) {
        if (pending.isEmpty()) {
            return;
        }
        String detail = pending.stream()
            .collect(Collectors.groupingBy(a -> labelOf(a.type()), TreeMap::new, Collectors.counting()))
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
        boolean anyStatus = status == null || status.isBlank() || "ALL".equalsIgnoreCase(status);
        return store.list(tenantId, branchId, anyStatus ? null : status.toUpperCase(Locale.ROOT))
            .stream()
            .map(this::toDto)
            .toList();
    }

    @Transactional(readOnly = true)
    public List<ShiftAuthorizationDto> listOfShift(UUID tenantId, UUID cashShiftId, String requestType) {
        return store.listByShiftAndType(tenantId, cashShiftId, requestType).stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public Optional<ShiftAuthorizationDto> getById(UUID tenantId, UUID id) {
        return store.find(tenantId, id).map(this::toDto);
    }

    private ShiftAuthorizationDto toDto(ShiftAuthorization auth) {
        ShiftAuthorization.Request request = auth.request();
        Decision decision = auth.decision();
        return new ShiftAuthorizationDto(
            auth.id(),
            request.tenantId(),
            request.branchId(),
            request.cashShiftId(),
            request.type(),
            request.referenceId(),
            request.requestedBy(),
            nameOf(request.requestedBy()),
            request.amount(),
            auth.status().name(),
            request.justification(),
            decision.by(),
            nameOf(decision.by()),
            decision.notes(),
            decision.channel(),
            request.createdAt(),
            decision.at(),
            request.payload(),
            decision.refundSource()
        );
    }

    private String nameOf(UUID userId) {
        return userId == null ? null : users.nameOf(userId).orElse(userId.toString());
    }
}
