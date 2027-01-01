package com.restaurant.app.core.recovery.api;

import org.springframework.data.domain.Page;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface FailedProcessQueryApi {

    Page<FailedProcessDto> list(FailedProcessFilter filter, int page, int size);

    /** Los sin resolver de esas referencias, los más recientes primero. */
    List<FailedProcessDto> unresolvedOf(UUID tenantId, Set<String> processes, Collection<UUID> referenceIds);

    /** Reintenta ahora, sin reiniciar el contador de intentos. */
    FailedProcessDto retry(UUID id);
}
