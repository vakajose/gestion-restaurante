package com.restaurant.app.core.recovery.internal.application;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Eventos entregados a un oyente que todavía no los completó. */
public interface PendingEvents {

    List<PendingEvent> of(Set<String> listenerIds);

    void resubmit(Collection<UUID> publicationIds);

    record PendingEvent(UUID publicationId, String listenerId, String payload, boolean failed, Instant publishedAt) {
    }

    <E> E read(PendingEvent pending, Class<E> eventType);
}
