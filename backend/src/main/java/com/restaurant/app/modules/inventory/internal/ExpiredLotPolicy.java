package com.restaurant.app.modules.inventory.internal;

enum ExpiredLotPolicy {
    BLOCK_AUTO_DISPATCH,
    WARN_ONLY;

    static ExpiredLotPolicy fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            return BLOCK_AUTO_DISPATCH;
        }
        try {
            return valueOf(raw.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            return BLOCK_AUTO_DISPATCH;
        }
    }
}
