package com.restaurant.app.core.recovery.api;

import java.util.Set;
import java.util.UUID;

/** Un valor nulo o vacío no filtra. Sin {@code status} se listan los procesos sin resolver. */
public record FailedProcessFilter(UUID tenantId, UUID branchId, Set<String> processes, FailedProcessStatus status) {

    public FailedProcessFilter {
        processes = processes != null ? Set.copyOf(processes) : Set.of();
    }
}
