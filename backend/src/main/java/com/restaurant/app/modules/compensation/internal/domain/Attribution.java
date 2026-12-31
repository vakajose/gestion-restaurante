package com.restaurant.app.modules.compensation.internal.domain;

import java.util.List;
import java.util.UUID;

/**
 * @param source cómo se resolvió; vacío si quedó pendiente de revisión
 */
public record Attribution(UUID checkInId, AttributionSource source, List<Credit> credits) {

    /**
     * @param shiftKeys turnos de la disciplina que cubren el ingreso; sin ninguno no se paga a nadie
     * @param duplicate marcado repetido dentro de la ventana: no vuelve a contar
     */
    public record Credit(UUID disciplineId, List<String> shiftKeys, boolean duplicate) {
    }
}
