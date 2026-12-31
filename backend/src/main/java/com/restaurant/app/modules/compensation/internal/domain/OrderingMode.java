package com.restaurant.app.modules.compensation.internal.domain;

/** Cómo desempata la cascada entre las disciplinas que aceptan la hora del ingreso. */
public enum OrderingMode {
    PLAN_PRIORITY_FIRST,
    CHRONOLOGICAL_ORDER
}
