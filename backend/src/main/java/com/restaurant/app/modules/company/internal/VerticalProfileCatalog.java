package com.restaurant.app.modules.company.internal;

import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.modules.company.api.BusinessVertical;
import com.restaurant.app.modules.company.api.UpdateVerticalProfileRequest;
import com.restaurant.app.modules.company.api.VerticalCapabilitiesDto;
import com.restaurant.app.modules.company.api.VerticalMenuChildDto;
import com.restaurant.app.modules.company.api.VerticalMenuItemDto;
import com.restaurant.app.modules.company.api.VerticalMenuSectionDto;
import com.restaurant.app.modules.company.api.VerticalProfileDto;
import com.restaurant.app.modules.company.api.VerticalTemplateOptionDto;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
class VerticalProfileCatalog {

    private static final int MAX_ID_LENGTH = 80;
    private static final int MAX_LABEL_LENGTH = 120;
    private static final int MAX_SECTIONS = 12;
    private static final int MAX_ITEMS_PER_SECTION = 30;
    private static final int MAX_CHILDREN_PER_ITEM = 30;

    private static final Map<String, String> RESTAURANT_LABELS = Map.of(
        "sellableSingular", "Plato",
        "sellablePlural", "Platos",
        "catalogTitle", "Catálogo y Carta",
        "orderSlipLabel", "Comanda",
        "recipeLabel", "Receta",
        "ingredientPlural", "Insumos",
        "menuPlural", "Menús del Día",
        "branchManagementSection", "Gestión del Restaurante"
    );

    private static final Map<String, String> RETAIL_LABELS = Map.of(
        "sellableSingular", "Producto",
        "sellablePlural", "Productos",
        "catalogTitle", "Catálogo de Productos",
        "orderSlipLabel", "Ticket de Venta",
        "recipeLabel", "Composición",
        "ingredientPlural", "Unidades",
        "menuPlural", "Listas de Precios",
        "branchManagementSection", "Gestión del Comercio"
    );

    private static final Map<String, String> GYM_LABELS = Map.of(
        "sellableSingular", "Plan / Producto",
        "sellablePlural", "Planes y Productos",
        "catalogTitle", "Planes y Tienda",
        "orderSlipLabel", "Comprobante",
        "recipeLabel", "Composición",
        "ingredientPlural", "Suplementos",
        "menuPlural", "Planes Vigentes",
        "branchManagementSection", "Gestión del Gimnasio"
    );

    private static final VerticalProfileDto RESTAURANT_PROFILE = new VerticalProfileDto(
        BusinessVertical.RESTAURANT.name(),
        BusinessVertical.RESTAURANT.getDisplayName(),
        BusinessVertical.RESTAURANT.getDescription(),
        true,
        false,
        new VerticalCapabilitiesDto(true, true, true, true, true, true, true, false, false),
        RESTAURANT_LABELS,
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
        ),
        buildDefaultRestaurantMenuSections()
    );

    private static final VerticalProfileDto RETAIL_PROFILE = new VerticalProfileDto(
        BusinessVertical.RETAIL.name(),
        BusinessVertical.RETAIL.getDisplayName(),
        BusinessVertical.RETAIL.getDescription(),
        false,
        true,
        new VerticalCapabilitiesDto(false, false, false, false, false, true, true, false, false),
        RETAIL_LABELS,
        "RESTOCK_OR_DAMAGE",
        List.of(),
        buildDefaultMenuSections(RETAIL_LABELS)
    );

    private static final VerticalProfileDto GYM_PROFILE = new VerticalProfileDto(
        BusinessVertical.GYM.name(),
        BusinessVertical.GYM.getDisplayName(),
        BusinessVertical.GYM.getDescription(),
        true,
        false,
        new VerticalCapabilitiesDto(false, false, false, false, false, true, true, true, true),
        GYM_LABELS,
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
        ),
        buildDefaultGymMenuSections()
    );

    private final VerticalProfileConfigRepository repository;
    private final ProgramRegistryService programRegistryService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    VerticalProfileCatalog() {
        this.repository = null;
        this.programRegistryService = null;
    }

    @Autowired
    VerticalProfileCatalog(
        ObjectProvider<VerticalProfileConfigRepository> repositoryProvider,
        ObjectProvider<ProgramRegistryService> programRegistryProvider
    ) {
        this.repository = repositoryProvider != null ? repositoryProvider.getIfAvailable() : null;
        this.programRegistryService = programRegistryProvider != null ? programRegistryProvider.getIfAvailable() : null;
    }

    @Transactional(readOnly = true)
    List<VerticalProfileDto> listAll() {
        Map<String, VerticalProfileConfig> persistedByCode = new HashMap<>();
        if (repository != null) {
            for (VerticalProfileConfig config : repository.findAllByOrderBySortOrderAsc()) {
                persistedByCode.put(config.getCode(), config);
            }
        }
        List<VerticalProfileDto> result = new ArrayList<>();
        for (BusinessVertical vertical : BusinessVertical.values()) {
            VerticalProfileDto defaults = defaultFor(vertical);
            VerticalProfileConfig persisted = persistedByCode.get(vertical.name());
            VerticalProfileDto merged = persisted != null ? mergeWithPersisted(defaults, persisted) : defaults;
            result.add(enrichWithPrograms(merged));
        }
        return List.copyOf(result);
    }

    @Transactional(readOnly = true)
    VerticalProfileDto resolve(String verticalCode) {
        BusinessVertical vertical = BusinessVertical.fromCode(verticalCode);
        VerticalProfileDto defaults = defaultFor(vertical);
        if (repository == null) {
            return enrichWithPrograms(defaults);
        }
        VerticalProfileDto resolved = repository.findById(vertical.name())
            .map(persisted -> mergeWithPersisted(defaults, persisted))
            .orElse(defaults);
        return enrichWithPrograms(resolved);
    }

    @Transactional
    VerticalProfileDto updateProfile(String verticalCode, UpdateVerticalProfileRequest request) {
        if (request == null) {
            throw new ValidationException("El cuerpo de actualización del rubro no puede estar vacío.");
        }
        BusinessVertical vertical = BusinessVertical.fromCode(verticalCode);
        VerticalProfileDto current = resolve(vertical.name());
        VerticalProfileDto defaults = defaultFor(vertical);

        String displayName = sanitizeRequiredText(request.displayName(), "El nombre visible del rubro", MAX_LABEL_LENGTH);
        String description = sanitizeRequiredText(request.description(), "La descripción del rubro", 1000);
        boolean comingSoon = request.comingSoon() != null ? request.comingSoon() : current.comingSoon();
        boolean enabled = request.enabled() != null ? request.enabled() : current.enabled();
        if (comingSoon && enabled) {
            throw new ValidationException("Un rubro marcado como 'Próximamente' no puede figurar como habilitado al mismo tiempo.");
        }

        String cancellationPolicy = request.defaultCancellationPolicy() != null && !request.defaultCancellationPolicy().isBlank()
            ? request.defaultCancellationPolicy().trim()
            : current.defaultCancellationPolicy();

        VerticalCapabilitiesDto capabilities = request.capabilities() != null
            ? request.capabilities()
            : current.capabilities();

        Map<String, String> labels = sanitizeLabels(
            request.labels() != null ? request.labels() : current.labels(),
            defaults.labels()
        );

        List<VerticalMenuSectionDto> menuSections = request.menuSections() != null
            ? validateAndNormalizeMenu(request.menuSections())
            : current.menuSections();

        if (repository == null) {
            return enrichWithPrograms(new VerticalProfileDto(
                vertical.name(),
                displayName,
                description,
                enabled,
                comingSoon,
                capabilities,
                labels,
                cancellationPolicy,
                defaults.availableTemplates(),
                menuSections
            ));
        }

        VerticalProfileConfig entity = repository.findById(vertical.name())
            .orElseGet(() -> new VerticalProfileConfig(vertical.name(), vertical.ordinal() + 1));

        entity.setDisplayName(displayName);
        entity.setDescription(description);
        entity.setEnabled(enabled);
        entity.setComingSoon(comingSoon);
        entity.setSortOrder(vertical.ordinal() + 1);
        entity.setDefaultCancellationPolicy(cancellationPolicy);
        entity.setCapabilitiesJson(serializeJson(capabilities));
        entity.setLabelsJson(serializeJson(labels));
        entity.setMenuSectionsJson(serializeJson(menuSections));

        VerticalProfileConfig saved = repository.save(entity);
        return enrichWithPrograms(mergeWithPersisted(defaults, saved));
    }

    private VerticalProfileDto enrichWithPrograms(VerticalProfileDto profile) {
        BusinessVertical vertical = BusinessVertical.fromCode(profile.code());
        List<String> programCodes = programRegistryService != null
            ? programRegistryService.getVerticalProgramCodes(vertical.name())
            : ProgramRegistryService.defaultProgramsForVertical(vertical);
        VerticalCapabilitiesDto derivedCapabilities = ProgramRegistryService.deriveCapabilities(programCodes);
        return new VerticalProfileDto(
            profile.code(),
            profile.displayName(),
            profile.description(),
            profile.enabled(),
            profile.comingSoon(),
            derivedCapabilities,
            profile.labels(),
            profile.defaultCancellationPolicy(),
            profile.availableTemplates(),
            profile.menuSections(),
            programCodes
        );
    }

    @Transactional
    VerticalProfileDto resetMenu(String verticalCode) {
        BusinessVertical vertical = BusinessVertical.fromCode(verticalCode);
        VerticalProfileDto defaults = defaultFor(vertical);
        if (repository != null) {
            repository.findById(vertical.name()).ifPresent(existing -> {
                existing.setMenuSectionsJson(serializeJson(defaults.menuSections()));
                repository.save(existing);
            });
        }
        return resolve(vertical.name());
    }

    private VerticalProfileDto defaultFor(BusinessVertical vertical) {
        return switch (vertical) {
            case RESTAURANT -> RESTAURANT_PROFILE;
            case RETAIL -> RETAIL_PROFILE;
            case GYM -> GYM_PROFILE;
        };
    }

    private VerticalProfileDto mergeWithPersisted(VerticalProfileDto defaults, VerticalProfileConfig config) {
        VerticalCapabilitiesDto capabilities = parseCapabilities(config.getCapabilitiesJson(), defaults.capabilities());
        Map<String, String> labels = parseLabels(config.getLabelsJson(), defaults.labels());
        List<VerticalMenuSectionDto> menuSections = parseMenuSections(config.getMenuSectionsJson(), defaults.menuSections());

        return new VerticalProfileDto(
            defaults.code(),
            config.getDisplayName() != null && !config.getDisplayName().isBlank()
                ? config.getDisplayName()
                : defaults.displayName(),
            config.getDescription() != null && !config.getDescription().isBlank()
                ? config.getDescription()
                : defaults.description(),
            config.isEnabled(),
            config.isComingSoon(),
            capabilities,
            labels,
            config.getDefaultCancellationPolicy() != null && !config.getDefaultCancellationPolicy().isBlank()
                ? config.getDefaultCancellationPolicy()
                : defaults.defaultCancellationPolicy(),
            defaults.availableTemplates(),
            menuSections
        );
    }

    List<VerticalMenuSectionDto> validateAndNormalizeMenu(List<VerticalMenuSectionDto> rawSections) {
        if (rawSections.size() > MAX_SECTIONS) {
            throw new ValidationException("El menú admite como máximo " + MAX_SECTIONS + " secciones.");
        }
        Set<String> seenSectionIds = new HashSet<>();
        Set<String> seenItemIds = new HashSet<>();
        Set<String> seenChildIds = new HashSet<>();
        List<VerticalMenuSectionDto> normalizedSections = new ArrayList<>(rawSections.size());

        for (VerticalMenuSectionDto section : rawSections) {
            if (section == null) {
                throw new ValidationException("Sección de menú nula no permitida.");
            }
            String sectionId = sanitizeRequiredText(section.id(), "El ID de sección", MAX_ID_LENGTH);
            if (!seenSectionIds.add(sectionId)) {
                throw new ValidationException("ID de sección duplicado en el menú: '" + sectionId + "'.");
            }
            String caption = sanitizeRequiredText(section.caption(), "El título de sección", MAX_LABEL_LENGTH);
            boolean sectionVisible = section.visible() == null || section.visible();

            List<VerticalMenuItemDto> rawItems = section.items() != null ? section.items() : List.of();
            if (rawItems.size() > MAX_ITEMS_PER_SECTION) {
                throw new ValidationException("Cada sección admite como máximo " + MAX_ITEMS_PER_SECTION + " ítems.");
            }
            List<VerticalMenuItemDto> normalizedItems = new ArrayList<>(rawItems.size());

            for (VerticalMenuItemDto item : rawItems) {
                if (item == null) {
                    throw new ValidationException("Ítem de menú nulo no permitido.");
                }
                String itemId = sanitizeRequiredText(item.id(), "El ID de ítem/grupo", MAX_ID_LENGTH);
                if (!seenItemIds.add(itemId)) {
                    throw new ValidationException("ID de ítem/grupo duplicado en el menú: '" + itemId + "'.");
                }
                String itemLabel = sanitizeRequiredText(item.label(), "El título del grupo/ítem '" + itemId + "'", MAX_LABEL_LENGTH);
                String shortLabel = item.shortLabel() != null && !item.shortLabel().isBlank()
                    ? sanitizeRequiredText(item.shortLabel(), "La etiqueta corta de '" + itemId + "'", 40)
                    : deriveShortLabel(itemLabel);
                String icon = item.icon() != null && !item.icon().isBlank() ? item.icon().trim() : "list";
                String route = sanitizeOptionalRoute(item.route(), itemId);
                String testId = item.testId() != null && !item.testId().isBlank() ? item.testId().trim() : "nav-" + itemId;

                List<VerticalMenuChildDto> rawChildren = item.children() != null ? item.children() : List.of();
                if (rawChildren.size() > MAX_CHILDREN_PER_ITEM) {
                    throw new ValidationException("El grupo '" + itemLabel + "' admite como máximo " + MAX_CHILDREN_PER_ITEM + " sub-ítems.");
                }
                List<VerticalMenuChildDto> normalizedChildren = new ArrayList<>(rawChildren.size());

                for (VerticalMenuChildDto child : rawChildren) {
                    if (child == null) {
                        throw new ValidationException("Sub-ítem de menú nulo no permitido.");
                    }
                    String childId = sanitizeRequiredText(child.id(), "El ID del sub-ítem", MAX_ID_LENGTH);
                    if (!seenChildIds.add(childId)) {
                        throw new ValidationException("ID de sub-ítem duplicado en el menú: '" + childId + "'.");
                    }
                    String childLabel = sanitizeRequiredText(child.label(), "El título del sub-ítem '" + childId + "'", MAX_LABEL_LENGTH);
                    String childRoute = sanitizeRequiredRoute(child.route(), childId);
                    String childTestId = child.testId() != null && !child.testId().isBlank()
                        ? child.testId().trim()
                        : "nav-" + childId;

                    normalizedChildren.add(new VerticalMenuChildDto(
                        childId,
                        childLabel,
                        childRoute,
                        sanitizeQueryParams(child.queryParams()),
                        childTestId,
                        Boolean.TRUE.equals(child.exactRoute()),
                        child.visible() == null || child.visible(),
                        trimToNull(child.requiredCapability()),
                        sanitizeStringList(child.permissions()),
                        sanitizeStringList(child.anyPermissions()),
                        sanitizeStringList(child.roles()),
                        trimToNull(child.programCode())
                    ));
                }

                normalizedItems.add(new VerticalMenuItemDto(
                    itemId,
                    itemLabel,
                    shortLabel,
                    icon,
                    route,
                    sanitizeQueryParams(item.queryParams()),
                    testId,
                    Boolean.TRUE.equals(item.exactRoute()),
                    Boolean.TRUE.equals(item.defaultExpanded()),
                    item.visible() == null || item.visible(),
                    trimToNull(item.requiredCapability()),
                    sanitizeStringList(item.permissions()),
                    sanitizeStringList(item.anyPermissions()),
                    sanitizeStringList(item.roles()),
                    normalizedChildren,
                    trimToNull(item.programCode())
                ));
            }

            normalizedSections.add(new VerticalMenuSectionDto(
                sectionId,
                caption,
                sectionVisible,
                normalizedItems
            ));
        }

        return List.copyOf(normalizedSections);
    }

    private String sanitizeRequiredText(String raw, String fieldLabel, int maxLen) {
        if (raw == null || raw.isBlank()) {
            throw new ValidationException(fieldLabel + " es obligatorio.");
        }
        String trimmed = raw.trim();
        if (trimmed.length() > maxLen) {
            throw new ValidationException(fieldLabel + " supera el máximo de " + maxLen + " caracteres.");
        }
        return trimmed;
    }

    private String sanitizeOptionalRoute(String route, String itemId) {
        if (route == null || route.isBlank()) {
            return null;
        }
        String trimmed = route.trim();
        if (!trimmed.startsWith("/")) {
            throw new ValidationException("La ruta de '" + itemId + "' debe iniciar con '/'.");
        }
        return trimmed;
    }

    private String sanitizeRequiredRoute(String route, String childId) {
        String resolved = sanitizeOptionalRoute(route, childId);
        if (resolved == null) {
            throw new ValidationException("La ruta del sub-ítem '" + childId + "' es obligatoria.");
        }
        return resolved;
    }

    private Map<String, String> sanitizeQueryParams(Map<String, String> raw) {
        if (raw == null || raw.isEmpty()) {
            return Map.of();
        }
        Map<String, String> clean = new LinkedHashMap<>();
        for (Map.Entry<String, String> entry : raw.entrySet()) {
            if (entry.getKey() != null && !entry.getKey().isBlank() && entry.getValue() != null) {
                clean.put(entry.getKey().trim(), entry.getValue().trim());
            }
        }
        return Map.copyOf(clean);
    }

    private List<String> sanitizeStringList(List<String> raw) {
        if (raw == null || raw.isEmpty()) {
            return List.of();
        }
        return raw.stream()
            .filter(val -> val != null && !val.isBlank())
            .map(String::trim)
            .toList();
    }

    private Map<String, String> sanitizeLabels(Map<String, String> raw, Map<String, String> defaults) {
        Map<String, String> merged = new LinkedHashMap<>(defaults);
        if (raw != null) {
            for (Map.Entry<String, String> entry : raw.entrySet()) {
                if (entry.getKey() != null && !entry.getKey().isBlank()
                    && entry.getValue() != null && !entry.getValue().isBlank()) {
                    merged.put(entry.getKey().trim(), entry.getValue().trim());
                }
            }
        }
        return Map.copyOf(merged);
    }

    private String deriveShortLabel(String label) {
        String firstWord = label.trim().split("\\s+")[0];
        return firstWord.length() > 14 ? firstWord.substring(0, 14) : firstWord;
    }

    private String trimToNull(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return raw.trim();
    }

    private VerticalCapabilitiesDto parseCapabilities(String json, VerticalCapabilitiesDto fallback) {
        if (json == null || json.isBlank()) {
            return fallback;
        }
        try {
            VerticalCapabilitiesDto parsed = objectMapper.readValue(json, VerticalCapabilitiesDto.class);
            return parsed != null ? parsed : fallback;
        } catch (Exception _) {
            return fallback;
        }
    }

    private Map<String, String> parseLabels(String json, Map<String, String> fallback) {
        if (json == null || json.isBlank()) {
            return fallback;
        }
        try {
            Map<String, String> parsed = objectMapper.readValue(json, new TypeReference<Map<String, String>>() {});
            return parsed != null && !parsed.isEmpty() ? sanitizeLabels(parsed, fallback) : fallback;
        } catch (Exception _) {
            return fallback;
        }
    }

    private List<VerticalMenuSectionDto> parseMenuSections(String json, List<VerticalMenuSectionDto> fallback) {
        if (json == null || json.isBlank()) {
            return fallback;
        }
        try {
            List<VerticalMenuSectionDto> parsed = objectMapper.readValue(
                json,
                new TypeReference<List<VerticalMenuSectionDto>>() {}
            );
            return parsed != null && !parsed.isEmpty() ? List.copyOf(parsed) : fallback;
        } catch (Exception _) {
            return fallback;
        }
    }

    private String serializeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception ex) {
            throw new ValidationException("No se pudo serializar la configuración del rubro: " + ex.getMessage());
        }
    }

    private static List<VerticalMenuSectionDto> buildDefaultRestaurantMenuSections() {
        return List.of(
            new VerticalMenuSectionDto(
                "daily-ops",
                "Ventas",
                true,
                List.of(
                    new VerticalMenuItemDto(
                        "pos",
                        "Punto de Venta",
                        "POS",
                        "pos-terminal",
                        "/pos",
                        Map.of(),
                        "nav-pos",
                        false,
                        false,
                        true,
                        null,
                        List.of("pos:access"),
                        List.of(),
                        List.of(),
                        List.of(),
                        "POS_TERMINAL"
                    ),
                    new VerticalMenuItemDto(
                        "cash-control",
                        "Control de Caja",
                        "Caja",
                        "wallet-money",
                        "/cash-control",
                        Map.of(),
                        "nav-cash-control",
                        false,
                        false,
                        true,
                        null,
                        List.of("finance:shifts"),
                        List.of(),
                        List.of(),
                        List.of(),
                        "CASH_CONTROL"
                    ),
                    new VerticalMenuItemDto(
                        "finance",
                        "Finanzas y Arqueos",
                        "Finanzas",
                        "chart-square",
                        "/finance",
                        Map.of(),
                        "nav-finance",
                        false,
                        false,
                        true,
                        null,
                        List.of(),
                        List.of(
                            "finance:reports",
                            "finance:shifts_supervisor",
                            "finance:expenses_approve",
                            "reports:view"
                        ),
                        List.of(),
                        List.of(),
                        "FINANCE_REPORTS"
                    ),
                    new VerticalMenuItemDto(
                        "reports-center",
                        "Centro de Reportes",
                        "Reportes",
                        "pie-chart",
                        "/reports",
                        Map.of(),
                        "nav-reports",
                        false,
                        false,
                        true,
                        null,
                        List.of(),
                        List.of("reports:view", "access:logs_read", "coaches:read", "inventory:read"),
                        List.of(),
                        List.of(),
                        "REPORTS_CENTER"
                    )
                )
            ),
            new VerticalMenuSectionDto(
                "section-1",
                "Stock e Inventario",
                true,
                List.of(
                    new VerticalMenuItemDto(
                        "catalog",
                        "Catálogo",
                        "Catálogo",
                        "chef-hat",
                        "/catalog",
                        Map.of(),
                        "nav-catalog",
                        false,
                        true,
                        true,
                        null,
                        List.of(),
                        List.of(),
                        List.of("ADMIN_TENANT", "BRANCH_MANAGER", "SUPERADMIN"),
                        List.of(
                            new VerticalMenuChildDto(
                                "catalog-dishes",
                                "Platos y Productos",
                                "/catalog",
                                Map.of("tab", "dishes"),
                                "nav-catalog-dishes",
                                false,
                                true,
                                null,
                                List.of(),
                                List.of(),
                                List.of(),
                                "CATALOG_ITEMS"
                            ),
                            new VerticalMenuChildDto(
                                "catalog-categories",
                                "Categorías",
                                "/catalog",
                                Map.of("tab", "categories"),
                                "nav-catalog-categories",
                                false,
                                true,
                                null,
                                List.of(),
                                List.of(),
                                List.of(),
                                "CATALOG_CATEGORIES"
                            ),
                            new VerticalMenuChildDto(
                                "catalog-menus",
                                "Menús",
                                "/catalog",
                                Map.of("tab", "menus"),
                                "nav-catalog-menus",
                                false,
                                true,
                                "hasDailyMenus",
                                List.of(),
                                List.of(),
                                List.of(),
                                "CATALOG_MENUS"
                            ),
                            new VerticalMenuChildDto(
                                "catalog-combos",
                                "Combos",
                                "/catalog",
                                Map.of("tab", "combos"),
                                "nav-catalog-combos",
                                false,
                                true,
                                null,
                                List.of(),
                                List.of(),
                                List.of(),
                                "CATALOG_COMBOS"
                            ),
                            new VerticalMenuChildDto(
                                "catalog-modifiers",
                                "Complementos",
                                "/catalog",
                                Map.of("tab", "modifiers"),
                                "nav-catalog-modifiers",
                                false,
                                true,
                                "hasModifiers",
                                List.of(),
                                List.of(),
                                List.of(),
                                "CATALOG_MODIFIERS"
                            ),
                            new VerticalMenuChildDto(
                                "catalog-ingredients",
                                "Materias Primas",
                                "/catalog",
                                Map.of("tab", "ingredients"),
                                "nav-catalog-ingredients",
                                false,
                                true,
                                "hasRecipes",
                                List.of(),
                                List.of(),
                                List.of(),
                                "CATALOG_RECIPES"
                            ),
                            new VerticalMenuChildDto(
                                "catalog-rules",
                                "Reglas Automáticas",
                                "/catalog",
                                Map.of("tab", "rules"),
                                "nav-catalog-rules",
                                false,
                                true,
                                null,
                                List.of(),
                                List.of(),
                                List.of(),
                                "CATALOG_RULES"
                            )
                        ),
                        "CATALOG_ITEMS"
                    ),
                    new VerticalMenuItemDto(
                        "inventory",
                        "Inventario y Kardex",
                        "Inventario",
                        "box-minimalistic",
                        "/inventory",
                        Map.of(),
                        "nav-inventory",
                        false,
                        false,
                        true,
                        null,
                        List.of("inventory:read"),
                        List.of(),
                        List.of(),
                        List.of(
                            new VerticalMenuChildDto(
                                "inventory-stock",
                                "Stock Actual",
                                "/inventory",
                                Map.of("tab", "stock"),
                                "nav-inventory-stock",
                                false,
                                true,
                                null,
                                List.of(),
                                List.of(),
                                List.of(),
                                "INVENTORY_STOCK"
                            ),
                            new VerticalMenuChildDto(
                                "inventory-batch-load",
                                "Cargar Compra / Lotes",
                                "/inventory",
                                Map.of("tab", "batch-load"),
                                "nav-inventory-batch-load",
                                false,
                                true,
                                null,
                                List.of(),
                                List.of(),
                                List.of(),
                                "INVENTORY_BATCH_LOAD"
                            ),
                            new VerticalMenuChildDto(
                                "inventory-batch-history",
                                "Bitácora de Lotes",
                                "/inventory",
                                Map.of("tab", "batch-history"),
                                "nav-inventory-batch-history",
                                false,
                                true,
                                null,
                                List.of(),
                                List.of(),
                                List.of(),
                                "INVENTORY_BATCH_HISTORY"
                            ),
                            new VerticalMenuChildDto(
                                "inventory-kardex",
                                "Movimientos y Kardex",
                                "/inventory",
                                Map.of("tab", "kardex"),
                                "nav-inventory-kardex",
                                false,
                                true,
                                null,
                                List.of(),
                                List.of(),
                                List.of(),
                                "INVENTORY_KARDEX"
                            )
                        ),
                        "INVENTORY_STOCK"
                    )
                )
            ),
            new VerticalMenuSectionDto(
                "admin",
                "Administración",
                true,
                List.of(
                    new VerticalMenuItemDto(
                        "company",
                        "Empresa y Sucursales",
                        "Empresa",
                        "buildings-2",
                        "/company",
                        Map.of(),
                        "nav-company",
                        false,
                        false,
                        true,
                        null,
                        List.of("company:read"),
                        List.of(),
                        List.of(),
                        List.of(),
                        "COMPANY_BRANCHES"
                    ),
                    new VerticalMenuItemDto(
                        "team-security",
                        "Equipo y Seguridad",
                        "Equipo",
                        "users-group",
                        null,
                        Map.of(),
                        "nav-team-group",
                        false,
                        true,
                        true,
                        null,
                        List.of(),
                        List.of("users:read", "roles:manage"),
                        List.of("ADMIN_TENANT", "SUPERADMIN"),
                        List.of(
                            new VerticalMenuChildDto(
                                "users",
                                "Gestión de Personal",
                                "/users",
                                Map.of(),
                                "nav-users",
                                true,
                                true,
                                null,
                                List.of("users:read"),
                                List.of(),
                                List.of(),
                                "USERS_MANAGEMENT"
                            ),
                            new VerticalMenuChildDto(
                                "roles",
                                "Roles y Privilegios",
                                "/users/roles",
                                Map.of(),
                                "nav-roles",
                                false,
                                true,
                                null,
                                List.of(),
                                List.of("users:read", "roles:manage"),
                                List.of("ADMIN_TENANT", "SUPERADMIN"),
                                "ROLES_PRIVILEGES"
                            )
                        ),
                        "USERS_MANAGEMENT"
                    ),
                    new VerticalMenuItemDto(
                        "system-config",
                        "Configuración",
                        "Config.",
                        "settings",
                        null,
                        Map.of(),
                        "nav-config-group",
                        false,
                        true,
                        true,
                        null,
                        List.of("settings:read"),
                        List.of(),
                        List.of("ADMIN_TENANT", "BRANCH_MANAGER", "SUPERADMIN"),
                        List.of(
                            new VerticalMenuChildDto(
                                "parameters",
                                "Parámetros del Sistema",
                                "/settings/parameters",
                                Map.of(),
                                "nav-parameters",
                                false,
                                true,
                                null,
                                List.of(),
                                List.of(),
                                List.of(),
                                "SETTINGS_PARAMETERS"
                            ),
                            new VerticalMenuChildDto(
                                "reporting",
                                "Reportería y Comprobantes",
                                "/settings/reporting",
                                Map.of(),
                                "nav-reporting",
                                false,
                                true,
                                null,
                                List.of(),
                                List.of(),
                                List.of(),
                                "SETTINGS_REPORTING"
                            )
                        ),
                        "SETTINGS_PARAMETERS"
                    )
                )
            ),
            new VerticalMenuSectionDto(
                "help-support",
                "Ayuda y Documentación",
                true,
                List.of(
                    new VerticalMenuItemDto(
                        "help-wiki",
                        "Centro de Ayuda / Wiki",
                        "Wiki",
                        "book-open",
                        "/help/wiki",
                        Map.of(),
                        "nav-help-wiki",
                        false,
                        false,
                        true,
                        null,
                        List.of(),
                        List.of(),
                        List.of(),
                        List.of(),
                        "HELP_WIKI"
                    )
                )
            )
        );
    }

    private static List<VerticalMenuSectionDto> buildDefaultMenuSections(Map<String, String> labels) {
        String sellablePlural = labels.getOrDefault("sellablePlural", "Platos");
        String menuPlural = labels.getOrDefault("menuPlural", "Menús del Día");
        String ingredientPlural = labels.getOrDefault("ingredientPlural", "Insumos");
        String branchMgmtCaption = labels.getOrDefault("branchManagementSection", "Gestión del Restaurante");

        return List.of(
            new VerticalMenuSectionDto(
                "daily-ops",
                "Operaciones Diarias",
                true,
                List.of(
                    new VerticalMenuItemDto(
                        "pos",
                        "Punto de Venta (POS)",
                        "POS",
                        "pos-terminal",
                        "/pos",
                        Map.of(),
                        "nav-pos",
                        false,
                        false,
                        true,
                        null,
                        List.of("pos:access"),
                        List.of(),
                        List.of(),
                        List.of(),
                        "POS_TERMINAL"
                    ),
                    new VerticalMenuItemDto(
                        "cash-control",
                        "Control de Caja",
                        "Caja",
                        "wallet-money",
                        "/cash-control",
                        Map.of(),
                        "nav-cash-control",
                        false,
                        false,
                        true,
                        null,
                        List.of("finance:shifts"),
                        List.of(),
                        List.of(),
                        List.of(),
                        "CASH_CONTROL"
                    ),
                    new VerticalMenuItemDto(
                        "customers",
                        "Clientes",
                        "Clientes",
                        "id-card",
                        "/customers",
                        Map.of(),
                        "nav-customers",
                        false,
                        false,
                        true,
                        "hasCustomers",
                        List.of("customers:read"),
                        List.of(),
                        List.of(),
                        List.of(),
                        "CRM_CUSTOMERS"
                    ),
                    new VerticalMenuItemDto(
                        "gym-reception",
                        "Recepción y Vigencias",
                        "Recepción",
                        "how-to-reg",
                        "/subscriptions/reception",
                        Map.of(),
                        "nav-gym-reception",
                        false,
                        false,
                        true,
                        "hasSubscriptions",
                        List.of(),
                        List.of("subscriptions:read", "access:checkin"),
                        List.of(),
                        List.of(),
                        "ACCESS_RECEPTION"
                    ),
                    new VerticalMenuItemDto(
                        "gym-plans",
                        "Planes y Triggers",
                        "Planes",
                        "fitness",
                        "/subscriptions/plans",
                        Map.of(),
                        "nav-gym-plans",
                        false,
                        false,
                        true,
                        "hasSubscriptions",
                        List.of("subscription_plans:read"),
                        List.of(),
                        List.of(),
                        List.of(),
                        "SUBSCRIPTIONS_PLANS"
                    ),
                    new VerticalMenuItemDto(
                        "gym-coaches",
                        "Coaches y Comisiones",
                        "Coaches",
                        "users-group",
                        "/coaches",
                        Map.of(),
                        "nav-gym-coaches",
                        false,
                        false,
                        true,
                        "hasSubscriptions",
                        List.of(),
                        List.of("coaches:read", "coaches:write"),
                        List.of(),
                        List.of(),
                        "COACHES_MANAGEMENT"
                    ),
                    new VerticalMenuItemDto(
                        "gym-kiosk",
                        "Kiosco de Acceso",
                        "Kiosco",
                        "qr-code",
                        "/subscriptions/kiosk",
                        Map.of(),
                        "nav-gym-kiosk",
                        false,
                        false,
                        true,
                        "hasAccessControl",
                        List.of("access:checkin_kiosk"),
                        List.of(),
                        List.of(),
                        List.of(),
                        "ACCESS_KIOSK"
                    )
                )
            ),
            new VerticalMenuSectionDto(
                "branch-mgmt",
                branchMgmtCaption,
                true,
                List.of(
                    new VerticalMenuItemDto(
                        "catalog",
                        "Catálogo",
                        "Catálogo",
                        "chef-hat",
                        "/catalog",
                        Map.of(),
                        "nav-catalog",
                        false,
                        false,
                        true,
                        null,
                        List.of(),
                        List.of("catalog:read", "catalog:write", "inventory:read"),
                        List.of("ADMIN_TENANT", "BRANCH_MANAGER", "SUPERADMIN"),
                        List.of(
                            new VerticalMenuChildDto(
                                "catalog-dishes",
                                sellablePlural,
                                "/catalog",
                                Map.of("tab", "dishes"),
                                "nav-catalog-dishes",
                                false,
                                true,
                                null,
                                List.of(),
                                List.of(),
                                List.of(),
                                "CATALOG_ITEMS"
                            ),
                            new VerticalMenuChildDto(
                                "catalog-menus",
                                menuPlural,
                                "/catalog",
                                Map.of("tab", "menus"),
                                "nav-catalog-menus",
                                false,
                                true,
                                "hasDailyMenus",
                                List.of(),
                                List.of(),
                                List.of(),
                                "CATALOG_MENUS"
                            ),
                            new VerticalMenuChildDto(
                                "catalog-combos",
                                "Combos",
                                "/catalog",
                                Map.of("tab", "combos"),
                                "nav-catalog-combos",
                                false,
                                true,
                                null,
                                List.of(),
                                List.of(),
                                List.of(),
                                "CATALOG_COMBOS"
                            ),
                            new VerticalMenuChildDto(
                                "catalog-modifiers",
                                "Complementos",
                                "/catalog",
                                Map.of("tab", "modifiers"),
                                "nav-catalog-modifiers",
                                false,
                                true,
                                "hasModifiers",
                                List.of(),
                                List.of(),
                                List.of(),
                                "CATALOG_MODIFIERS"
                            ),
                            new VerticalMenuChildDto(
                                "catalog-categories",
                                "Categorías",
                                "/catalog",
                                Map.of("tab", "categories"),
                                "nav-catalog-categories",
                                false,
                                true,
                                null,
                                List.of(),
                                List.of(),
                                List.of(),
                                "CATALOG_CATEGORIES"
                            ),
                            new VerticalMenuChildDto(
                                "catalog-ingredients",
                                ingredientPlural,
                                "/catalog",
                                Map.of("tab", "ingredients"),
                                "nav-catalog-ingredients",
                                false,
                                true,
                                "hasRecipes",
                                List.of(),
                                List.of(),
                                List.of(),
                                "CATALOG_RECIPES"
                            ),
                            new VerticalMenuChildDto(
                                "catalog-rules",
                                "Reglas de Precios",
                                "/catalog",
                                Map.of("tab", "rules"),
                                "nav-catalog-rules",
                                false,
                                true,
                                null,
                                List.of(),
                                List.of(),
                                List.of(),
                                "CATALOG_RULES"
                            )
                        ),
                        "CATALOG_ITEMS"
                    ),
                    new VerticalMenuItemDto(
                        "inventory",
                        "Inventario y Kardex",
                        "Inventario",
                        "box-minimalistic",
                        "/inventory",
                        Map.of(),
                        "nav-inventory",
                        false,
                        false,
                        true,
                        null,
                        List.of("inventory:read"),
                        List.of(),
                        List.of(),
                        List.of(
                            new VerticalMenuChildDto(
                                "inventory-stock",
                                "Stock Actual",
                                "/inventory",
                                Map.of("tab", "stock"),
                                "nav-inventory-stock",
                                false,
                                true,
                                null,
                                List.of(),
                                List.of(),
                                List.of(),
                                "INVENTORY_STOCK"
                            ),
                            new VerticalMenuChildDto(
                                "inventory-batch-load",
                                "Cargar Compra / Lotes",
                                "/inventory",
                                Map.of("tab", "batch-load"),
                                "nav-inventory-batch-load",
                                false,
                                true,
                                null,
                                List.of(),
                                List.of(),
                                List.of(),
                                "INVENTORY_BATCH_LOAD"
                            ),
                            new VerticalMenuChildDto(
                                "inventory-batch-history",
                                "Bitácora de Lotes",
                                "/inventory",
                                Map.of("tab", "batch-history"),
                                "nav-inventory-batch-history",
                                false,
                                true,
                                null,
                                List.of(),
                                List.of(),
                                List.of(),
                                "INVENTORY_BATCH_HISTORY"
                            ),
                            new VerticalMenuChildDto(
                                "inventory-kardex",
                                "Movimientos y Kardex",
                                "/inventory",
                                Map.of("tab", "kardex"),
                                "nav-inventory-kardex",
                                false,
                                true,
                                null,
                                List.of(),
                                List.of(),
                                List.of(),
                                "INVENTORY_KARDEX"
                            )
                        ),
                        "INVENTORY_STOCK"
                    ),
                    new VerticalMenuItemDto(
                        "finance",
                        "Finanzas y Arqueos",
                        "Finanzas",
                        "chart-square",
                        "/finance",
                        Map.of(),
                        "nav-finance",
                        false,
                        false,
                        true,
                        null,
                        List.of(),
                        List.of(
                            "finance:reports",
                            "finance:shifts_supervisor",
                            "finance:expenses_approve",
                            "reports:view"
                        ),
                        List.of(),
                        List.of(),
                        "FINANCE_REPORTS"
                    ),
                    new VerticalMenuItemDto(
                        "reports-center",
                        "Centro de Reportes",
                        "Reportes",
                        "pie-chart",
                        "/reports",
                        Map.of(),
                        "nav-reports",
                        false,
                        false,
                        true,
                        null,
                        List.of(),
                        List.of("reports:view", "access:logs_read", "coaches:read", "inventory:read"),
                        List.of(),
                        List.of(),
                        "REPORTS_CENTER"
                    )
                )
            ),
            new VerticalMenuSectionDto(
                "admin",
                "Administración",
                true,
                List.of(
                    new VerticalMenuItemDto(
                        "company",
                        "Empresa y Sucursales",
                        "Empresa",
                        "buildings-2",
                        "/company",
                        Map.of(),
                        "nav-company",
                        false,
                        false,
                        true,
                        null,
                        List.of("company:read"),
                        List.of(),
                        List.of(),
                        List.of(),
                        "COMPANY_BRANCHES"
                    ),
                    new VerticalMenuItemDto(
                        "team-security",
                        "Equipo y Seguridad",
                        "Equipo",
                        "users-group",
                        null,
                        Map.of(),
                        "nav-team-group",
                        false,
                        true,
                        true,
                        null,
                        List.of(),
                        List.of("users:read", "roles:manage"),
                        List.of("ADMIN_TENANT", "SUPERADMIN"),
                        List.of(
                            new VerticalMenuChildDto(
                                "users",
                                "Gestión de Personal",
                                "/users",
                                Map.of(),
                                "nav-users",
                                true,
                                true,
                                null,
                                List.of("users:read"),
                                List.of(),
                                List.of(),
                                "USERS_MANAGEMENT"
                            ),
                            new VerticalMenuChildDto(
                                "roles",
                                "Roles y Privilegios",
                                "/users/roles",
                                Map.of(),
                                "nav-roles",
                                false,
                                true,
                                null,
                                List.of(),
                                List.of("users:read", "roles:manage"),
                                List.of("ADMIN_TENANT", "SUPERADMIN"),
                                "ROLES_PRIVILEGES"
                            )
                        ),
                        "USERS_MANAGEMENT"
                    ),
                    new VerticalMenuItemDto(
                        "system-config",
                        "Configuración",
                        "Config.",
                        "settings",
                        null,
                        Map.of(),
                        "nav-config-group",
                        false,
                        true,
                        true,
                        null,
                        List.of("settings:read"),
                        List.of(),
                        List.of("ADMIN_TENANT", "BRANCH_MANAGER", "SUPERADMIN"),
                        List.of(
                            new VerticalMenuChildDto(
                                "parameters",
                                "Parámetros del Sistema",
                                "/settings/parameters",
                                Map.of(),
                                "nav-parameters",
                                false,
                                true,
                                null,
                                List.of(),
                                List.of(),
                                List.of(),
                                "SETTINGS_PARAMETERS"
                            ),
                            new VerticalMenuChildDto(
                                "reporting",
                                "Reportería y Comprobantes",
                                "/settings/reporting",
                                Map.of(),
                                "nav-reporting",
                                false,
                                true,
                                null,
                                List.of(),
                                List.of(),
                                List.of(),
                                "SETTINGS_REPORTING"
                            )
                        ),
                        "SETTINGS_PARAMETERS"
                    )
                )
            ),
            new VerticalMenuSectionDto(
                "help-support",
                "Ayuda y Documentación",
                true,
                List.of(
                    new VerticalMenuItemDto(
                        "help-wiki",
                        "Centro de Ayuda / Wiki",
                        "Wiki",
                        "book-open",
                        "/help/wiki",
                        Map.of(),
                        "nav-help-wiki",
                        false,
                        false,
                        true,
                        null,
                        List.of(),
                        List.of(),
                        List.of(),
                        List.of(),
                        "HELP_WIKI"
                    )
                )
            )
        );
    }

    private static List<VerticalMenuSectionDto> buildDefaultGymMenuSections() {
        return List.of(
            new VerticalMenuSectionDto(
                "ventas",
                "VENTAS",
                true,
                List.of(
                    new VerticalMenuItemDto(
                        "pos",
                        "Punto de Venta",
                        "POS",
                        "pos-terminal",
                        "/pos",
                        Map.of(),
                        "nav-pos",
                        false,
                        false,
                        true,
                        null,
                        List.of("pos:access"),
                        List.of(),
                        List.of(),
                        List.of(),
                        "POS_TERMINAL"
                    ),
                    new VerticalMenuItemDto(
                        "cash-control",
                        "Control de Caja",
                        "Caja",
                        "wallet-money",
                        "/cash-control",
                        Map.of(),
                        "nav-cash-control",
                        false,
                        false,
                        true,
                        null,
                        List.of("finance:shifts"),
                        List.of(),
                        List.of(),
                        List.of(),
                        "CASH_CONTROL"
                    ),
                    new VerticalMenuItemDto(
                        "finance",
                        "Finanzas y Arqueos",
                        "Finanzas",
                        "chart-bar",
                        "/finance",
                        Map.of(),
                        "nav-finance",
                        false,
                        false,
                        true,
                        null,
                        List.of("finance:read"),
                        List.of(),
                        List.of("ADMIN_TENANT", "BRANCH_MANAGER", "SUPERADMIN"),
                        List.of(),
                        "FINANCE_REPORTS"
                    ),
                    new VerticalMenuItemDto(
                        "reports-center",
                        "Centro de Reportes",
                        "Reportes",
                        "pie-chart",
                        "/reports",
                        Map.of(),
                        "nav-reports",
                        false,
                        false,
                        true,
                        null,
                        List.of(),
                        List.of("reports:view", "access:logs_read", "coaches:read", "inventory:read"),
                        List.of(),
                        List.of(),
                        "REPORTS_CENTER"
                    )
                )
            ),
            new VerticalMenuSectionDto(
                "stock-inventory",
                "STOCK E INVENTARIO",
                true,
                List.of(
                    new VerticalMenuItemDto(
                        "catalog",
                        "Catálogo",
                        "Catálogo",
                        "chef-hat",
                        "/catalog",
                        Map.of(),
                        "nav-catalog",
                        false,
                        false,
                        true,
                        null,
                        List.of(),
                        List.of("catalog:read", "catalog:write", "inventory:read"),
                        List.of("ADMIN_TENANT", "BRANCH_MANAGER", "SUPERADMIN"),
                        List.of(
                            new VerticalMenuChildDto("catalog-dishes", "Productos y Servicios", "/catalog", Map.of("tab", "dishes"), "nav-catalog-dishes", false, true, null, List.of(), List.of(), List.of(), "CATALOG_ITEMS"),
                            new VerticalMenuChildDto("catalog-menus", "Listas de Venta", "/catalog", Map.of("tab", "menus"), "nav-catalog-menus", false, true, null, List.of(), List.of(), List.of(), "CATALOG_MENUS"),
                            new VerticalMenuChildDto("catalog-combos", "Combos", "/catalog", Map.of("tab", "combos"), "nav-catalog-combos", false, true, null, List.of(), List.of(), List.of(), "CATALOG_COMBOS"),
                            new VerticalMenuChildDto("catalog-modifiers", "Complementos", "/catalog", Map.of("tab", "modifiers"), "nav-catalog-modifiers", false, true, null, List.of(), List.of(), List.of(), "CATALOG_MODIFIERS"),
                            new VerticalMenuChildDto("catalog-categories", "Categorías", "/catalog", Map.of("tab", "categories"), "nav-catalog-categories", false, true, null, List.of(), List.of(), List.of(), "CATALOG_CATEGORIES"),
                            new VerticalMenuChildDto("catalog-ingredients", "Materia Prima", "/catalog", Map.of("tab", "ingredients"), "nav-catalog-ingredients", false, true, null, List.of(), List.of(), List.of(), "CATALOG_RECIPES"),
                            new VerticalMenuChildDto("catalog-rules", "Reglas Automaticas", "/catalog", Map.of("tab", "rules"), "nav-catalog-rules", false, true, null, List.of(), List.of(), List.of(), "CATALOG_RULES")
                        ),
                        null
                    ),
                    new VerticalMenuItemDto(
                        "inventory",
                        "Inventario y Kardex",
                        "Inventario",
                        "box-archive",
                        "/inventory",
                        Map.of(),
                        "nav-inventory",
                        false,
                        false,
                        true,
                        null,
                        List.of(),
                        List.of("inventory:read", "inventory:write"),
                        List.of("ADMIN_TENANT", "BRANCH_MANAGER", "SUPERADMIN"),
                        List.of(
                            new VerticalMenuChildDto("inventory-stock", "Stock Actual", "/inventory", Map.of("tab", "stock"), "nav-inventory-stock", false, true, null, List.of(), List.of(), List.of(), "INVENTORY_STOCK"),
                            new VerticalMenuChildDto("inventory-batch-load", "Cargar Compra / Lotes", "/inventory", Map.of("tab", "batch-load"), "nav-inventory-batch-load", false, true, null, List.of(), List.of(), List.of(), "INVENTORY_BATCH_LOAD"),
                            new VerticalMenuChildDto("inventory-batch-history", "Bitácora de Lotes", "/inventory", Map.of("tab", "batch-history"), "nav-inventory-batch-history", false, true, null, List.of(), List.of(), List.of(), "INVENTORY_BATCH_HISTORY"),
                            new VerticalMenuChildDto("inventory-kardex", "Movimientos y Kardex", "/inventory", Map.of("tab", "kardex"), "nav-inventory-kardex", false, true, null, List.of(), List.of(), List.of(), "INVENTORY_KARDEX")
                        ),
                        null
                    )
                )
            ),
            new VerticalMenuSectionDto(
                "gym-mgmt",
                "GESTIÓN DEL GIMNASIO",
                true,
                List.of(
                    new VerticalMenuItemDto(
                        "gym-kiosk",
                        "Control de Acceso",
                        "Acceso",
                        "qr-code",
                        "/subscriptions/kiosk",
                        Map.of(),
                        "nav-gym-kiosk",
                        false,
                        false,
                        true,
                        "hasAccessControl",
                        List.of("access:checkin_kiosk"),
                        List.of(),
                        List.of(),
                        List.of(),
                        "ACCESS_KIOSK"
                    ),
                    new VerticalMenuItemDto(
                        "customers",
                        "Clientes y Miembros",
                        "Clientes",
                        "id-card",
                        "/customers",
                        Map.of(),
                        "nav-customers",
                        false,
                        false,
                        true,
                        "hasCustomers",
                        List.of("customers:read"),
                        List.of(),
                        List.of(),
                        List.of(),
                        "CRM_CUSTOMERS"
                    ),
                    new VerticalMenuItemDto(
                        "gym-plans",
                        "Planes de Suscripción",
                        "Planes",
                        "fitness",
                        "/subscriptions/plans",
                        Map.of(),
                        "nav-gym-plans",
                        false,
                        false,
                        true,
                        "hasSubscriptions",
                        List.of("subscription_plans:read"),
                        List.of(),
                        List.of(),
                        List.of(),
                        "SUBSCRIPTIONS_PLANS"
                    ),
                    new VerticalMenuItemDto(
                        "gym-reception",
                        "Recepción y Vigencias",
                        "Recepción",
                        "how-to-reg",
                        "/subscriptions/reception",
                        Map.of(),
                        "nav-gym-reception",
                        false,
                        false,
                        true,
                        "hasSubscriptions",
                        List.of(),
                        List.of("subscriptions:read", "access:checkin"),
                        List.of(),
                        List.of(),
                        "ACCESS_RECEPTION"
                    ),
                    new VerticalMenuItemDto(
                        "gym-coaches",
                        "Coaches y Comisiones",
                        "Coaches",
                        "users-group",
                        "/coaches",
                        Map.of(),
                        "nav-gym-coaches",
                        false,
                        false,
                        true,
                        "hasSubscriptions",
                        List.of(),
                        List.of("coaches:read", "coaches:write"),
                        List.of(),
                        List.of(),
                        "COACHES_MANAGEMENT"
                    )
                )
            ),
            new VerticalMenuSectionDto(
                "admin",
                "ADMINISTRACIÓN",
                true,
                List.of(
                    new VerticalMenuItemDto(
                        "company",
                        "Empresa y Sucursales",
                        "Empresa",
                        "building",
                        "/company",
                        Map.of(),
                        "nav-company",
                        false,
                        false,
                        true,
                        null,
                        List.of(),
                        List.of("company:read", "company:write", "branches:read"),
                        List.of("ADMIN_TENANT", "SUPERADMIN"),
                        List.of(),
                        "COMPANY_BRANCHES"
                    ),
                    new VerticalMenuItemDto(
                        "team-security",
                        "Equipo y Seguridad",
                        "Equipo",
                        "users",
                        null,
                        Map.of(),
                        "nav-team-security",
                        false,
                        false,
                        true,
                        null,
                        List.of(),
                        List.of("users:read", "roles:read"),
                        List.of("ADMIN_TENANT", "BRANCH_MANAGER", "SUPERADMIN"),
                        List.of(
                            new VerticalMenuChildDto("users", "Gestión de Personal", "/users", Map.of(), "nav-users", false, true, null, List.of("users:read"), List.of(), List.of(), "USERS_MANAGEMENT"),
                            new VerticalMenuChildDto("roles", "Roles y Privilegios", "/users/roles", Map.of(), "nav-roles", false, true, null, List.of(), List.of("users:read", "roles:read", "roles:manage"), List.of(), "ROLES_PRIVILEGES")
                        ),
                        null
                    ),
                    new VerticalMenuItemDto(
                        "system-config",
                        "Configuración",
                        "Config.",
                        "settings",
                        null,
                        Map.of(),
                        "nav-system-config",
                        false,
                        false,
                        true,
                        null,
                        List.of(),
                        List.of("parameters:read", "parameters:write", "reporting:read", "reporting:write"),
                        List.of("ADMIN_TENANT", "BRANCH_MANAGER", "SUPERADMIN"),
                        List.of(
                            new VerticalMenuChildDto("settings-parameters", "Parámetros del Sistema", "/settings/parameters", Map.of(), "nav-settings-parameters", false, true, null, List.of(), List.of("parameters:read", "parameters:write"), List.of(), "SETTINGS_PARAMETERS"),
                            new VerticalMenuChildDto("settings-reporting", "Reportería y Comprobantes", "/settings/reporting", Map.of(), "nav-settings-reporting", false, true, null, List.of(), List.of("reporting:read", "reporting:write"), List.of(), "SETTINGS_REPORTING")
                        ),
                        null
                    )
                )
            ),
            new VerticalMenuSectionDto(
                "help",
                "AYUDA Y DOCUMENTACIÓN",
                true,
                List.of(
                    new VerticalMenuItemDto(
                        "help-wiki",
                        "Centro de Ayuda / Wiki",
                        "Wiki",
                        "book-open",
                        "/help/wiki",
                        Map.of(),
                        "nav-help-wiki",
                        false,
                        false,
                        true,
                        null,
                        List.of(),
                        List.of(),
                        List.of(),
                        List.of(),
                        "HELP_WIKI"
                    )
                )
            )
        );
    }
}
