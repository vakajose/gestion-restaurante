package com.restaurant.app.modules.staff.api;

public enum EngagementType {
    INTERNAL("Personal interno"),
    EXTERNAL_CONTRACTOR("Externo / Tercerizado");

    private final String displayName;

    EngagementType(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }
}
