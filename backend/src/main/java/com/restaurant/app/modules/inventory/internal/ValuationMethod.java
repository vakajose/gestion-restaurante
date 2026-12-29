package com.restaurant.app.modules.inventory.internal;

enum ValuationMethod {
    WEIGHTED_AVERAGE,
    LOT_ACTUAL_COST;

    static ValuationMethod fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            return WEIGHTED_AVERAGE;
        }
        try {
            return valueOf(raw.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            return WEIGHTED_AVERAGE;
        }
    }
}
