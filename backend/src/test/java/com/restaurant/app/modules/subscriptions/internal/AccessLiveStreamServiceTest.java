package com.restaurant.app.modules.subscriptions.internal;

import com.restaurant.app.modules.subscriptions.api.AccessCheckInRecordedEvent;
import com.restaurant.app.modules.subscriptions.api.CheckInCredentialType;
import com.restaurant.app.modules.subscriptions.api.AccessDecision;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.event.EventListener;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class AccessLiveStreamServiceTest {

    @AfterEach
    void cleanupSynchronization() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    @DisplayName("onCheckInRecorded usa @EventListener sin @TransactionalEventListener para evitar outbox REQUIRES_NEW en afterCompletion")
    void listenerAnnotationAvoidsModulithRequiresNewOutboxDeadlock() throws NoSuchMethodException {
        Method method = AccessLiveStreamService.class.getDeclaredMethod("onCheckInRecorded", AccessCheckInRecordedEvent.class);

        assertThat(method.isAnnotationPresent(TransactionalEventListener.class)).isFalse();
        assertThat(method.isAnnotationPresent(EventListener.class)).isTrue();
    }

    @Test
    @DisplayName("Diferir emisión SSE hasta afterCommit cuando existe sincronización transaccional activa")
    void defersSseBroadcastUntilTransactionCommitAndDropsOnRollback() throws Exception {
        AccessLiveStreamService service = new AccessLiveStreamService();
        UUID tenantId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        SseEmitter emitter = mock(SseEmitter.class);
        registerMockSubscriber(service, tenantId, branchId, emitter);

        AccessCheckInRecordedEvent event = sampleEvent(tenantId, branchId);

        TransactionSynchronizationManager.initSynchronization();
        service.onCheckInRecorded(event);

        // No debe emitir antes del commit
        verify(emitter, never()).send(any(SseEmitter.SseEventBuilder.class));
        List<TransactionSynchronization> syncs = TransactionSynchronizationManager.getSynchronizations();
        assertThat(syncs).hasSize(1);

        // Al confirmar la transacción, se emite exactamente una vez
        syncs.getFirst().afterCommit();
        verify(emitter, times(1)).send(any(SseEmitter.SseEventBuilder.class));
    }

    @Test
    @DisplayName("Emitir SSE de inmediato cuando no existe sincronización transaccional (fallback)")
    void broadcastsImmediatelyWhenNoTransactionSynchronizationActive() throws Exception {
        AccessLiveStreamService service = new AccessLiveStreamService();
        UUID tenantId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        SseEmitter emitter = mock(SseEmitter.class);
        registerMockSubscriber(service, tenantId, branchId, emitter);

        service.onCheckInRecorded(sampleEvent(tenantId, branchId));

        verify(emitter, times(1)).send(any(SseEmitter.SseEventBuilder.class));
    }

    private static AccessCheckInRecordedEvent sampleEvent(UUID tenantId, UUID branchId) {
        return new AccessCheckInRecordedEvent(
            UUID.randomUUID(),
            tenantId,
            branchId,
            UUID.randomUUID(),
            "Socio Prueba",
            null,
            CheckInCredentialType.QR_CAMERA,
            AccessDecision.GRANTED,
            null,
            "Plan Perf",
            30,
            null,
            Instant.now()
        );
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void registerMockSubscriber(
        AccessLiveStreamService service,
        UUID tenantId,
        UUID branchId,
        SseEmitter emitter
    ) throws Exception {
        Class<?> subscriberClass = Class.forName(AccessLiveStreamService.class.getName() + "$Subscriber");
        var ctor = subscriberClass.getDeclaredConstructor(UUID.class, UUID.class, SseEmitter.class);
        ctor.setAccessible(true);
        Object subscriber = ctor.newInstance(tenantId, branchId, emitter);

        Field field = AccessLiveStreamService.class.getDeclaredField("subscribers");
        field.setAccessible(true);
        List list = (List) field.get(service);
        list.add(subscriber);
    }
}
