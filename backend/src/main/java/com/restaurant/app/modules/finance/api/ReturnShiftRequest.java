package com.restaurant.app.modules.finance.api;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** @param kind cuadre que se devuelve: CASH (por defecto) o COUNTER */
public record ReturnShiftRequest(
    @Size(max = 1000, message = "El motivo no puede superar los 1000 caracteres")
    String reason,

    @Pattern(regexp = "CASH|COUNTER", message = "El cuadre debe ser CASH o COUNTER")
    String kind
) {}
