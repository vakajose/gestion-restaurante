package com.restaurant.app.modules.company.api;

import com.restaurant.app.core.common.exception.ValidationException;

import java.util.Locale;

/**
 * Rubros de negocio soportados por el catalogo de plantillas de la plataforma.
 * En Sprint 8 solo RESTAURANT se encuentra productivo/habilitado; RETAIL y GYM figuran como COMING_SOON.
 */
public enum BusinessVertical {
    RESTAURANT(
        "Restaurante y Gastronomía",
        "Carta, menús del día, combos por categoría, recetas, modificadores y comandas.",
        true,
        false
    ),
    RETAIL(
        "Tienda / Retail",
        "Venta directa de productos por SKU, códigos de barras, packs y control directo de stock.",
        false,
        true
    ),
    GYM(
        "Gimnasio / Fitness",
        "Planes, membresías, control de acceso QR/CI, recepción en vivo y barra de suplementos.",
        true,
        false
    );

    private final String displayName;
    private final String description;
    private final boolean enabled;
    private final boolean comingSoon;

    BusinessVertical(String displayName, String description, boolean enabled, boolean comingSoon) {
        this.displayName = displayName;
        this.description = description;
        this.enabled = enabled;
        this.comingSoon = comingSoon;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public boolean isComingSoon() {
        return comingSoon;
    }

    public static BusinessVertical fromCode(String code) {
        if (code == null || code.isBlank()) {
            return RESTAURANT;
        }
        String normalized = code.trim().toUpperCase(Locale.ROOT);
        for (BusinessVertical v : values()) {
            if (v.name().equals(normalized)) {
                return v;
            }
        }
        throw new ValidationException("Rubro de negocio no reconocido: '" + code + "'");
    }
}
