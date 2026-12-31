package com.restaurant.app.core.recovery.internal.application;

import com.restaurant.app.core.recovery.internal.domain.RecoverableProcess;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RecoverableProcessStore {

    Optional<RecoverableProcess> find(String process, UUID tenantId, UUID referenceId);

    Optional<RecoverableProcess> findById(UUID id);

    List<RecoverableProcess> findDue(Instant now);

    RecoverableProcess add(RecoverableProcess process);

    /** Falso si otra instancia cambió el proceso desde que se leyó. */
    boolean replace(RecoverableProcess current, RecoverableProcess next);

    void resolve(String process, UUID tenantId, UUID referenceId, Instant now);
}
