package com.restaurant.app.modules.subscriptions.internal;

import com.restaurant.app.modules.subscriptions.api.AccessCheckInRecordedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

@Service
class AccessLiveStreamService {

    private static final Logger log = LoggerFactory.getLogger(AccessLiveStreamService.class);

    private record Subscriber(UUID tenantId, UUID branchId, SseEmitter emitter) {
    }

    private final CopyOnWriteArrayList<Subscriber> subscribers = new CopyOnWriteArrayList<>();

    public SseEmitter subscribe(UUID tenantId, UUID branchId) {
        SseEmitter emitter = new SseEmitter(0L);
        Subscriber sub = new Subscriber(tenantId, branchId, emitter);
        subscribers.add(sub);

        emitter.onCompletion(() -> subscribers.remove(sub));
        emitter.onTimeout(() -> subscribers.remove(sub));
        emitter.onError(ex -> subscribers.remove(sub));

        try {
            emitter.send(SseEmitter.event().name("connected").data("{\"status\":\"connected\"}"));
        } catch (IOException ex) {
            subscribers.remove(sub);
            emitter.completeWithError(ex);
        }
        return emitter;
    }

    /**
     * Emite eventos SSE en memoria tras confirmar la transacción de check-in.
     * Usa {@code @EventListener} + {@code TransactionSynchronization} en lugar de
     * {@code @TransactionalEventListener} para evitar que Spring Modulith registre el stream
     * efímero en {@code event_publication} y abra una segunda conexión JDBC {@code REQUIRES_NEW}
     * en {@code afterCompletion} mientras la conexión externa aún no se libera al pool.
     */
    @EventListener
    public void onCheckInRecorded(AccessCheckInRecordedEvent event) {
        if (event == null) {
            return;
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    broadcast(event);
                }
            });
        } else {
            broadcast(event);
        }
    }

    private void broadcast(AccessCheckInRecordedEvent event) {
        for (Subscriber sub : subscribers) {
            if (!sub.tenantId().equals(event.tenantId())) {
                continue;
            }
            if (sub.branchId() != null && !sub.branchId().equals(event.branchId())) {
                continue;
            }
            try {
                sub.emitter().send(SseEmitter.event().name("checkin").data(event));
            } catch (IOException ex) {
                log.debug("Cerrando suscriptor SSE desconectado para tenant {}", event.tenantId());
                subscribers.remove(sub);
                try {
                    sub.emitter().complete();
                } catch (Exception ignored) {
                    // ignore
                }
            }
        }
    }

    @Scheduled(fixedRate = 25_000)
    public void sendHeartbeats() {
        for (Subscriber sub : subscribers) {
            try {
                sub.emitter().send(SseEmitter.event().comment("keepalive"));
            } catch (IOException ex) {
                subscribers.remove(sub);
            }
        }
    }
}
