package com.restaurant.app.modules.scheduling.api;

public enum DisciplineMode {
    DIRECTED_CLASS("Clase dirigida"),
    OPEN_AREA("Área abierta");

    private final String displayName;

    DisciplineMode(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }
}
