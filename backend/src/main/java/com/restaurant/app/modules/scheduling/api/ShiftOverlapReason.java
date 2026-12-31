package com.restaurant.app.modules.scheduling.api;

/** Recurso que dos turnos con horarios cruzados no pueden compartir. */
public enum ShiftOverlapReason {
    COACH_CONFLICT,
    SPACE_CONFLICT
}
