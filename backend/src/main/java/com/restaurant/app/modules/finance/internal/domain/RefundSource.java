package com.restaurant.app.modules.finance.internal.domain;

import com.restaurant.app.core.common.exception.ValidationException;

import java.util.Locale;

/** De dónde sale el dinero de una devolución (especificación §3.3). */
public enum RefundSource {
    /** Caja del turno abierto: resta del efectivo esperado. */
    DRAWER,
    /** Cuenta del negocio: salida digital del turno abierto. */
    BUSINESS_ACCOUNT,
    /** La asume el administrador fuera del sistema: no afecta ningún turno. */
    EXTERNAL,
    /** Devoluciones digitales anteriores a este registro. */
    NOT_RECORDED;

    /** En digital no hay valor por defecto: lo elige quien autoriza. */
    public static RefundSource of(RefundMethod method, String chosen) {
        if (method == RefundMethod.CASH) {
            return DRAWER;
        }
        return switch (chosen == null ? "" : chosen.trim().toUpperCase(Locale.ROOT)) {
            case "BUSINESS_ACCOUNT" -> BUSINESS_ACCOUNT;
            case "EXTERNAL" -> EXTERNAL;
            default -> throw new ValidationException(
                "Quien autoriza debe indicar de dónde sale el dinero de la devolución digital");
        };
    }
}
