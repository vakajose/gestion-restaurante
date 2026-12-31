package com.restaurant.app.modules.compensation.internal.domain;

/** Paso de la cadena que decide a qué disciplina cuenta un ingreso (especificación §3). */
public enum AttributionStep {
    OPERATOR_OVERRIDE,
    PREFERRED_SCHEDULE_MATCH,
    PRIORITY_CASCADE
}
