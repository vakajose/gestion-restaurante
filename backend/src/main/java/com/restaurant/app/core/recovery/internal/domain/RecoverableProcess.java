package com.restaurant.app.core.recovery.internal.domain;

import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.ResourceConflictException;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Proceso que falló después de una venta y se reintenta con espera creciente.
 * {@code policy} es la regla vigente cuando falló por primera vez: cambios posteriores no la afectan.
 */
public record RecoverableProcess(
    UUID id,
    String process,
    Subject subject,
    String policy,
    ProcessStatus status,
    int retries,
    Instant failedAt,
    Instant attemptStartedAt,
    Instant nextAttemptAt,
    String lastError,
    Instant resolvedAt
) {
    /** Un intento sin respuesta en este plazo se da por interrumpido. */
    public static final Duration INTERRUPTED_AFTER = Duration.ofMinutes(10);

    private static final List<Duration> WAITS = List.of(
        Duration.ofMinutes(2), Duration.ofMinutes(10), Duration.ofMinutes(30), Duration.ofHours(2), Duration.ofHours(12));

    public static RecoverableProcess failed(String process, Subject subject, String policy, String error, Instant now) {
        return new RecoverableProcess(
            null, process, subject, policy, ProcessStatus.RETRYING, 0, now, null, now.plus(WAITS.getFirst()), error, null);
    }

    public RecoverableProcess failedAgain(String error, Instant now) {
        return exhausted()
            ? with(ProcessStatus.NEEDS_ATTENTION, retries, null, null, error, null)
            : with(ProcessStatus.RETRYING, retries, null, now.plus(WAITS.get(retries)), error, null);
    }

    public RecoverableProcess startAttempt(Instant now) {
        return exhausted()
            ? with(ProcessStatus.NEEDS_ATTENTION, retries, null, null, lastError, null)
            : with(ProcessStatus.RETRYING, retries + 1, now, now.plus(INTERRUPTED_AFTER), lastError, null);
    }

    public RecoverableProcess startManualAttempt(Instant now) {
        if (status == ProcessStatus.RESOLVED) {
            throw new BusinessRuleException("El proceso ya se resolvió");
        }
        if (attemptStartedAt != null && now.isBefore(attemptStartedAt.plus(INTERRUPTED_AFTER))) {
            throw new ResourceConflictException("El proceso ya se está reintentando");
        }
        return with(ProcessStatus.RETRYING, retries, now, now.plus(INTERRUPTED_AFTER), lastError, null);
    }

    public RecoverableProcess resolved(Instant now) {
        return with(ProcessStatus.RESOLVED, retries, null, null, lastError, now);
    }

    /** Se dio por resuelto, pero su evento sigue sin completarse: se repite cuanto antes. */
    public RecoverableProcess reopened(Instant now) {
        return with(ProcessStatus.RETRYING, 0, null, now, lastError, null);
    }

    private boolean exhausted() {
        return retries >= WAITS.size();
    }

    private RecoverableProcess with(
        ProcessStatus status, int retries, Instant attemptStartedAt, Instant nextAttemptAt, String lastError, Instant resolvedAt
    ) {
        return new RecoverableProcess(
            id, process, subject, policy, status, retries, failedAt, attemptStartedAt, nextAttemptAt, lastError, resolvedAt);
    }
}
