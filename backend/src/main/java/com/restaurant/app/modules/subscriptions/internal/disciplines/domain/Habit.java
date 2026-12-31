package com.restaurant.app.modules.subscriptions.internal.disciplines.domain;

import com.restaurant.app.core.common.exception.ValidationException;

import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/** Horario habitual de un contrato en una disciplina: un turno fijo o una franja propia. */
public record Habit(UUID disciplineId, UUID shiftTemplateId, LocalTime from, LocalTime to, int daysMask, UUID spaceId) {

    private static final List<String> CODES = List.of("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN");

    public Habit {
        if (disciplineId == null) {
            throw new ValidationException("El horario necesita una disciplina.");
        }
        if (shiftTemplateId == null && (from == null || to == null || !from.isBefore(to))) {
            throw new ValidationException("Elige un turno, o una franja cuya hora final sea posterior a la inicial.");
        }
    }

    /** Sin días, el horario vale todos. */
    public static int maskOf(List<String> codes) {
        int mask = 0;
        for (String code : codes == null ? List.<String>of() : codes) {
            int index = CODES.indexOf(code);
            if (index < 0) {
                throw new ValidationException("Día de la semana no reconocido.");
            }
            mask |= 1 << index;
        }
        return mask;
    }

    public List<String> dayCodes() {
        return CODES.stream().filter(code -> (daysMask & (1 << CODES.indexOf(code))) != 0).toList();
    }

}
