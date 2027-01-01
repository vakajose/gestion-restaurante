package com.restaurant.app.modules.company.internal;

import com.github.benmanes.caffeine.cache.Cache;
import com.restaurant.app.core.common.CacheConfig;
import com.restaurant.app.core.common.CacheEvictionSupport;
import com.restaurant.app.core.common.domain.Tenant;
import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.core.common.repository.TenantRepository;
import com.restaurant.app.core.security.RolePermissionsChangedEvent;
import com.restaurant.app.core.security.api.TenantEffectivePermissionsPort;
import com.restaurant.app.modules.company.api.BusinessVertical;
import com.restaurant.app.modules.company.api.SystemProgramDto;
import com.restaurant.app.modules.company.api.TenantProgramOverrideDto;
import com.restaurant.app.modules.company.api.TenantProgramsAndMenuDto;
import com.restaurant.app.modules.company.api.UpdateTenantMenuRequest;
import com.restaurant.app.modules.company.api.UpdateTenantProgramsRequest;
import com.restaurant.app.modules.company.api.VerticalCapabilitiesDto;
import com.restaurant.app.modules.company.api.VerticalMenuSectionDto;
import com.restaurant.app.modules.company.api.VerticalProfileDto;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.cache.CacheManager;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;

@Service
class ProgramRegistryService implements TenantEffectivePermissionsPort {

    private static final List<SystemProgramSeed> DEFAULT_PROGRAMS = List.of(
        seed("POS_TERMINAL", null, "/pos", Map.of(), "Punto de Venta (POS)", "POS", "pos-terminal", "nav-pos", false, "POS", 10,
            List.of("pos:access", "pos:order_create", "pos:discount_apply", "pos:void_item", "pos:price_override")),
        seed("POS_KDS", "POS_TERMINAL", "/pos", Map.of("view", "kds"), "Monitor de Preparación (KDS)", "KDS", "chef-hat", "nav-pos-kds", false, "POS", 15,
            List.of("pos:kds")),
        seed("CASH_CONTROL", null, "/cash-control", Map.of(), "Control de Caja", "Caja", "wallet-money", "nav-cash-control", false, "FINANCE", 20,
            List.of("finance:shifts", "finance:expenses_create")),
        seed("CRM_CUSTOMERS", null, "/customers", Map.of(), "Clientes", "Clientes", "id-card", "nav-customers", false, "CRM", 30,
            List.of("customers:read", "customers:write", "customers:delete")),
        seed("SUBSCRIPTIONS_PLANS", null, "/subscriptions/plans", Map.of(), "Planes y Triggers", "Planes", "fitness", "nav-gym-plans", false, "SUBSCRIPTIONS", 40,
            List.of("subscription_plans:read", "subscription_plans:write", "subscriptions:delete")),
        seed("ACCESS_RECEPTION", null, "/subscriptions/reception", Map.of(), "Recepción y Vigencias", "Recepción", "how-to-reg", "nav-gym-reception", false, "ACCESS", 45,
            List.of("access:checkin", "subscriptions:read", "subscriptions:manage", "subscriptions:freeze", "subscriptions:cancel_used", "access:live_feed", "access:logs_read")),
        seed("ACCESS_KIOSK", null, "/subscriptions/kiosk", Map.of(), "Kiosco de Acceso", "Kiosco", "qr-code", "nav-gym-kiosk", false, "ACCESS", 50,
            List.of("access:checkin_kiosk")),
        seed("STAFF_MANAGEMENT", null, "/staff", Map.of(), "Personal", "Personal", "users-group", "nav-staff", false, "STAFF", 52,
            List.of("staff:read", "staff:write", "staff:delete", "compensation:read", "compensation:write", "compensation:approve",
                "compensation:override_attendance")),
        seed("SCHEDULING_CALENDAR", null, "/scheduling", Map.of(), "Horarios y Turnos", "Horarios", "calendar", "nav-scheduling", false, "SCHEDULING", 54,
            List.of("scheduling:read", "scheduling:write", "scheduling:delete")),
        seed("CATALOG_ITEMS", null, "/catalog", Map.of("tab", "dishes"), "Productos / Servicios", "Catálogo", "chef-hat", "nav-catalog-dishes", false, "CATALOG", 60,
            List.of("catalog:read", "catalog:write", "catalog:delete")),
        seed("CATALOG_MENUS", "CATALOG_ITEMS", "/catalog", Map.of("tab", "menus"), "Listas de Venta / Menús", "Listas", "calendar", "nav-catalog-menus", false, "CATALOG", 61,
            List.of("catalog:read", "catalog:write")),
        seed("CATALOG_COMBOS", "CATALOG_ITEMS", "/catalog", Map.of("tab", "combos"), "Combos", "Combos", "grid", "nav-catalog-combos", false, "CATALOG", 62,
            List.of("catalog:read", "catalog:write")),
        seed("CATALOG_MODIFIERS", "CATALOG_ITEMS", "/catalog", Map.of("tab", "modifiers"), "Complementos", "Compl.", "tune", "nav-catalog-modifiers", false, "CATALOG", 63,
            List.of("catalog:read", "catalog:write")),
        seed("CATALOG_CATEGORIES", "CATALOG_ITEMS", "/catalog", Map.of("tab", "categories"), "Categorías", "Categ.", "tag", "nav-catalog-categories", false, "CATALOG", 64,
            List.of("catalog:read", "catalog:write")),
        seed("CATALOG_RECIPES", "CATALOG_ITEMS", "/catalog", Map.of("tab", "dishes"), "Recetas y Composición (BOM)", "Recetas BOM", "box-minimalistic", "nav-catalog-recipes", false, "CATALOG", 65,
            List.of("catalog:read", "catalog:write")),
        seed("CATALOG_RULES", "CATALOG_ITEMS", "/catalog", Map.of("tab", "rules"), "Reglas de Precios", "Reglas", "bolt", "nav-catalog-rules", false, "CATALOG", 66,
            List.of("catalog:read", "catalog:write", "pricing:delete")),
        seed("INVENTORY_STOCK", null, "/inventory", Map.of("tab", "stock"), "Stock y Artículos", "Stock", "box-minimalistic", "nav-inventory-stock", false, "INVENTORY", 70,
            List.of("inventory:read", "inventory:stock_initial", "inventory:adjust", "inventory:delete")),
        seed("INVENTORY_BATCH_LOAD", "INVENTORY_STOCK", "/inventory", Map.of("tab", "batch-load"), "Compras y Lotes", "Compras", "box-minimalistic", "nav-inventory-batch-load", false, "INVENTORY", 71,
            List.of("inventory:read", "inventory:purchase")),
        seed("INVENTORY_COUNTS", "INVENTORY_STOCK", "/inventory", Map.of("tab", "counts"), "Conteo Físico", "Conteo", "clipboard-list", "nav-inventory-counts", false, "INVENTORY", 72,
            List.of("inventory:read", "inventory:adjust")),
        seed("INVENTORY_KARDEX", "INVENTORY_STOCK", "/inventory", Map.of("tab", "kardex"), "Kardex y Bajas", "Kardex", "list", "nav-inventory-kardex", false, "INVENTORY", 73,
            List.of("inventory:read", "inventory:adjust")),
        seed("INVENTORY_WAREHOUSES", "INVENTORY_STOCK", "/inventory", Map.of("tab", "warehouses"), "Almacenes y Mostradores", "Almacenes", "box-minimalistic", "nav-inventory-warehouses", false, "INVENTORY", 74,
            List.of("inventory:read", "inventory:transfer", "inventory:warehouses_manage")),
        seed("FINANCE_REPORTS", null, "/finance", Map.of(), "Supervisión de Ventas", "Supervisión", "chart-square", "nav-finance", false, "FINANCE", 80,
            List.of("finance:reports", "finance:shifts_supervisor", "finance:expenses_approve", "reports:view")),
        seed("REPORTS_CENTER", null, "/reports", Map.of(), "Centro de Reportes", "Reportes", "pie-chart", "nav-reports", false, "REPORTS", 82,
            List.of("reports:view", "compensation:read")),
        seed("COMPANY_BRANCHES", null, "/company", Map.of("tab", "company"), "Empresa y Sucursales", "Empresa", "buildings-2", "nav-company", false, "ADMIN", 90,
            List.of("company:read", "company:write", "branches:read", "branches:write")),
        seed("USERS_MANAGEMENT", "COMPANY_BRANCHES", "/company", Map.of("tab", "users"), "Gestión de Usuarios", "Usuarios", "users-group", "nav-users", false, "ADMIN", 100,
            List.of("users:read", "users:write", "users:delete")),
        seed("ROLES_PRIVILEGES", "COMPANY_BRANCHES", "/company", Map.of("tab", "roles"), "Roles y Privilegios", "Roles", "shield-user", "nav-roles", false, "ADMIN", 105,
            List.of("roles:manage", "users:read", "roles:delete")),
        seed("COMPANY_RECYCLE_BIN", "COMPANY_BRANCHES", "/company", Map.of("tab", "trash"), "Papelera", "Papelera", "trash-bin", "nav-company-trash", false, "ADMIN", 108,
            List.of("company:recycle_bin")),
        seed("SETTINGS_PARAMETERS", null, "/settings/parameters", Map.of(), "Parámetros del Sistema", "Parám.", "tune", "nav-parameters", false, "CONFIG", 110,
            List.of("settings:read", "settings:write")),
        seed("SETTINGS_REPORTING", null, "/settings/reporting", Map.of(), "Reportería y Comprobantes", "Tickets", "receipt-list", "nav-reporting", false, "CONFIG", 115,
            List.of("settings:read", "settings:write", "reporting:delete")),
        seed("HELP_WIKI", null, "/help/wiki", Map.of(), "Centro de Ayuda / Wiki", "Wiki", "book-open", "nav-help-wiki", false, "HELP", 120,
            List.of())
    );

    private static final List<String> CORE_SHARED_PROGRAMS = List.of(
        "POS_TERMINAL", "CASH_CONTROL", "CRM_CUSTOMERS",
        "CATALOG_ITEMS", "CATALOG_COMBOS", "CATALOG_CATEGORIES", "CATALOG_RULES",
        "INVENTORY_STOCK", "INVENTORY_BATCH_LOAD", "INVENTORY_COUNTS", "INVENTORY_KARDEX", "INVENTORY_WAREHOUSES",
        "FINANCE_REPORTS", "REPORTS_CENTER", "COMPANY_BRANCHES", "USERS_MANAGEMENT", "ROLES_PRIVILEGES", "COMPANY_RECYCLE_BIN",
        "SETTINGS_PARAMETERS", "SETTINGS_REPORTING", "HELP_WIKI"
    );

    private static final String ALL_SYSTEM_PROGRAMS_KEY = "ALL";

    private final SystemProgramRepository programRepository;
    private final ProgramPermissionRepository programPermissionRepository;
    private final VerticalProgramRepository verticalProgramRepository;
    private final TenantProgramOverrideRepository overrideRepository;
    private final TenantMenuOverrideRepository menuOverrideRepository;
    private final TenantRepository tenantRepository;
    private final CacheEvictionSupport cacheEvictionSupport;
    private final ApplicationEventPublisher eventPublisher;
    private final Cache<String, List<SystemProgramDto>> systemProgramsCache;
    private final Cache<String, List<String>> verticalProgramsCache;
    private final Cache<String, Set<String>> tenantEffectivePermissionsCache;
    private final AtomicBoolean seeded = new AtomicBoolean(false);
    private final ObjectMapper objectMapper = new ObjectMapper();

    ProgramRegistryService(
        SystemProgramRepository programRepository,
        ProgramPermissionRepository programPermissionRepository,
        VerticalProgramRepository verticalProgramRepository,
        TenantProgramOverrideRepository overrideRepository,
        TenantMenuOverrideRepository menuOverrideRepository,
        TenantRepository tenantRepository
    ) {
        this(
            programRepository,
            programPermissionRepository,
            verticalProgramRepository,
            overrideRepository,
            menuOverrideRepository,
            tenantRepository,
            null,
            null,
            null
        );
    }

    @Autowired
    ProgramRegistryService(
        SystemProgramRepository programRepository,
        ProgramPermissionRepository programPermissionRepository,
        VerticalProgramRepository verticalProgramRepository,
        TenantProgramOverrideRepository overrideRepository,
        TenantMenuOverrideRepository menuOverrideRepository,
        TenantRepository tenantRepository,
        ObjectProvider<CacheManager> cacheManagerProvider,
        ObjectProvider<CacheEvictionSupport> cacheEvictionSupportProvider,
        ObjectProvider<ApplicationEventPublisher> eventPublisherProvider
    ) {
        this.programRepository = programRepository;
        this.programPermissionRepository = programPermissionRepository;
        this.verticalProgramRepository = verticalProgramRepository;
        this.overrideRepository = overrideRepository;
        this.menuOverrideRepository = menuOverrideRepository;
        this.tenantRepository = tenantRepository;
        this.cacheEvictionSupport = cacheEvictionSupportProvider != null ? cacheEvictionSupportProvider.getIfAvailable() : null;
        this.eventPublisher = eventPublisherProvider != null ? eventPublisherProvider.getIfAvailable() : null;
        this.systemProgramsCache = CacheEvictionSupport.resolveOrFallback(
            cacheManagerProvider, CacheConfig.CACHE_SYSTEM_PROGRAMS, 10, Duration.ofMinutes(30)
        );
        this.verticalProgramsCache = CacheEvictionSupport.resolveOrFallback(
            cacheManagerProvider, CacheConfig.CACHE_VERTICAL_PROGRAMS, 20, Duration.ofMinutes(15)
        );
        this.tenantEffectivePermissionsCache = CacheEvictionSupport.resolveOrFallback(
            cacheManagerProvider, CacheConfig.CACHE_TENANT_EFFECTIVE_PERMISSIONS, 2_000, Duration.ofMinutes(5)
        );
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void onApplicationReady() {
        if (seeded.compareAndSet(false, true)) {
            ensureSeeded();
        }
    }

    @Transactional(readOnly = true)
    public List<SystemProgramDto> listSystemPrograms() {
        return systemProgramsCache.get(ALL_SYSTEM_PROGRAMS_KEY, ignored -> loadSystemPrograms());
    }

    private List<SystemProgramDto> loadSystemPrograms() {
        List<SystemProgram> programs = programRepository.findAllByOrderBySortOrderAscCodeAsc();
        if (programs.isEmpty()) {
            return defaultProgramDtos();
        }
        List<String> codes = programs.stream().map(SystemProgram::getCode).toList();
        Map<String, List<String>> permsByProgram = new LinkedHashMap<>();
        for (ProgramPermission pp : programPermissionRepository.findByProgramCodeIn(codes)) {
            permsByProgram.computeIfAbsent(pp.getProgramCode(), k -> new ArrayList<>()).add(pp.getPermissionCode());
        }
        return programs.stream()
            .map(p -> new SystemProgramDto(
                p.getCode(),
                p.getParentCode(),
                p.getRoutePath(),
                parseQueryParams(p.getQueryParamsJson()),
                p.getDefaultLabel(),
                p.getDefaultShortLabel(),
                p.getDefaultIcon(),
                p.getTestId(),
                p.isExactRoute(),
                p.getModule(),
                p.getSortOrder(),
                p.isActive(),
                permsByProgram.getOrDefault(p.getCode(), List.of())
            ))
            .toList();
    }

    @Transactional(readOnly = true)
    public List<String> getVerticalProgramCodes(String verticalCode) {
        BusinessVertical vertical = BusinessVertical.fromCode(verticalCode);
        return verticalProgramsCache.get(vertical.name(), ignored -> loadVerticalProgramCodes(vertical));
    }

    private List<String> loadVerticalProgramCodes(BusinessVertical vertical) {
        List<VerticalProgram> configured = verticalProgramRepository.findByVerticalCode(vertical.name());
        if (configured.isEmpty()) {
            return defaultProgramsForVertical(vertical);
        }
        return configured.stream()
            .filter(VerticalProgram::isDefaultEnabled)
            .map(VerticalProgram::getProgramCode)
            .toList();
    }

    @Transactional
    public List<String> updateVerticalPrograms(String verticalCode, List<String> programCodes) {
        BusinessVertical vertical = BusinessVertical.fromCode(verticalCode);
        Set<String> validCodes = collectValidProgramCodes();
        Set<String> requested = new LinkedHashSet<>();
        if (programCodes != null) {
            for (String raw : programCodes) {
                if (raw == null || raw.isBlank()) {
                    continue;
                }
                String normalized = raw.trim().toUpperCase(Locale.ROOT);
                if (!validCodes.contains(normalized)) {
                    throw new ValidationException("Código de programa no reconocido: '" + normalized + "'.");
                }
                requested.add(normalized);
            }
        }
        verticalProgramRepository.deleteByVerticalCode(vertical.name());
        verticalProgramRepository.flush();
        for (String code : requested) {
            verticalProgramRepository.save(new VerticalProgram(vertical.name(), code, true));
        }

        List<UUID> affectedTenants = tenantRepository.findIdsByBusinessVertical(vertical.name());
        if (eventPublisher != null) {
            for (UUID affectedTenantId : affectedTenants) {
                eventPublisher.publishEvent(new RolePermissionsChangedEvent(affectedTenantId, null));
            }
        }
        afterCommitEvict(() -> {
            verticalProgramsCache.invalidate(vertical.name());
            evictCacheKey(CacheConfig.CACHE_VERTICAL_PROFILES, vertical.name());
            for (UUID affectedTenantId : affectedTenants) {
                String tenantKey = affectedTenantId.toString();
                tenantEffectivePermissionsCache.invalidate(tenantKey);
                evictCacheKey(CacheConfig.CACHE_TENANT_VERTICAL_PROFILE, tenantKey);
                evictCacheKey(CacheConfig.CACHE_TENANT_EFFECTIVE_PERMISSIONS, tenantKey);
            }
        });
        return List.copyOf(requested);
    }

    @Transactional(readOnly = true)
    public TenantProgramsAndMenuDto getTenantProgramsAndMenu(UUID tenantId, VerticalProfileCatalog catalog) {
        Tenant tenant = tenantRepository.findById(tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Empresa", tenantId));

        String verticalCode = BusinessVertical.fromCode(tenant.getBusinessVertical()).name();
        List<String> inherited = getVerticalProgramCodes(verticalCode);
        List<TenantProgramOverride> rawOverrides = overrideRepository.findByTenantId(tenantId);
        List<String> effective = computeEffectivePrograms(inherited, rawOverrides);

        Optional<TenantMenuOverride> customMenuOpt = menuOverrideRepository.findById(tenantId);
        VerticalProfileDto verticalProfile = catalog.resolve(verticalCode);
        List<VerticalMenuSectionDto> menuSections = customMenuOpt
            .map(TenantMenuOverride::getMenuSections)
            .orElse(verticalProfile.menuSections());

        List<TenantProgramOverrideDto> overrideDtos = rawOverrides.stream()
            .map(o -> new TenantProgramOverrideDto(o.getProgramCode(), o.getEffect(), o.getReason(), o.getUpdatedAt()))
            .toList();

        return new TenantProgramsAndMenuDto(
            tenantId,
            verticalCode,
            effective,
            inherited,
            overrideDtos,
            customMenuOpt.isPresent(),
            menuSections,
            listSystemPrograms()
        );
    }

    @Transactional
    public TenantProgramsAndMenuDto updateTenantPrograms(
        UUID tenantId,
        UpdateTenantProgramsRequest request,
        UUID actorAdminId,
        VerticalProfileCatalog catalog
    ) {
        Tenant tenant = tenantRepository.findById(tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Empresa", tenantId));

        Set<String> validCodes = collectValidProgramCodes();
        Set<String> inheritedSet = new LinkedHashSet<>(getVerticalProgramCodes(tenant.getBusinessVertical()));

        overrideRepository.deleteByTenantId(tenantId);
        overrideRepository.flush();

        if (request != null && request.overrides() != null) {
            for (UpdateTenantProgramsRequest.OverrideEntry entry : request.overrides()) {
                if (entry == null || entry.programCode() == null || entry.programCode().isBlank()) {
                    continue;
                }
                String code = entry.programCode().trim().toUpperCase(Locale.ROOT);
                if (!validCodes.contains(code)) {
                    throw new ValidationException("Código de programa inválido en override: '" + code + "'.");
                }
                String effect = entry.effect() != null ? entry.effect().trim().toUpperCase(Locale.ROOT) : "";
                if (!"GRANT".equals(effect) && !"REVOKE".equals(effect)) {
                    throw new ValidationException("Efecto de override inválido para '" + code + "'. Debe ser GRANT o REVOKE.");
                }
                // No guardar filas redundantes si coincide con lo ya heredado
                if ("GRANT".equals(effect) && inheritedSet.contains(code)) {
                    continue;
                }
                if ("REVOKE".equals(effect) && !inheritedSet.contains(code)) {
                    continue;
                }
                String reason = entry.reason() != null && !entry.reason().isBlank() ? entry.reason().trim() : null;
                overrideRepository.save(new TenantProgramOverride(tenantId, code, effect, reason, actorAdminId));
            }
        }

        if (eventPublisher != null) {
            eventPublisher.publishEvent(new RolePermissionsChangedEvent(tenantId, null));
        }
        String tenantKey = tenantId.toString();
        afterCommitEvict(() -> {
            tenantEffectivePermissionsCache.invalidate(tenantKey);
            evictCacheKey(CacheConfig.CACHE_TENANT_EFFECTIVE_PERMISSIONS, tenantKey);
            evictCacheKey(CacheConfig.CACHE_TENANT_VERTICAL_PROFILE, tenantKey);
        });
        return getTenantProgramsAndMenu(tenantId, catalog);
    }

    @Transactional
    public TenantProgramsAndMenuDto updateTenantMenuOverride(
        UUID tenantId,
        UpdateTenantMenuRequest request,
        UUID actorAdminId,
        VerticalProfileCatalog catalog
    ) {
        if (!tenantRepository.existsById(tenantId)) {
            throw new EntityNotFoundException("Empresa", tenantId);
        }
        if (request == null || request.menuSections() == null) {
            throw new ValidationException("El árbol de menú del tenant es obligatorio.");
        }
        List<VerticalMenuSectionDto> validated = catalog.validateAndNormalizeMenu(request.menuSections());

        TenantMenuOverride entity = menuOverrideRepository.findById(tenantId)
            .orElseGet(() -> new TenantMenuOverride(tenantId, validated, actorAdminId));
        entity.setMenuSections(validated);
        entity.setUpdatedByAdminId(actorAdminId);
        menuOverrideRepository.save(entity);

        String tenantKey = tenantId.toString();
        afterCommitEvict(() -> evictCacheKey(CacheConfig.CACHE_TENANT_VERTICAL_PROFILE, tenantKey));
        return getTenantProgramsAndMenu(tenantId, catalog);
    }

    @Transactional
    public TenantProgramsAndMenuDto resetTenantMenuOverride(UUID tenantId, VerticalProfileCatalog catalog) {
        if (!tenantRepository.existsById(tenantId)) {
            throw new EntityNotFoundException("Empresa", tenantId);
        }
        menuOverrideRepository.deleteById(tenantId);
        String tenantKey = tenantId.toString();
        afterCommitEvict(() -> evictCacheKey(CacheConfig.CACHE_TENANT_VERTICAL_PROFILE, tenantKey));
        return getTenantProgramsAndMenu(tenantId, catalog);
    }

    @Transactional(readOnly = true)
    Optional<List<VerticalMenuSectionDto>> findTenantMenuOverride(UUID tenantId) {
        return menuOverrideRepository.findById(tenantId).map(TenantMenuOverride::getMenuSections);
    }

    @Transactional(readOnly = true)
    public List<String> resolveEffectiveProgramCodesForTenant(Tenant tenant) {
        List<String> inherited = getVerticalProgramCodes(tenant.getBusinessVertical());
        List<TenantProgramOverride> overrides = overrideRepository.findByTenantId(tenant.getId());
        return computeEffectivePrograms(inherited, overrides);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Set<String>> resolveAllowedPermissionsForTenant(UUID tenantId) {
        if (tenantId == null) {
            return Optional.empty();
        }
        String tenantKey = tenantId.toString();
        Set<String> cached = tenantEffectivePermissionsCache.getIfPresent(tenantKey);
        if (cached != null) {
            return Optional.of(cached);
        }
        Optional<Tenant> tenantOpt = tenantRepository.findById(tenantId);
        if (tenantOpt.isEmpty()) {
            return Optional.empty();
        }
        List<String> effectiveCodes = resolveEffectiveProgramCodesForTenant(tenantOpt.get());
        Set<String> allowed;
        if (effectiveCodes.isEmpty()) {
            allowed = Set.of();
        } else {
            Set<String> collected = new LinkedHashSet<>();
            for (ProgramPermission pp : programPermissionRepository.findByProgramCodeIn(effectiveCodes)) {
                collected.add(pp.getPermissionCode());
            }
            allowed = Set.copyOf(collected);
        }
        tenantEffectivePermissionsCache.put(tenantKey, allowed);
        return Optional.of(allowed);
    }

    @Override
    @Transactional(readOnly = true)
    public Set<String> filterEffectivePermissions(UUID tenantId, Set<String> rolePermissions) {
        if (rolePermissions == null || rolePermissions.isEmpty()) {
            return Set.of();
        }
        Optional<Set<String>> allowedOpt = resolveAllowedPermissionsForTenant(tenantId);
        if (allowedOpt.isEmpty()) {
            return Set.copyOf(rolePermissions);
        }
        Set<String> allowed = allowedOpt.get();
        Set<String> governedPermissions = new LinkedHashSet<>();
        for (SystemProgramDto program : listSystemPrograms()) {
            if (program.permissions() != null) {
                governedPermissions.addAll(program.permissions());
            }
        }
        return rolePermissions.stream()
            .filter(perm -> !governedPermissions.contains(perm) || allowed.contains(perm))
            .collect(Collectors.toUnmodifiableSet());
    }

    private void afterCommitEvict(Runnable action) {
        if (cacheEvictionSupport != null) {
            cacheEvictionSupport.runAfterCommit(action);
        } else {
            action.run();
        }
    }

    private void evictCacheKey(String cacheName, Object key) {
        if (cacheEvictionSupport != null) {
            cacheEvictionSupport.evictKey(cacheName, key);
        }
    }

    static VerticalCapabilitiesDto deriveCapabilities(Collection<String> effectiveProgramCodes) {
        Set<String> set = effectiveProgramCodes != null ? Set.copyOf(effectiveProgramCodes) : Set.of();
        return new VerticalCapabilitiesDto(
            set.contains("CATALOG_RECIPES"),
            set.contains("CATALOG_MENUS"),
            set.contains("CATALOG_MODIFIERS"),
            true,
            set.contains("POS_KDS"),
            set.contains("INVENTORY_STOCK"),
            set.contains("CRM_CUSTOMERS"),
            set.contains("SUBSCRIPTIONS_PLANS") || set.contains("ACCESS_RECEPTION"),
            set.contains("ACCESS_KIOSK") || set.contains("ACCESS_RECEPTION")
        );
    }

    private List<String> computeEffectivePrograms(List<String> inherited, List<TenantProgramOverride> overrides) {
        Set<String> effective = new LinkedHashSet<>(inherited);
        if (overrides != null) {
            for (TenantProgramOverride ov : overrides) {
                if ("GRANT".equalsIgnoreCase(ov.getEffect())) {
                    effective.add(ov.getProgramCode());
                } else if ("REVOKE".equalsIgnoreCase(ov.getEffect())) {
                    effective.remove(ov.getProgramCode());
                }
            }
        }
        return List.copyOf(effective);
    }

    private void ensureSeeded() {
        if (programRepository.count() == 0) {
            for (SystemProgramSeed seed : DEFAULT_PROGRAMS) {
                programRepository.save(new SystemProgram(
                    seed.code(),
                    seed.parentCode(),
                    seed.routePath(),
                    serializeQueryParams(seed.queryParams()),
                    seed.defaultLabel(),
                    seed.defaultShortLabel(),
                    seed.defaultIcon(),
                    seed.testId(),
                    seed.exactRoute(),
                    seed.module(),
                    seed.sortOrder(),
                    true
                ));
                for (String perm : seed.permissions()) {
                    programPermissionRepository.save(new ProgramPermission(seed.code(), perm, "OPTIONAL_ACTION"));
                }
            }
        }
        for (BusinessVertical v : BusinessVertical.values()) {
            if (verticalProgramRepository.findByVerticalCode(v.name()).isEmpty()) {
                for (String code : defaultProgramsForVertical(v)) {
                    verticalProgramRepository.save(new VerticalProgram(v.name(), code, true));
                }
            }
        }
    }

    private Set<String> collectValidProgramCodes() {
        List<SystemProgram> rows = programRepository.findAllByOrderBySortOrderAscCodeAsc();
        if (rows.isEmpty()) {
            return DEFAULT_PROGRAMS.stream().map(SystemProgramSeed::code).collect(java.util.stream.Collectors.toSet());
        }
        return rows.stream().map(SystemProgram::getCode).collect(java.util.stream.Collectors.toSet());
    }

    static List<String> defaultProgramsForVertical(BusinessVertical vertical) {
        Set<String> codes = new LinkedHashSet<>(CORE_SHARED_PROGRAMS);
        switch (vertical) {
            case RESTAURANT -> {
                codes.add("POS_KDS");
                codes.add("CATALOG_MENUS");
                codes.add("CATALOG_MODIFIERS");
                codes.add("CATALOG_RECIPES");
            }
            case GYM -> {
                codes.add("SUBSCRIPTIONS_PLANS");
                codes.add("ACCESS_RECEPTION");
                codes.add("ACCESS_KIOSK");
                codes.add("STAFF_MANAGEMENT");
                codes.add("SCHEDULING_CALENDAR");
                codes.add("CATALOG_MENUS");
                codes.add("CATALOG_MODIFIERS");
                codes.add("CATALOG_RECIPES");
            }
            case RETAIL -> {
                // Solo programas base + inventario directo + CRM
            }
        }
        return List.copyOf(codes);
    }

    private List<SystemProgramDto> defaultProgramDtos() {
        return DEFAULT_PROGRAMS.stream()
            .map(s -> new SystemProgramDto(
                s.code(),
                s.parentCode(),
                s.routePath(),
                s.queryParams(),
                s.defaultLabel(),
                s.defaultShortLabel(),
                s.defaultIcon(),
                s.testId(),
                s.exactRoute(),
                s.module(),
                s.sortOrder(),
                true,
                s.permissions()
            ))
            .toList();
    }

    private Map<String, String> parseQueryParams(String json) {
        if (json == null || json.isBlank() || "{}".equals(json.trim())) {
            return Map.of();
        }
        try {
            Map<String, String> parsed = objectMapper.readValue(json, new TypeReference<Map<String, String>>() {});
            return parsed != null ? Map.copyOf(parsed) : Map.of();
        } catch (Exception _) {
            return Map.of();
        }
    }

    private String serializeQueryParams(Map<String, String> params) {
        if (params == null || params.isEmpty()) {
            return "{}";
        }
        try {
            return objectMapper.writeValueAsString(params);
        } catch (Exception _) {
            return "{}";
        }
    }

    private static SystemProgramSeed seed(
        String code,
        String parentCode,
        String routePath,
        Map<String, String> queryParams,
        String defaultLabel,
        String defaultShortLabel,
        String defaultIcon,
        String testId,
        boolean exactRoute,
        String module,
        int sortOrder,
        List<String> permissions
    ) {
        return new SystemProgramSeed(code, parentCode, routePath, queryParams, defaultLabel, defaultShortLabel, defaultIcon, testId, exactRoute, module, sortOrder, permissions);
    }

    private record SystemProgramSeed(
        String code,
        String parentCode,
        String routePath,
        Map<String, String> queryParams,
        String defaultLabel,
        String defaultShortLabel,
        String defaultIcon,
        String testId,
        boolean exactRoute,
        String module,
        int sortOrder,
        List<String> permissions
    ) {
    }
}
