package com.restaurant.app.core.recovery.api;

import java.util.Optional;
import java.util.UUID;

public interface ProcessRecovery {

    /**
     * Ejecuta el trabajo de un oyente. Si falla, lo registra para reintentarlo y propaga el error;
     * si termina, da por resuelto el fallo anterior en la misma transacción.
     */
    <E> void run(RecoverableListener<E> listener, E event, Runnable work);

    /** Regla guardada cuando el proceso falló por primera vez. Vacío si nunca falló. */
    Optional<String> policyAtFailure(String listenerId, UUID tenantId, UUID referenceId);

    /** El proceso ya no hace falta, por ejemplo porque la venta se anuló. */
    void settle(String listenerId, UUID tenantId, UUID referenceId);
}
