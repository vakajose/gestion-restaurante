package com.restaurant.app.core.lifecycle.api;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Acumulador mutable para construir el diagnóstico de impacto pre-vuelo entre módulos.
 */
public final class LifecycleImpactAccumulator {

    private final LifecycleEntityType entityType;
    private final UUID entityId;
    private final String entityName;
    private final LifecycleAction action;
    private final List<LifecycleBlockerDto> blockers = new ArrayList<>();
    private final Map<String, LifecycleDependencyDto> strictByKey = new LinkedHashMap<>();
    private final Map<String, LifecycleDependencyDto> compatibleByKey = new LinkedHashMap<>();
    private final Set<String> warnings = new LinkedHashSet<>();
    private final Map<LifecycleResolutionStrategy, LifecycleResolutionOptionDto> resolutions = new LinkedHashMap<>();
    private boolean hasLinkedInventory;
    private String linkedInventoryName;
    private final Map<String, Object> attributes = new LinkedHashMap<>();

    public LifecycleImpactAccumulator(
        LifecycleEntityType entityType,
        UUID entityId,
        String entityName,
        LifecycleAction action
    ) {
        this.entityType = entityType;
        this.entityId = entityId;
        this.entityName = entityName;
        this.action = action;
    }

    public void addBlocker(String code, String message) {
        blockers.add(new LifecycleBlockerDto(code, message));
    }

    public void addStrictDependent(
        String entityType,
        UUID entityId,
        String entityName,
        String reason,
        String suggestedResolution
    ) {
        String key = entityType + ":" + entityId;
        strictByKey.putIfAbsent(
            key,
            new LifecycleDependencyDto(entityType, entityId, entityName, LifecycleDependencySeverity.STRICT, reason, suggestedResolution)
        );
    }

    public void addCompatibleDependent(
        String entityType,
        UUID entityId,
        String entityName,
        String reason,
        String suggestedResolution
    ) {
        String key = entityType + ":" + entityId;
        if (!strictByKey.containsKey(key)) {
            compatibleByKey.putIfAbsent(
                key,
                new LifecycleDependencyDto(entityType, entityId, entityName, LifecycleDependencySeverity.COMPATIBLE, reason, suggestedResolution)
            );
        }
    }

    public void addWarning(String warning) {
        if (warning != null && !warning.isBlank()) {
            warnings.add(warning);
        }
    }

    public void addResolution(LifecycleResolutionOptionDto option) {
        if (option != null) {
            resolutions.putIfAbsent(option.strategy(), option);
        }
    }

    public void markLinkedInventory(String name) {
        this.hasLinkedInventory = true;
        if (name != null && !name.isBlank()) {
            this.linkedInventoryName = name;
        }
    }

    public void putAttribute(String key, Object value) {
        if (key != null && value != null) {
            attributes.put(key, value);
        }
    }

    public <T> T getAttribute(String key, Class<T> type) {
        Object val = attributes.get(key);
        return type.isInstance(val) ? type.cast(val) : null;
    }

    public boolean hasStrictDependents() {
        return !strictByKey.isEmpty();
    }

    public boolean hasCompatibleDependents() {
        return !compatibleByKey.isEmpty();
    }

    public LifecycleImpactDto build() {
        return new LifecycleImpactDto(
            entityType,
            entityId,
            entityName,
            action,
            blockers.isEmpty(),
            List.copyOf(blockers),
            List.copyOf(strictByKey.values()),
            List.copyOf(compatibleByKey.values()),
            List.copyOf(warnings),
            List.copyOf(resolutions.values()),
            hasLinkedInventory,
            linkedInventoryName
        );
    }
}
