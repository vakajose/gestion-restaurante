package com.restaurant.app.modules.compensation.api;

public enum SessionValuationBasis {
    EFFECTIVE_ATTENDANCES("Dividir entre asistencias válidas efectivas (prorrateado)"),
    ASSIGNED_CAPACITY("Dividir entre días o sesiones asignados al plan");

    private final String displayName;

    SessionValuationBasis(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }
}
