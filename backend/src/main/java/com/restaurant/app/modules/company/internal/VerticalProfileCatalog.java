package com.restaurant.app.modules.company.internal;

import com.restaurant.app.modules.company.api.BusinessVertical;
import com.restaurant.app.modules.company.api.VerticalCapabilitiesDto;
import com.restaurant.app.modules.company.api.VerticalProfileDto;
import com.restaurant.app.modules.company.api.VerticalTemplateOptionDto;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Component
class VerticalProfileCatalog {

    private static final VerticalProfileDto RESTAURANT_PROFILE = new VerticalProfileDto(
        BusinessVertical.RESTAURANT.name(),
        BusinessVertical.RESTAURANT.getDisplayName(),
        BusinessVertical.RESTAURANT.getDescription(),
        true,
        false,
        new VerticalCapabilitiesDto(true, true, true, true, true, true, true, false, false),
        Map.of(
            "sellableSingular", "Plato",
            "sellablePlural", "Platos",
            "catalogTitle", "Catálogo y Carta",
            "orderSlipLabel", "Comanda",
            "recipeLabel", "Receta",
            "ingredientPlural", "Insumos",
            "menuPlural", "Menús del Día",
            "branchManagementSection", "Gestión del Restaurante"
        ),
        "KITCHEN_PREP_CHECK",
        List.of(
            new VerticalTemplateOptionDto(
                "FAST_FOOD",
                "Comida Rápida / Pizzería",
                "Flujo ágil en mostrador, emisión rápida de comanda y control por porción.",
                List.of("Hamburguesa Clásica", "Pizza Personal", "Refresco 500ml", "Menú Express del Día"),
                false
            ),
            new VerticalTemplateOptionDto(
                "TRADITIONAL",
                "Restaurante a la Carta",
                "Atención tradicional en salón, platos fuertes, recetas detalladas y menú ejecutivo.",
                List.of("Sopa de Maní", "Bife Chorizo a la Carta", "Postre de la Casa", "Menú Ejecutivo del Día"),
                false
            ),
            new VerticalTemplateOptionDto(
                "CAFE",
                "Cafetería / Bar",
                "Cobro rápido en barra, bebidas calientes/frías, pastelería y snacks.",
                List.of("Café Especial Espresso", "Sándwich Gourmet", "Jugo Artesanal", "Carta de Temporada"),
                false
            ),
            new VerticalTemplateOptionDto(
                "EMPTY",
                "Empezar en Blanco (Vacía)",
                "Sin catálogo ni menús de ejemplo: construye tu propia estructura desde cero.",
                List.of(),
                true
            )
        )
    );

    private static final VerticalProfileDto RETAIL_PROFILE = new VerticalProfileDto(
        BusinessVertical.RETAIL.name(),
        BusinessVertical.RETAIL.getDisplayName(),
        BusinessVertical.RETAIL.getDescription(),
        false,
        true,
        new VerticalCapabilitiesDto(false, false, false, false, false, true, true, false, false),
        Map.of(
            "sellableSingular", "Producto",
            "sellablePlural", "Productos",
            "catalogTitle", "Catálogo de Productos",
            "orderSlipLabel", "Ticket de Venta",
            "recipeLabel", "Composición",
            "ingredientPlural", "Unidades",
            "menuPlural", "Listas de Precios",
            "branchManagementSection", "Gestión del Comercio"
        ),
        "RESTOCK_OR_DAMAGE",
        List.of()
    );

    private static final VerticalProfileDto GYM_PROFILE = new VerticalProfileDto(
        BusinessVertical.GYM.name(),
        BusinessVertical.GYM.getDisplayName(),
        BusinessVertical.GYM.getDescription(),
        true,
        false,
        new VerticalCapabilitiesDto(false, false, false, false, false, true, true, true, true),
        Map.of(
            "sellableSingular", "Plan / Producto",
            "sellablePlural", "Planes y Productos",
            "catalogTitle", "Planes y Tienda",
            "orderSlipLabel", "Comprobante",
            "recipeLabel", "Composición",
            "ingredientPlural", "Suplementos",
            "menuPlural", "Planes Vigentes",
            "branchManagementSection", "Gestión del Gimnasio"
        ),
        "NO_PHYSICAL_IMPACT",
        List.of(
            new VerticalTemplateOptionDto(
                "GYM_STANDARD",
                "Gimnasio / Club Fitness",
                "Planes de membresía (mensual/sesiones), directorio de socios QR/CI, recepción y barra de suplementos.",
                List.of("Mensualidad Full (Servicio)", "Pase Diario (Servicio)", "Agua Mineral 500ml", "Plan Mensual Full"),
                false
            ),
            new VerticalTemplateOptionDto(
                "EMPTY",
                "Empezar en Blanco (Vacía)",
                "Sin planes ni catálogo inicial: construye tu estructura de socios y membresías desde cero.",
                List.of(),
                true
            )
        )
    );

    List<VerticalProfileDto> listAll() {
        return List.of(RESTAURANT_PROFILE, RETAIL_PROFILE, GYM_PROFILE);
    }

    VerticalProfileDto resolve(String verticalCode) {
        BusinessVertical vertical = BusinessVertical.fromCode(verticalCode);
        return switch (vertical) {
            case RESTAURANT -> RESTAURANT_PROFILE;
            case RETAIL -> RETAIL_PROFILE;
            case GYM -> GYM_PROFILE;
        };
    }
}
