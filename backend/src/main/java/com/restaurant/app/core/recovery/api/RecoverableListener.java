package com.restaurant.app.core.recovery.api;

import java.util.function.Function;

/**
 * Oyente cuyos fallos se reintentan. Cada módulo declara los suyos como beans.
 *
 * @param id              el mismo de {@code @ApplicationModuleListener(id = …)}; no debe cambiar
 * @param policyAtFailure regla que se guarda con el primer fallo; devuelve nulo si no aplica
 */
public record RecoverableListener<E>(
    String id,
    Class<E> eventType,
    Function<E, ProcessSubject> subject,
    Function<E, String> policyAtFailure
) {
    public RecoverableListener(String id, Class<E> eventType, Function<E, ProcessSubject> subject) {
        this(id, eventType, subject, event -> null);
    }
}
