package com.restaurant.app.core.lifecycle.api;

public enum LifecycleResolutionStrategy {
    PAUSE_STRICT_DEPENDENTS,
    PAUSE_ALL_DEPENDENTS,
    DETACH_AND_CONTINUE,
    REASSIGN_TO,
    KEEP_DEPENDENTS
}
