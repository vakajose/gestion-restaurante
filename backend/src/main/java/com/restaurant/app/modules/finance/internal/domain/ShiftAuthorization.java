package com.restaurant.app.modules.finance.internal.domain;

import com.restaurant.app.core.common.exception.ValidationException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Solicitud que un supervisor aprueba o rechaza una sola vez. */
public final class ShiftAuthorization {

    /** Lo solicitado; no cambia con la decisión. */
    public record Request(
        UUID tenantId,
        UUID branchId,
        UUID cashShiftId,
        String type,
        UUID referenceId,
        UUID requestedBy,
        BigDecimal amount,
        String justification,
        Map<String, Object> payload,
        Instant createdAt
    ) {
        public Request {
            amount = Money.orZero(amount);
            payload = payload == null ? null : Collections.unmodifiableMap(new HashMap<>(payload));
        }
    }

    private final UUID id;
    private final Request request;
    private AuthorizationStatus status;
    private Decision decision;

    private ShiftAuthorization(UUID id, Request request, AuthorizationStatus status, Decision decision) {
        this.id = id;
        this.request = request;
        this.status = status;
        this.decision = decision;
    }

    public static ShiftAuthorization request(
        UUID tenantId, UUID branchId, UUID cashShiftId, String type, UUID referenceId, UUID requestedBy,
        BigDecimal amount, String justification, Map<String, Object> payload, Instant now
    ) {
        return new ShiftAuthorization(
            null,
            new Request(tenantId, branchId, cashShiftId, type, referenceId, requestedBy, amount, justification, payload, now),
            AuthorizationStatus.PENDING,
            Decision.NONE
        );
    }

    public static ShiftAuthorization restore(UUID id, Request request, AuthorizationStatus status, Decision decision) {
        return new ShiftAuthorization(id, request, status, decision);
    }

    public void approve(UUID supervisorId, String notes, String channel, Instant now) {
        approve(supervisorId, notes, channel, now, null);
    }

    /** {@code refundSource} solo aplica a la anulación que se devuelve en digital. */
    public void approve(UUID supervisorId, String notes, String channel, Instant now, String refundSource) {
        decide(AuthorizationStatus.APPROVED, new Decision(supervisorId, notes, channel, now, refundSource));
    }

    public void reject(UUID supervisorId, String notes, String channel, Instant now) {
        decide(AuthorizationStatus.REJECTED, new Decision(supervisorId, notes, channel, now, null));
    }

    private void decide(AuthorizationStatus newStatus, Decision newDecision) {
        assertPending();
        status = newStatus;
        decision = newDecision;
    }

    public void assertPending() {
        if (status != AuthorizationStatus.PENDING) {
            throw new ValidationException("La solicitud ya se encuentra en estado " + status);
        }
    }

    public UUID id() {
        return id;
    }

    public Request request() {
        return request;
    }

    public AuthorizationStatus status() {
        return status;
    }

    public Decision decision() {
        return decision;
    }

    public UUID tenantId() {
        return request.tenantId();
    }

    public UUID branchId() {
        return request.branchId();
    }

    public UUID cashShiftId() {
        return request.cashShiftId();
    }

    public String type() {
        return request.type();
    }

    public UUID referenceId() {
        return request.referenceId();
    }

    public Map<String, Object> payload() {
        return request.payload();
    }
}
