package com.restaurant.app.modules.finance.internal.domain;

import com.restaurant.app.core.common.exception.ValidationException;

import java.util.Locale;

/** Cómo recibe el cliente su dinero. */
public enum RefundMethod {
    CASH, DIGITAL;

    public static RefundMethod parse(String value) {
        if (value == null || value.isBlank()) {
            return CASH;
        }
        return switch (value.trim().toUpperCase(Locale.ROOT)) {
            case "CASH" -> CASH;
            case "DIGITAL" -> DIGITAL;
            default -> throw new ValidationException("El medio de devolución debe ser efectivo o digital");
        };
    }
}
