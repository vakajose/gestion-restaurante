package com.restaurant.app.core.lifecycle.api;

import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface RecycleBinContributor {

    RecycleBinModule module();

    Set<LifecycleEntityType> supportedTypes();

    List<RecycleBinItemDto> listArchived(UUID tenantId, LifecycleEntityType typeFilter, String query);

    void restore(UUID tenantId, UUID actorId, String actorUsername, LifecycleEntityType entityType, UUID entityId);
}
