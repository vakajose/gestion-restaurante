package com.restaurant.app.core.recovery.internal.application;

import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.common.exception.ResourceConflictException;
import com.restaurant.app.core.recovery.api.ProcessRecovery;
import com.restaurant.app.core.recovery.api.ProcessSubject;
import com.restaurant.app.core.recovery.api.RecoverableListener;
import com.restaurant.app.core.recovery.internal.application.PendingEvents.PendingEvent;
import com.restaurant.app.core.recovery.internal.domain.ProcessStatus;
import com.restaurant.app.core.recovery.internal.domain.RecoverableProcess;
import com.restaurant.app.core.recovery.internal.domain.Subject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class RecoveryService implements ProcessRecovery {

    private static final Logger log = LoggerFactory.getLogger(RecoveryService.class);
    private static final String INTERRUPTED = "El proceso se interrumpió antes de terminar";

    private final Map<String, RecoverableListener<?>> listeners;
    private final RecoverableProcessStore store;
    private final PendingEvents pendingEvents;
    private final TransactionTemplate ownTransaction;

    RecoveryService(
        List<RecoverableListener<?>> listeners,
        RecoverableProcessStore store,
        PendingEvents pendingEvents,
        PlatformTransactionManager transactionManager
    ) {
        this.listeners = listeners.stream().collect(Collectors.toMap(RecoverableListener::id, Function.identity()));
        this.store = store;
        this.pendingEvents = pendingEvents;
        this.ownTransaction = new TransactionTemplate(transactionManager);
        this.ownTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Override
    public <E> void run(RecoverableListener<E> listener, E event, Runnable work) {
        try {
            work.run();
        } catch (RuntimeException ex) {
            recordFailure(listener, event, ex);
            throw ex;
        }
        ProcessSubject subject = listener.subject().apply(event);
        store.resolve(listener.id(), subject.tenantId(), subject.referenceId(), Instant.now());
    }

    @Override
    public Optional<String> policyAtFailure(String listenerId, UUID tenantId, UUID referenceId) {
        return store.find(listenerId, tenantId, referenceId).map(RecoverableProcess::policy);
    }

    @Override
    public void settle(String listenerId, UUID tenantId, UUID referenceId) {
        store.resolve(listenerId, tenantId, referenceId, Instant.now());
    }

    /** Registra lo interrumpido y reenvía lo vencido. Con varias instancias, cada proceso lo toma una sola. */
    public void retryDue(Instant moment) {
        // La base redondea a microsegundos: con más precisión, lo que vence ahora parecería vencer después.
        Instant now = moment.truncatedTo(ChronoUnit.MILLIS);
        List<Located> pending = locate(pendingEvents.of(listeners.keySet()));
        for (Located one : pending) {
            quietly(one.key(), () -> registerIfUnattended(one, now));
        }
        Map<Key, UUID> publications = new HashMap<>();
        pending.forEach(one -> publications.put(one.key(), one.event().publicationId()));

        List<UUID> toResubmit = new ArrayList<>();
        for (RecoverableProcess due : store.findDue(now)) {
            Key key = Key.of(due);
            UUID publication = publications.get(key);
            RecoverableProcess next = publication != null ? due.startAttempt(now) : due.resolved(now);
            quietly(key, () -> {
                if (replace(due, next) && publication != null && next.status() == ProcessStatus.RETRYING) {
                    toResubmit.add(publication);
                }
            });
        }
        if (!toResubmit.isEmpty()) {
            pendingEvents.resubmit(toResubmit);
        }
    }

    public RecoverableProcess retryNow(UUID id, Instant now) {
        RecoverableProcess current = store.findById(id)
            .orElseThrow(() -> new EntityNotFoundException("Proceso fallido", id));
        RecoverableProcess started = current.startManualAttempt(now);
        UUID publication = locate(pendingEvents.of(Set.of(current.process()))).stream()
            .filter(one -> one.key().equals(Key.of(current)))
            .map(one -> one.event().publicationId())
            .findFirst()
            .orElseThrow(() -> new ResourceConflictException("El proceso ya terminó. Actualice la lista."));
        if (!replace(current, started)) {
            throw new ResourceConflictException("El proceso ya se está reintentando");
        }
        pendingEvents.resubmit(List.of(publication));
        return started;
    }

    private <E> void recordFailure(RecoverableListener<E> listener, E event, RuntimeException error) {
        String message = describe(error);
        quietly(Key.of(listener, event), () ->
            ownTransaction.executeWithoutResult(status -> register(listener, event, message, Instant.now())));
    }

    private <E> void register(RecoverableListener<E> listener, E event, String error, Instant now) {
        Subject subject = subjectOf(listener, event);
        store.find(listener.id(), subject.tenantId(), subject.referenceId()).ifPresentOrElse(
            existing -> store.replace(existing, existing.failedAgain(error, now)),
            () -> store.add(RecoverableProcess.failed(
                listener.id(), subject, listener.policyAtFailure().apply(event), error, now))
        );
    }

    private void registerIfUnattended(Located one, Instant now) {
        if (!one.event().failed() && one.event().publishedAt().plus(RecoverableProcess.INTERRUPTED_AFTER).isAfter(now)) {
            return;
        }
        ownTransaction.executeWithoutResult(status -> {
            Optional<RecoverableProcess> known = store.find(one.key().process(), one.key().tenantId(), one.key().referenceId());
            if (known.isEmpty()) {
                registerInterrupted(listeners.get(one.key().process()), one.event(), now);
            } else if (known.get().status() == ProcessStatus.RESOLVED) {
                store.replace(known.get(), known.get().reopened(now));
            }
        });
    }

    private <E> void registerInterrupted(RecoverableListener<E> listener, PendingEvent pending, Instant now) {
        register(listener, pendingEvents.read(pending, listener.eventType()), INTERRUPTED, now);
    }

    private boolean replace(RecoverableProcess current, RecoverableProcess next) {
        return Boolean.TRUE.equals(ownTransaction.execute(status -> store.replace(current, next)));
    }

    private List<Located> locate(List<PendingEvent> pending) {
        List<Located> located = new ArrayList<>();
        for (PendingEvent one : pending) {
            quietly(one.publicationId(), () -> located.add(new Located(keyOf(listeners.get(one.listenerId()), one), one)));
        }
        return located;
    }

    private <E> Key keyOf(RecoverableListener<E> listener, PendingEvent pending) {
        return Key.of(listener, pendingEvents.read(pending, listener.eventType()));
    }

    /** Un proceso que no se puede registrar o leer no debe detener a los demás ni ocultar el error original. */
    private static void quietly(Object what, Runnable action) {
        try {
            action.run();
        } catch (RuntimeException ex) {
            log.error("No se pudo atender el proceso fallido {}: {}", what, ex.getMessage(), ex);
        }
    }

    private static <E> Subject subjectOf(RecoverableListener<E> listener, E event) {
        ProcessSubject s = listener.subject().apply(event);
        return new Subject(s.tenantId(), s.branchId(), s.referenceId(), s.label(), s.detail(), s.occurredAt());
    }

    private static String describe(RuntimeException error) {
        Throwable cause = NestedExceptionUtils.getMostSpecificCause(error);
        return cause.getMessage() != null ? cause.getMessage() : cause.getClass().getSimpleName();
    }

    private record Key(String process, UUID tenantId, UUID referenceId) {

        static Key of(RecoverableProcess process) {
            return new Key(process.process(), process.subject().tenantId(), process.subject().referenceId());
        }

        static <E> Key of(RecoverableListener<E> listener, E event) {
            ProcessSubject subject = listener.subject().apply(event);
            return new Key(listener.id(), subject.tenantId(), subject.referenceId());
        }
    }

    private record Located(Key key, PendingEvent event) {
    }
}
