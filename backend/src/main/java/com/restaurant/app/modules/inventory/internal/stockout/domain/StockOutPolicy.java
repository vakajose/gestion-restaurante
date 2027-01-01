package com.restaurant.app.modules.inventory.internal.stockout.domain;

import java.util.Locale;

/** Qué hace una venta cuando no hay stock (ADR-0045 §4.3). */
public enum StockOutPolicy {
    BLOCK,
    WARN_ALLOW,
    NOT_CONTROLLED;

    public static StockOutPolicy parse(String raw) {
        for (StockOutPolicy policy : values()) {
            if (raw != null && policy.name().equals(raw.trim().toUpperCase(Locale.ROOT))) {
                return policy;
            }
        }
        return WARN_ALLOW;
    }

    /** Gana lo más específico: el ajuste del producto sobre la política de la sucursal o la empresa. */
    public StockOutPolicy forProduct(Boolean productAllowsNegative) {
        if (productAllowsNegative == null) {
            return this;
        }
        return productAllowsNegative ? WARN_ALLOW : BLOCK;
    }

    public boolean allowsNegative() {
        return this == WARN_ALLOW;
    }

    public boolean controlsStock() {
        return this != NOT_CONTROLLED;
    }
}
