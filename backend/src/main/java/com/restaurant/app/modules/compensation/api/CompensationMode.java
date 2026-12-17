package com.restaurant.app.modules.compensation.api;

public enum CompensationMode {
    MANUAL_ONLY("Solo evidencia (decisión manual)"),
    FIXED_PERIOD("Fijo por período"),
    HOURLY("Por hora trabajada"),
    FIXED_PER_SHIFT("Fijo por turno / clase"),
    PER_ATTENDEE("Por asistente válido");

    private final String displayName;

    CompensationMode(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }
}
