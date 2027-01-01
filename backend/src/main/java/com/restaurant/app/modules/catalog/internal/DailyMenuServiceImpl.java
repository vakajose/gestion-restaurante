package com.restaurant.app.modules.catalog.internal;

import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.common.exception.ItemSoldOutException;
import com.restaurant.app.core.common.exception.ResourceConflictException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.core.inventory.api.StockAvailabilityPort;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.catalog.api.BranchServiceSessionDto;
import com.restaurant.app.modules.catalog.api.CatalogItemType;
import com.restaurant.app.modules.catalog.api.ComboDto;
import com.restaurant.app.modules.catalog.api.ConfigureServiceSessionRequest;
import com.restaurant.app.modules.catalog.api.CourseType;
import com.restaurant.app.modules.catalog.api.CreateDailyMenuItemRequest;
import com.restaurant.app.modules.catalog.api.CreateDailyMenuRequest;
import com.restaurant.app.modules.catalog.api.DailyMenuDto;
import com.restaurant.app.modules.catalog.api.DailyMenuItemDto;
import com.restaurant.app.modules.catalog.api.DailyMenuPublicApi;
import com.restaurant.app.modules.catalog.api.InventoryStrategy;
import com.restaurant.app.modules.catalog.api.PriceMode;
import com.restaurant.app.modules.catalog.api.SalesListRuleDto;
import com.restaurant.app.modules.catalog.api.SalesListSelectionMode;
import com.restaurant.app.modules.catalog.api.ShiftMenuDto;
import com.restaurant.app.modules.catalog.api.ShiftMenuItemDto;
import com.restaurant.app.modules.catalog.api.SuggestedMenuResponse;
import com.restaurant.app.modules.company.api.BranchPublicApi;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import java.util.stream.Collectors;

@Service
@Transactional
class DailyMenuServiceImpl implements DailyMenuPublicApi {

    private static final String DEFAULT_TIMEZONE = "America/La_Paz";
    private static final String FULL_CATALOG_NAME = "Catálogo Completo";

    private final DailyMenuRepository dailyMenuRepository;
    private final DishRepository dishRepository;
    private final ComboRepository comboRepository;
    private final CategoryRepository categoryRepository;
    private final BranchDishRepository branchDishRepository;
    private final ShiftMenuAssignmentRepository shiftMenuAssignmentRepository;
    private final ShiftMenuItemRepository shiftMenuItemRepository;
    private final ShiftMenuQuotaAdjustmentRepository shiftMenuQuotaAdjustmentRepository;
    private final BranchServiceSessionRepository branchServiceSessionRepository;
    private final BranchPublicApi branchPublicApi;
    private final JdbcClient jdbcClient;
    private final PlatformTransactionManager transactionManager;
    private final ObjectProvider<StockAvailabilityPort> stockAvailability;
    private final ConcurrentHashMap<String, ReentrantLock> fullCatalogLocks = new ConcurrentHashMap<>();

    @Autowired
    DailyMenuServiceImpl(
        DailyMenuRepository dailyMenuRepository,
        DishRepository dishRepository,
        ComboRepository comboRepository,
        CategoryRepository categoryRepository,
        BranchDishRepository branchDishRepository,
        ShiftMenuAssignmentRepository shiftMenuAssignmentRepository,
        ShiftMenuItemRepository shiftMenuItemRepository,
        ShiftMenuQuotaAdjustmentRepository shiftMenuQuotaAdjustmentRepository,
        BranchServiceSessionRepository branchServiceSessionRepository,
        BranchPublicApi branchPublicApi,
        JdbcClient jdbcClient,
        ObjectProvider<PlatformTransactionManager> transactionManagerProvider,
        ObjectProvider<StockAvailabilityPort> stockAvailability
    ) {
        this(
            dailyMenuRepository,
            dishRepository,
            comboRepository,
            categoryRepository,
            branchDishRepository,
            shiftMenuAssignmentRepository,
            shiftMenuItemRepository,
            shiftMenuQuotaAdjustmentRepository,
            branchServiceSessionRepository,
            branchPublicApi,
            jdbcClient,
            transactionManagerProvider != null ? transactionManagerProvider.getIfAvailable() : null,
            stockAvailability
        );
    }

    DailyMenuServiceImpl(
        DailyMenuRepository dailyMenuRepository,
        DishRepository dishRepository,
        ComboRepository comboRepository,
        CategoryRepository categoryRepository,
        BranchDishRepository branchDishRepository,
        ShiftMenuAssignmentRepository shiftMenuAssignmentRepository,
        ShiftMenuItemRepository shiftMenuItemRepository,
        ShiftMenuQuotaAdjustmentRepository shiftMenuQuotaAdjustmentRepository,
        BranchServiceSessionRepository branchServiceSessionRepository,
        BranchPublicApi branchPublicApi,
        JdbcClient jdbcClient
    ) {
        this(
            dailyMenuRepository,
            dishRepository,
            comboRepository,
            categoryRepository,
            branchDishRepository,
            shiftMenuAssignmentRepository,
            shiftMenuItemRepository,
            shiftMenuQuotaAdjustmentRepository,
            branchServiceSessionRepository,
            branchPublicApi,
            jdbcClient,
            (PlatformTransactionManager) null,
            null
        );
    }

    private DailyMenuServiceImpl(
        DailyMenuRepository dailyMenuRepository,
        DishRepository dishRepository,
        ComboRepository comboRepository,
        CategoryRepository categoryRepository,
        BranchDishRepository branchDishRepository,
        ShiftMenuAssignmentRepository shiftMenuAssignmentRepository,
        ShiftMenuItemRepository shiftMenuItemRepository,
        ShiftMenuQuotaAdjustmentRepository shiftMenuQuotaAdjustmentRepository,
        BranchServiceSessionRepository branchServiceSessionRepository,
        BranchPublicApi branchPublicApi,
        JdbcClient jdbcClient,
        PlatformTransactionManager transactionManager,
        ObjectProvider<StockAvailabilityPort> stockAvailability
    ) {
        this.dailyMenuRepository = dailyMenuRepository;
        this.dishRepository = dishRepository;
        this.comboRepository = comboRepository;
        this.categoryRepository = categoryRepository;
        this.branchDishRepository = branchDishRepository;
        this.shiftMenuAssignmentRepository = shiftMenuAssignmentRepository;
        this.shiftMenuItemRepository = shiftMenuItemRepository;
        this.shiftMenuQuotaAdjustmentRepository = shiftMenuQuotaAdjustmentRepository;
        this.branchServiceSessionRepository = branchServiceSessionRepository;
        this.branchPublicApi = branchPublicApi;
        this.jdbcClient = jdbcClient;
        this.transactionManager = transactionManager;
        this.stockAvailability = stockAvailability;
    }

    @Override
    public DailyMenuDto createMenu(UUID tenantId, CreateDailyMenuRequest request) {
        List<String> normalizedDefaultDays = resolveNormalizedDefaultDays(request);
        boolean replaceConflicts = Boolean.TRUE.equals(request.replaceDefaultDayConflicts());
        validateDefaultDaysUniqueness(tenantId, request.branchId(), normalizedDefaultDays, null, replaceConflicts);

        DailyMenu menu = new DailyMenu(
            tenantId,
            request.branchId(),
            request.name().trim(),
            request.description(),
            request.dayOfWeek(),
            request.priceMode(),
            request.packagePrice(),
            request.isTemplate(),
            true
        );
        menu.setFullCatalog(false);
        menu.setDefaultDayOfWeek(normalizedDefaultDays.isEmpty() ? null : normalizedDefaultDays.getFirst());

        applyMenuItemsAndCombos(tenantId, menu, request);

        DailyMenu saved = dailyMenuRepository.saveAndFlush(menu);
        saveDefaultDaysForMenu(saved, normalizedDefaultDays, replaceConflicts);
        return toDailyMenuDto(saved, resolveBranchZoneId(saved.getBranchId()));
    }

    @Override
    public DailyMenuDto updateMenu(UUID tenantId, UUID menuId, CreateDailyMenuRequest request) {
        DailyMenu menu = dailyMenuRepository.findByIdAndTenantId(menuId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Menú Diario", menuId));

        List<String> normalizedDefaultDays = resolveNormalizedDefaultDays(request);
        boolean replaceConflicts = Boolean.TRUE.equals(request.replaceDefaultDayConflicts());
        UUID targetBranchId = menu.isFullCatalog() ? menu.getBranchId() : request.branchId();
        validateDefaultDaysUniqueness(tenantId, targetBranchId, normalizedDefaultDays, menuId, replaceConflicts);

        menu.setBranchId(targetBranchId);
        menu.setName(request.name().trim());
        menu.setDescription(request.description());
        menu.setDayOfWeek(request.dayOfWeek());
        menu.setDefaultDayOfWeek(normalizedDefaultDays.isEmpty() ? null : normalizedDefaultDays.getFirst());
        menu.setPriceMode(request.priceMode());
        menu.setPackagePrice(request.packagePrice());
        menu.setTemplate(request.isTemplate());

        if (!menu.isFullCatalog()) {
            menu.getItems().clear();
            menu.getCombos().clear();
            menu.getRules().clear();
            dailyMenuRepository.flush();
            applyMenuItemsAndCombos(tenantId, menu, request);
        }

        DailyMenu saved = dailyMenuRepository.saveAndFlush(menu);
        if (saved.isFullCatalog()) {
            syncFullCatalogMenuContents(saved, tenantId, saved.getBranchId());
            saved = dailyMenuRepository.saveAndFlush(saved);
        }

        saveDefaultDaysForMenu(saved, normalizedDefaultDays, replaceConflicts);
        syncOpenSessionsUsingMenu(saved);
        return toDailyMenuDto(saved, resolveBranchZoneId(saved.getBranchId()));
    }

    @Override
    public void deleteMenu(UUID tenantId, UUID menuId) {
        DailyMenu menu = dailyMenuRepository.findByIdAndTenantId(menuId, tenantId)
            .filter(m -> !m.isDeleted())
            .orElseThrow(() -> new EntityNotFoundException("Menú Diario", menuId));
        if (menu.isFullCatalog()) {
            throw new BusinessRuleException("No se puede eliminar la lista predeterminada 'Catálogo Completo'.");
        }
        menu.markDeleted(TenantContextHolder.getUserId());
        menu.setDefaultDayOfWeek(null);
        deleteDefaultDaysForMenu(menu.getId());
        dailyMenuRepository.save(menu);
    }

    DailyMenuDto toDailyMenuDto(DailyMenu menu) {
        return toDailyMenuDto(menu, resolveBranchZoneId(menu.getBranchId()));
    }

    void archiveMenuCleanup(DailyMenu menu) {
        menu.setDefaultDayOfWeek(null);
        deleteDefaultDaysForMenu(menu.getId());
    }

    @Override
    public DailyMenuDto cloneMenu(UUID tenantId, UUID menuId, UUID targetBranchId, String newName) {
        return duplicateMenu(tenantId, menuId, targetBranchId, newName);
    }

    @Override
    public DailyMenuDto duplicateMenu(UUID tenantId, UUID menuId, UUID targetBranchId, String newName) {
        DailyMenu source = dailyMenuRepository.findByIdAndTenantId(menuId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Menú Diario", menuId));

        UUID resolvedBranchId = targetBranchId != null ? targetBranchId : source.getBranchId();
        if (source.isFullCatalog() && resolvedBranchId != null) {
            syncFullCatalogMenuContents(source, tenantId, resolvedBranchId);
        }

        String resolvedName;
        if (newName != null && !newName.isBlank()) {
            resolvedName = newName.trim();
        } else {
            String base = source.getName();
            String suffix = " (Copia)";
            if (base.length() + suffix.length() > 120) {
                base = base.substring(0, 120 - suffix.length());
            }
            resolvedName = base + suffix;
        }

        DailyMenu copy = new DailyMenu(
            tenantId,
            resolvedBranchId,
            resolvedName,
            source.getDescription(),
            source.getDayOfWeek(),
            source.getPriceMode(),
            source.getPackagePrice(),
            source.isTemplate(),
            true
        );
        copy.setFullCatalog(false);
        copy.setDefaultDayOfWeek(null);
        copy.setSelectionMode(source.getSelectionMode());

        for (DailyMenuRule srcRule : source.getRules()) {
            copy.addRule(new DailyMenuRule(copy, srcRule.getRuleType(), srcRule.getTargetValue(), srcRule.getSortOrder()));
        }

        for (DailyMenuItem srcItem : source.getItems()) {
            DailyMenuItem itemCopy = new DailyMenuItem(
                copy,
                srcItem.getDish(),
                srcItem.getCourseType(),
                srcItem.getSuggestedQuota(),
                srcItem.getOverridePrice(),
                srcItem.isMandatoryInPackage(),
                srcItem.getSortOrder()
            );
            itemCopy.setAllowIndividualSale(srcItem.isAllowIndividualSale());
            itemCopy.setUnlimited(srcItem.isUnlimited());
            copy.addItem(itemCopy);
        }

        for (DailyMenuCombo srcCombo : source.getCombos()) {
            copy.addCombo(new DailyMenuCombo(copy, srcCombo.getComboId(), srcCombo.getSortOrder()));
        }

        DailyMenu saved = dailyMenuRepository.save(copy);
        return toDailyMenuDto(saved, resolveBranchZoneId(resolvedBranchId));
    }

    private void applyMenuItemsAndCombos(UUID tenantId, DailyMenu menu, CreateDailyMenuRequest request) {
        SalesListSelectionMode mode = request.resolvedSelectionMode();
        menu.setSelectionMode(mode);

        Set<String> seenRuleKeys = new HashSet<>();
        int ruleOrder = 0;
        for (SalesListRuleDto ruleDto : request.resolvedRules()) {
            if (ruleDto == null || ruleDto.ruleType() == null || ruleDto.targetValue() == null) {
                continue;
            }
            String normalizedType = ruleDto.ruleType().trim().toUpperCase(Locale.ROOT);
            String rawTarget = ruleDto.targetValue().trim();
            if (rawTarget.isBlank()) {
                continue;
            }
            String normalizedTarget;
            switch (normalizedType) {
                case "CATEGORY" -> {
                    UUID catId;
                    try {
                        catId = UUID.fromString(rawTarget);
                    } catch (IllegalArgumentException ex) {
                        throw new ValidationException("Categoría inválida en regla de lista de ventas: " + rawTarget);
                    }
                    categoryRepository.findByIdAndTenantId(catId, tenantId)
                        .orElseThrow(() -> new EntityNotFoundException("Categoría", catId));
                    normalizedTarget = catId.toString();
                }
                case "ITEM_TYPE" -> {
                    normalizedTarget = rawTarget.toUpperCase(Locale.ROOT);
                    if (!Set.of("SERVICE", "PHYSICAL_DIRECT", "PHYSICAL_PREPARED", "PHYSICAL_PRODUCT").contains(normalizedTarget)) {
                        throw new ValidationException("Tipado inválido en regla de lista de ventas: " + rawTarget);
                    }
                }
                default -> throw new ValidationException("Tipo de regla inválido en lista de ventas: " + ruleDto.ruleType());
            }
            if (seenRuleKeys.add(normalizedType + ":" + normalizedTarget)) {
                menu.addRule(new DailyMenuRule(menu, normalizedType, normalizedTarget, ruleOrder++));
            }
        }

        Set<CourseType> presentCourses = new HashSet<>();
        if (request.items() != null) {
            for (CreateDailyMenuItemRequest itemReq : request.items()) {
                if (mode == SalesListSelectionMode.EXCLUDE && itemReq.overridePrice() != null) {
                    throw new ValidationException("No se permiten precios especiales en listas de venta en modo EXCLUSIÓN.");
                }
                if (itemReq.overridePrice() != null && itemReq.overridePrice().compareTo(BigDecimal.ZERO) < 0) {
                    throw new ValidationException("El precio personalizado del ítem en la lista no puede ser negativo.");
                }
                Dish dish = dishRepository.findByIdAndTenantId(itemReq.dishId(), tenantId)
                    .orElseThrow(() -> new EntityNotFoundException("Ítem", itemReq.dishId()));

                boolean isExclude = mode == SalesListSelectionMode.EXCLUDE;
                DailyMenuItem item = new DailyMenuItem(
                    menu,
                    dish,
                    isExclude ? null : itemReq.courseType(),
                    isExclude ? 0 : itemReq.suggestedQuota(),
                    isExclude ? null : itemReq.overridePrice(),
                    !isExclude && itemReq.isMandatoryInPackage(),
                    itemReq.sortOrder()
                );
                item.setAllowIndividualSale(isExclude || itemReq.resolvedAllowIndividualSale());
                item.setUnlimited(isExclude || itemReq.resolvedIsUnlimited());
                menu.addItem(item);
                if (!isExclude && itemReq.courseType() != null) {
                    presentCourses.add(itemReq.courseType());
                }
            }
        }

        if (request.comboIds() != null && !request.comboIds().isEmpty()) {
            int comboOrder = 0;
            Set<UUID> seenCombos = new HashSet<>();
            for (UUID comboId : request.comboIds()) {
                if (comboId == null || !seenCombos.add(comboId)) {
                    continue;
                }
                Combo combo = comboRepository.findByIdAndTenantId(comboId, tenantId)
                    .orElseThrow(() -> new EntityNotFoundException("Combo", comboId));
                if (mode == SalesListSelectionMode.INCLUDE) {
                    for (ComboItem ci : combo.getItems()) {
                        if ("MENU_COURSE".equalsIgnoreCase(ci.getSelectionSource()) && ci.getCourseType() != null) {
                            if (!presentCourses.contains(ci.getCourseType())) {
                                throw new BusinessRuleException(
                                    "El combo armable '" + combo.getName() + "' requiere al menos un ítem del tiempo '" +
                                    ci.getCourseType() + "' dentro de la lista."
                                );
                            }
                        }
                    }
                }
                menu.addCombo(new DailyMenuCombo(menu, combo.getId(), comboOrder++));
            }
        }
    }

    @Override
    public List<DailyMenuDto> findMenus(UUID tenantId, UUID branchId, Boolean templateOnly) {
        if (branchId != null) {
            ensureAndSyncFullCatalogMenuEntity(tenantId, branchId);
        }
        ZoneId branchZone = resolveBranchZoneId(branchId);
        List<DailyMenu> rawMenus = dailyMenuRepository.findMenus(tenantId, branchId, templateOnly);

        // BUG-902: Evitar devolver duplicados de "Carta Completa" si coexiste una fila tenant-wide y una branch-specific
        DailyMenu chosenFullCatalog = null;
        for (DailyMenu m : rawMenus) {
            if (m.isFullCatalog()) {
                if (chosenFullCatalog == null) {
                    chosenFullCatalog = m;
                } else if (branchId != null && branchId.equals(m.getBranchId())
                    && !branchId.equals(chosenFullCatalog.getBranchId())) {
                    chosenFullCatalog = m;
                }
            }
        }

        UUID chosenFullId = chosenFullCatalog != null ? chosenFullCatalog.getId() : null;
        return rawMenus.stream()
            .filter(m -> !m.isFullCatalog() || Objects.equals(m.getId(), chosenFullId))
            .map(m -> toDailyMenuDto(m, branchZone))
            .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public DailyMenuDto getMenuById(UUID menuId) {
        DailyMenu menu = dailyMenuRepository.findById(menuId)
            .orElseThrow(() -> new EntityNotFoundException("Menú Diario", menuId));
        return toDailyMenuDto(menu, resolveBranchZoneId(menu.getBranchId()));
    }

    @Override
    public DailyMenuDto ensureFullCatalogMenu(UUID tenantId, UUID branchId) {
        DailyMenu fullMenu = ensureAndSyncFullCatalogMenuEntity(tenantId, branchId);
        return toDailyMenuDto(fullMenu, resolveBranchZoneId(branchId));
    }

    @Override
    public SuggestedMenuResponse getSuggestedMenuForToday(UUID tenantId, UUID branchId) {
        return getSuggestedMenuForToday(tenantId, branchId, Instant.now());
    }

    SuggestedMenuResponse getSuggestedMenuForToday(UUID tenantId, UUID branchId, Instant referenceInstant) {
        ZoneId zoneId = resolveBranchZoneId(branchId);
        LocalDate serviceDate = referenceInstant.atZone(zoneId).toLocalDate();
        DayOfWeek todayDow = serviceDate.getDayOfWeek();
        String dayKey = todayDow.name();

        DailyMenu fallbackFullCatalog = ensureAndSyncFullCatalogMenuEntity(tenantId, branchId);

        DailyMenu suggested = null;
        if (branchId != null) {
            suggested = findDefaultMenusByDayScope(tenantId, branchId, dayKey)
                .stream().findFirst().orElse(null);
        }
        if (suggested == null) {
            suggested = findDefaultMenusByDayScope(tenantId, null, dayKey)
                .stream().findFirst().orElse(null);
        }

        return new SuggestedMenuResponse(
            branchId,
            zoneId.getId(),
            serviceDate,
            dayKey,
            suggested != null ? toDailyMenuDto(suggested, zoneId) : null,
            toDailyMenuDto(fallbackFullCatalog, zoneId),
            suggested != null
        );
    }

    @Override
    public BranchServiceSessionDto configureServiceSession(
        UUID tenantId,
        UUID userId,
        ConfigureServiceSessionRequest request
    ) {
        UUID branchId = request.branchId();
        String mode = request.resolvedMenuMode();
        if (!"FULL_CATALOG".equals(mode) && !"DAILY_MENU".equals(mode)) {
            throw new ValidationException("Modo de menú inválido: " + mode + ". Valores permitidos: FULL_CATALOG, DAILY_MENU");
        }
        List<UUID> requestedMenuIds = request.resolvedMenuIds();
        if ("DAILY_MENU".equals(mode) && requestedMenuIds.isEmpty()) {
            throw new ValidationException("Debe seleccionar al menos una plantilla de Menú del Día para el modo DAILY_MENU");
        }

        List<DailyMenu> targetMenus = new ArrayList<>();
        if ("DAILY_MENU".equals(mode)) {
            for (UUID mid : requestedMenuIds) {
                DailyMenu m = dailyMenuRepository.findByIdAndTenantId(mid, tenantId)
                    .orElseThrow(() -> new EntityNotFoundException("Plantilla de Menú", mid));
                targetMenus.add(m);
            }
            if (targetMenus.size() == 1 && targetMenus.getFirst().isFullCatalog()) {
                mode = "FULL_CATALOG";
            } else if (targetMenus.size() > 1) {
                if (targetMenus.stream().anyMatch(DailyMenu::isFullCatalog)) {
                    throw new ValidationException("Menú incompatible: 'Catálogo Completo' no puede combinarse con otras listas o menús en la misma jornada.");
                }
                validateNoMenuOverlap(tenantId, targetMenus);
            }
        }

        if ("FULL_CATALOG".equals(mode)) {
            DailyMenu fullMenu = null;
            if (!requestedMenuIds.isEmpty()) {
                Optional<DailyMenu> requestedMenu = dailyMenuRepository.findByIdAndTenantId(requestedMenuIds.getFirst(), tenantId);
                if (requestedMenu.isPresent() && requestedMenu.get().isFullCatalog()) {
                    fullMenu = requestedMenu.get();
                    syncFullCatalogMenuContents(fullMenu, tenantId, branchId);
                    fullMenu = dailyMenuRepository.saveAndFlush(fullMenu);
                }
            }
            if (fullMenu == null) {
                fullMenu = ensureAndSyncFullCatalogMenuEntity(tenantId, branchId);
            }
            targetMenus = List.of(fullMenu);
        }

        DailyMenu primaryMenu = targetMenus.getFirst();
        LocalDate serviceDate = resolveBranchServiceDate(branchId);

        BranchServiceSession session = branchServiceSessionRepository.findOpenSessionByBranch(tenantId, branchId)
            .orElseGet(() -> new BranchServiceSession(
                tenantId,
                branchId,
                serviceDate,
                "FULL_CATALOG",
                null,
                "CONFIGURED",
                userId,
                request.notes()
            ));

        session.setMenuMode(mode);
        session.setDailyMenuId(primaryMenu.getId());
        session.setConfiguredBy(userId);
        session.setNotes(request.notes());
        session = branchServiceSessionRepository.saveAndFlush(session);

        saveSessionMenus(session.getId(), targetMenus);

        Optional<ShiftMenuAssignment> existingAssignmentOpt = shiftMenuAssignmentRepository.findByServiceSessionId(session.getId());
        if (existingAssignmentOpt.isPresent()) {
            shiftMenuAssignmentRepository.delete(existingAssignmentOpt.get());
            shiftMenuAssignmentRepository.flush();
        }

        instantiateMenusForServiceSession(
            tenantId,
            branchId,
            session.getId(),
            null,
            targetMenus,
            request.customQuotas(),
            request.unlimitedDishIds(),
            userId
        );

        return toServiceSessionDto(session);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<BranchServiceSessionDto> getActiveServiceSession(UUID tenantId, UUID branchId) {
        return branchServiceSessionRepository.findOpenSessionByBranch(tenantId, branchId)
            .map(this::toServiceSessionDto);
    }

    @Override
    @Transactional(readOnly = true)
    public List<BranchServiceSessionDto> listServiceSessions(UUID tenantId, UUID branchId, int limit) {
        if (tenantId == null || branchId == null) {
            return List.of();
        }
        return branchServiceSessionRepository
            .findByTenantIdAndBranchIdOrderByCreatedAtDesc(tenantId, branchId, PageRequest.of(0, Math.max(1, limit)))
            .stream()
            .map(this::toServiceSessionDto)
            .toList();
    }

    @Override
    public BranchServiceSessionDto attachCashShiftToServiceSession(
        UUID tenantId,
        UUID branchId,
        UUID cashShiftId,
        UUID menuTemplateId,
        Map<UUID, Integer> customQuotas,
        UUID openedBy,
        boolean allowAutoFullCatalog
    ) {
        Optional<BranchServiceSession> existingOpt = branchServiceSessionRepository.findOpenSessionByBranch(tenantId, branchId);
        BranchServiceSession session;

        if (menuTemplateId != null) {
            if (existingOpt.isEmpty()) {
                DailyMenu template = dailyMenuRepository.findByIdAndTenantId(menuTemplateId, tenantId)
                    .orElseThrow(() -> new EntityNotFoundException("Plantilla de Menú", menuTemplateId));

                String sessionMode = template.isFullCatalog() ? "FULL_CATALOG" : "DAILY_MENU";
                if (template.isFullCatalog()) {
                    syncFullCatalogMenuContents(template, tenantId, branchId);
                    template = dailyMenuRepository.saveAndFlush(template);
                }

                session = branchServiceSessionRepository.saveAndFlush(new BranchServiceSession(
                    tenantId,
                    branchId,
                    resolveBranchServiceDate(branchId),
                    sessionMode,
                    template.getId(),
                    "ACTIVE",
                    openedBy,
                    null
                ));
                saveSessionMenus(session.getId(), List.of(template));
                instantiateForServiceSession(tenantId, branchId, session.getId(), cashShiftId, template.getId(), customQuotas, List.of(), openedBy);
            } else {
                session = activateSessionAndEnsureAssignment(existingOpt.get(), openedBy);
            }
            return toServiceSessionDto(session);
        }

        if (existingOpt.isEmpty()) {
            if (!allowAutoFullCatalog) {
                throw new BusinessRuleException(
                    "El administrador aún no ha configurado la jornada ni la lista de ventas para esta sucursal."
                );
            }
            SuggestedMenuResponse suggested = getSuggestedMenuForToday(tenantId, branchId);
            if (suggested.hasDefaultForToday() && suggested.suggestedMenu() != null) {
                DailyMenu suggestedMenu = dailyMenuRepository.findByIdAndTenantId(suggested.suggestedMenu().id(), tenantId)
                    .orElse(null);
                if (suggestedMenu != null) {
                    session = branchServiceSessionRepository.saveAndFlush(new BranchServiceSession(
                        tenantId,
                        branchId,
                        resolveBranchServiceDate(branchId),
                        suggestedMenu.isFullCatalog() ? "FULL_CATALOG" : "DAILY_MENU",
                        suggestedMenu.getId(),
                        "ACTIVE",
                        openedBy,
                        "Jornada automática según menú predeterminado del día"
                    ));
                    saveSessionMenus(session.getId(), List.of(suggestedMenu));
                    instantiateForServiceSession(tenantId, branchId, session.getId(), cashShiftId, suggestedMenu.getId(), Map.of(), List.of(), openedBy);
                    return toServiceSessionDto(session);
                }
            }

            DailyMenu fullMenu = ensureAndSyncFullCatalogMenuEntity(tenantId, branchId);
            session = branchServiceSessionRepository.saveAndFlush(new BranchServiceSession(
                tenantId,
                branchId,
                resolveBranchServiceDate(branchId),
                "FULL_CATALOG",
                fullMenu.getId(),
                "ACTIVE",
                openedBy,
                "Jornada automática Catálogo Completo"
            ));
            saveSessionMenus(session.getId(), List.of(fullMenu));
            instantiateForServiceSession(tenantId, branchId, session.getId(), cashShiftId, fullMenu.getId(), Map.of(), List.of(), openedBy);
            return toServiceSessionDto(session);
        }

        session = activateSessionAndEnsureAssignment(existingOpt.get(), openedBy);
        return toServiceSessionDto(session);
    }

    private BranchServiceSession activateSessionAndEnsureAssignment(BranchServiceSession session, UUID actorId) {
        BranchServiceSession activeSession = session;
        if (!"ACTIVE".equals(activeSession.getStatus())) {
            activeSession.setStatus("ACTIVE");
            activeSession.setActivatedAt(Instant.now());
            activeSession = branchServiceSessionRepository.save(activeSession);
        }
        if (isSessionFullCatalog(activeSession) && shiftMenuAssignmentRepository.findByServiceSessionId(activeSession.getId()).isEmpty()) {
            DailyMenu fullMenu = activeSession.getDailyMenuId() != null
                ? dailyMenuRepository.findById(activeSession.getDailyMenuId())
                    .orElseGet(() -> ensureAndSyncFullCatalogMenuEntity(session.getTenantId(), session.getBranchId()))
                : ensureAndSyncFullCatalogMenuEntity(activeSession.getTenantId(), activeSession.getBranchId());
            if (activeSession.getDailyMenuId() == null) {
                activeSession.setDailyMenuId(fullMenu.getId());
                activeSession = branchServiceSessionRepository.save(activeSession);
            }
            UUID assignedBy = actorId != null ? actorId : activeSession.getConfiguredBy();
            if (assignedBy != null) {
                instantiateForServiceSession(
                    activeSession.getTenantId(),
                    activeSession.getBranchId(),
                    activeSession.getId(),
                    null,
                    fullMenu.getId(),
                    Map.of(),
                    List.of(),
                    assignedBy
                );
            }
        }
        return activeSession;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<BranchServiceSessionDto> findServiceSession(UUID tenantId, UUID sessionId) {
        return branchServiceSessionRepository.findByIdAndTenantId(sessionId, tenantId).map(this::toServiceSessionDto);
    }

    @Override
    public BranchServiceSessionDto closeServiceSession(UUID tenantId, UUID sessionId) {
        BranchServiceSession session = branchServiceSessionRepository.findByIdAndTenantId(sessionId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Jornada de Sucursal", sessionId));
        if ("CLOSED".equals(session.getStatus())) {
            return toServiceSessionDto(session);
        }
        session.setStatus("CLOSED");
        session.setClosedAt(Instant.now());
        return toServiceSessionDto(branchServiceSessionRepository.save(session));
    }

    @Override
    public ShiftMenuDto instantiateTemplateForShift(
        UUID tenantId,
        UUID branchId,
        UUID cashShiftId,
        UUID menuTemplateId,
        Map<UUID, Integer> customQuotas,
        UUID assignedBy
    ) {
        Optional<ShiftMenuAssignment> existing = shiftMenuAssignmentRepository.findByCashShiftId(cashShiftId);
        if (existing.isPresent()) {
            throw new ResourceConflictException("El turno ya cuenta con un menú asignado.");
        }

        return instantiateForServiceSession(
            tenantId,
            branchId,
            null,
            cashShiftId,
            menuTemplateId,
            customQuotas,
            List.of(),
            assignedBy
        );
    }

    private ShiftMenuDto instantiateForServiceSession(
        UUID tenantId,
        UUID branchId,
        UUID serviceSessionId,
        UUID cashShiftId,
        UUID menuTemplateId,
        Map<UUID, Integer> customQuotas,
        List<UUID> unlimitedDishIds,
        UUID assignedBy
    ) {
        DailyMenu template = dailyMenuRepository.findByIdAndTenantId(menuTemplateId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Plantilla de Menú", menuTemplateId));
        return instantiateMenusForServiceSession(
            tenantId,
            branchId,
            serviceSessionId,
            cashShiftId,
            List.of(template),
            customQuotas,
            unlimitedDishIds,
            assignedBy
        );
    }

    private ShiftMenuDto instantiateMenusForServiceSession(
        UUID tenantId,
        UUID branchId,
        UUID serviceSessionId,
        UUID cashShiftId,
        List<DailyMenu> templates,
        Map<UUID, Integer> customQuotas,
        List<UUID> unlimitedDishIds,
        UUID assignedBy
    ) {
        DailyMenu primaryTemplate = templates.getFirst();
        List<DailyMenu> resolvedTemplates = new ArrayList<>();
        for (DailyMenu t : templates) {
            if (t.isFullCatalog() && branchId != null) {
                syncFullCatalogMenuContents(t, tenantId, branchId);
                t = dailyMenuRepository.saveAndFlush(t);
            }
            resolvedTemplates.add(t);
        }
        primaryTemplate = resolvedTemplates.getFirst();

        ShiftMenuAssignment assignment = new ShiftMenuAssignment(
            tenantId,
            branchId,
            cashShiftId,
            primaryTemplate.getId(),
            assignedBy
        );
        assignment.setServiceSessionId(serviceSessionId);

        Set<UUID> unlimitedSet = unlimitedDishIds != null ? new HashSet<>(unlimitedDishIds) : Set.of();
        Set<UUID> addedDishIds = new HashSet<>();

        for (DailyMenu template : resolvedTemplates) {
            for (ResolvedMenuDish resolved : resolveEffectiveDishesForMenu(tenantId, branchId, template)) {
                Dish dish = resolved.dish();
                if (!dish.isActive() || !addedDishIds.add(dish.getId())) {
                    continue;
                }

                boolean isUnlimited = resolved.unlimited() || unlimitedSet.contains(dish.getId());
                int initialQuota = isUnlimited
                    ? 0
                    : ((customQuotas != null && customQuotas.containsKey(dish.getId()))
                        ? customQuotas.get(dish.getId())
                        : resolved.suggestedQuota());

                BigDecimal effectivePrice = resolveEffectivePriceForAmount(resolved.overridePrice(), dish, branchId);

                ShiftMenuItem shiftItem = new ShiftMenuItem(
                    assignment,
                    dish,
                    resolved.courseType(),
                    initialQuota,
                    initialQuota,
                    0,
                    effectivePrice,
                    !isUnlimited && initialQuota <= 0
                );
                shiftItem.setAllowIndividualSale(resolved.allowIndividualSale());
                shiftItem.setUnlimited(isUnlimited);
                assignment.addItem(shiftItem);
            }
        }

        ShiftMenuAssignment saved = shiftMenuAssignmentRepository.save(assignment);
        return toShiftMenuDto(saved, resolvedTemplates);
    }

    private BigDecimal resolveEffectivePrice(DailyMenuItem templateItem, Dish dish, UUID branchId) {
        return resolveEffectivePriceForAmount(templateItem != null ? templateItem.getOverridePrice() : null, dish, branchId);
    }

    private BigDecimal resolveEffectivePriceForAmount(BigDecimal overridePrice, Dish dish, UUID branchId) {
        if (overridePrice != null) {
            return overridePrice;
        }
        if (branchId != null) {
            Optional<BranchDish> branchOverride = branchDishRepository.findByBranchIdAndDishId(branchId, dish.getId());
            if (branchOverride.isPresent() && branchOverride.get().getPriceOverride() != null) {
                return branchOverride.get().getPriceOverride();
            }
        }
        return dish.getSalePrice();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ShiftMenuDto> getShiftMenu(UUID cashShiftId) {
        Optional<ShiftMenuAssignment> direct = shiftMenuAssignmentRepository.findByCashShiftId(cashShiftId);
        if (direct.isPresent()) {
            return direct.map(this::resolveAndMapAssignment);
        }
        Optional<UUID> sessionIdOpt = resolveServiceSessionIdForShift(cashShiftId);
        if (sessionIdOpt.isPresent()) {
            return shiftMenuAssignmentRepository.findByServiceSessionId(sessionIdOpt.get())
                .map(this::resolveAndMapAssignment);
        }
        UUID tenantId = TenantContextHolder.getTenantId();
        UUID branchId = TenantContextHolder.getBranchId();
        if (tenantId != null && branchId != null) {
            return branchServiceSessionRepository.findOpenSessionByBranch(tenantId, branchId)
                .flatMap(s -> shiftMenuAssignmentRepository.findByServiceSessionId(s.getId()))
                .map(this::resolveAndMapAssignment);
        }
        return Optional.empty();
    }

    private Optional<UUID> resolveServiceSessionIdForShift(UUID cashShiftId) {
        if (jdbcClient == null || cashShiftId == null) {
            return Optional.empty();
        }
        try {
            return jdbcClient.sql("SELECT service_session_id FROM cash_shifts WHERE id = :id")
                .param("id", cashShiftId)
                .query(UUID.class)
                .optional();
        } catch (Exception ignored) {
            return Optional.empty();
        }
    }

    private ShiftMenuDto resolveAndMapAssignment(ShiftMenuAssignment assignment) {
        List<DailyMenu> menus = new ArrayList<>();
        if (assignment.getServiceSessionId() != null) {
            for (UUID menuId : findSessionMenuIds(assignment.getServiceSessionId())) {
                dailyMenuRepository.findById(menuId).ifPresent(menus::add);
            }
        }
        if (menus.isEmpty() && assignment.getMenuId() != null) {
            dailyMenuRepository.findById(assignment.getMenuId()).ifPresent(menus::add);
        }
        return toShiftMenuDto(assignment, menus);
    }

    @Override
    public ShiftMenuItemDto adjustQuota(UUID shiftId, UUID itemId, int quantityDelta, String reason, UUID supervisorId) {
        ShiftMenuItem item = shiftMenuItemRepository.findById(itemId)
            .orElseThrow(() -> new EntityNotFoundException("Ítem de Menú de Turno", itemId));

        int rows = shiftMenuItemRepository.adjustQuota(itemId, quantityDelta, item.getVersion());
        if (rows == 0) {
            throw new ResourceConflictException("Conflicto de concurrencia al actualizar cupos en el turno.");
        }

        ShiftMenuQuotaAdjustment adjustment = new ShiftMenuQuotaAdjustment(
            item,
            supervisorId,
            quantityDelta,
            reason
        );
        shiftMenuQuotaAdjustmentRepository.save(adjustment);

        ShiftMenuItem updated = shiftMenuItemRepository.findById(itemId)
            .orElseThrow(() -> new EntityNotFoundException("Ítem de Menú de Turno", itemId));

        return toShiftMenuItemDto(updated);
    }

    @Override
    public void enforceAndDecrementQuota(UUID cashShiftId, UUID dishId, int quantity) {
        enforceAndDecrementQuota(null, cashShiftId, dishId, quantity);
    }

    @Override
    public void enforceAndDecrementQuota(UUID branchId, UUID cashShiftId, UUID dishId, int quantity) {
        if (dishId == null || quantity <= 0) {
            return;
        }

        Optional<ShiftMenuItem> shiftItemOpt = findItemForSale(branchId, cashShiftId, dishId);

        if (shiftItemOpt.isEmpty()) {
            return;
        }

        ShiftMenuItem item = shiftItemOpt.get();
        if (item.isUnlimited()) {
            if (shiftMenuItemRepository.incrementUnlimitedSoldCount(item.getId(), quantity) > 0) {
                return;
            }
            UUID itemId = item.getId();
            ShiftMenuItem reloaded = shiftMenuItemRepository.findById(itemId)
                .orElseThrow(() -> new EntityNotFoundException("Ítem de Lista / Menú", itemId));
            if (reloaded.isUnlimited()) {
                throw new ResourceConflictException("No se pudo actualizar el contador de ventas del ítem ilimitado: " + reloaded.getDish().getName());
            }
            decrementLimitedItemQuota(reloaded, quantity);
            return;
        }
        decrementLimitedItemQuota(item, quantity);
    }

    @Override
    @Transactional(readOnly = true)
    public void assertWithinCounter(UUID branchId, UUID cashShiftId, UUID dishId, int quantity) {
        if (dishId == null || quantity <= 0) {
            return;
        }
        findItemForSale(branchId, cashShiftId, dishId)
            .filter(item -> !item.isUnlimited())
            .ifPresent(item -> {
                Integer covered = counterServings(item.getAssignment(), List.of(item)).get(dishId);
                if (covered != null && quantity > covered) {
                    throw new ItemSoldOutException(
                        "En el mostrador solo quedan " + covered + " de '" + item.getDish().getName() + "'.");
                }
            });
    }

    private Optional<ShiftMenuItem> findItemForSale(UUID branchId, UUID cashShiftId, UUID dishId) {
        Optional<ShiftMenuItem> shiftItemOpt = cashShiftId != null
            ? shiftMenuItemRepository.findByCashShiftIdAndDishId(cashShiftId, dishId)
            : Optional.empty();

        if (shiftItemOpt.isEmpty() && cashShiftId != null) {
            Optional<UUID> sessionIdOpt = resolveServiceSessionIdForShift(cashShiftId);
            if (sessionIdOpt.isPresent()) {
                shiftItemOpt = shiftMenuItemRepository.findByServiceSessionIdAndDishId(sessionIdOpt.get(), dishId);
            }
        }

        if (shiftItemOpt.isEmpty() && branchId != null) {
            UUID tenantId = TenantContextHolder.getTenantId();
            if (tenantId != null) {
                Optional<BranchServiceSession> sessionOpt = branchServiceSessionRepository.findOpenSessionByBranch(tenantId, branchId);
                if (sessionOpt.isPresent()) {
                    shiftItemOpt = shiftMenuItemRepository.findByServiceSessionIdAndDishId(sessionOpt.get().getId(), dishId);
                }
            }
        }

        return shiftItemOpt;
    }

    /** Lo que el mostrador alcanza a cubrir de los ítems con cupo de una asignación. */
    private Map<UUID, Integer> counterServings(ShiftMenuAssignment assignment, List<ShiftMenuItem> items) {
        StockAvailabilityPort port = stockAvailability != null ? stockAvailability.getIfAvailable() : null;
        List<UUID> limited = items.stream().filter(item -> !item.isUnlimited()).map(item -> item.getDish().getId()).toList();
        if (port == null || limited.isEmpty()) {
            return Map.of();
        }
        return port.counterServings(assignment.getTenantId(), assignment.getBranchId(), limited);
    }

    private void decrementLimitedItemQuota(ShiftMenuItem item, int quantity) {
        if (!item.isUnlimited() && (item.getCurrentQuota() < quantity || item.isSoldOut())) {
            throw new ItemSoldOutException(
                "El ítem '" + item.getDish().getName() + "' solo dispone de " +
                item.getCurrentQuota() + " unidades disponibles y se solicitaron " + quantity + "."
            );
        }

        UUID itemId = item.getId();
        int updatedRows = shiftMenuItemRepository.decrementQuota(itemId, quantity, item.getVersion());
        if (updatedRows == 0) {
            ShiftMenuItem reloaded = shiftMenuItemRepository.findById(itemId)
                .orElseThrow(() -> new EntityNotFoundException("Ítem de Lista / Menú", itemId));
            if (!reloaded.isUnlimited() && (reloaded.getCurrentQuota() < quantity || reloaded.isSoldOut())) {
                throw new ItemSoldOutException(
                    "El ítem '" + reloaded.getDish().getName() + "' solo dispone de " +
                    reloaded.getCurrentQuota() + " unidades disponibles y se solicitaron " + quantity + "."
                );
            }
            throw new ResourceConflictException("Conflicto concurrente al decrementar cupo para el ítem: " + reloaded.getDish().getName());
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ShiftMenuItemDto> findShiftMenuItem(UUID cashShiftId, UUID dishId) {
        Optional<ShiftMenuItem> direct = shiftMenuItemRepository.findByCashShiftIdAndDishId(cashShiftId, dishId);
        if (direct.isPresent()) {
            return direct.map(this::toShiftMenuItemDto);
        }
        return resolveServiceSessionIdForShift(cashShiftId)
            .flatMap(sessionId -> shiftMenuItemRepository.findByServiceSessionIdAndDishId(sessionId, dishId))
            .map(this::toShiftMenuItemDto);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<BigDecimal> findActiveDailyMenuOverridePrice(
        UUID tenantId,
        UUID branchId,
        UUID cashShiftId,
        UUID dishId
    ) {
        if (tenantId == null || dishId == null) {
            return Optional.empty();
        }
        Optional<BranchServiceSession> sessionOpt = branchId != null
            ? branchServiceSessionRepository.findOpenSessionByBranch(tenantId, branchId)
            : Optional.empty();
        if (sessionOpt.isPresent() && isSessionFullCatalog(sessionOpt.get())) {
            return Optional.empty();
        }
        List<DailyMenu> sessionMenus = sessionOpt.isPresent()
            ? resolveSessionMenuEntities(sessionOpt.get())
            : List.of();
        for (DailyMenu menu : sessionMenus) {
            if (menu.isFullCatalog() || menu.getSelectionMode() == SalesListSelectionMode.EXCLUDE) {
                continue;
            }
            for (DailyMenuItem item : menu.getItems()) {
                if (item.getDish().getId().equals(dishId) && item.getOverridePrice() != null) {
                    return Optional.of(item.getOverridePrice());
                }
            }
        }
        return Optional.empty();
    }

    // -------------------------------------------------------------------------
    // Materialización de FULL_CATALOG & Regla de Proyección Estricta
    // -------------------------------------------------------------------------

    boolean isSessionFullCatalog(BranchServiceSession session) {
        if (session == null) {
            return false;
        }
        if ("FULL_CATALOG".equalsIgnoreCase(session.getMenuMode())) {
            return true;
        }
        if (session.getDailyMenuId() != null) {
            return dailyMenuRepository.findById(session.getDailyMenuId())
                .map(DailyMenu::isFullCatalog)
                .orElse(false);
        }
        return false;
    }

    @Transactional(readOnly = true)
    Optional<ShiftMenuAssignment> findActiveSpecificDailyMenuAssignment(UUID tenantId, UUID branchId) {
        Optional<BranchServiceSession> sessionOpt = branchServiceSessionRepository.findOpenSessionByBranch(tenantId, branchId);
        if (sessionOpt.isEmpty() || isSessionFullCatalog(sessionOpt.get())) {
            return Optional.empty();
        }
        return shiftMenuAssignmentRepository.findByServiceSessionId(sessionOpt.get().getId());
    }

    DailyMenu ensureAndSyncFullCatalogMenuEntity(UUID tenantId, UUID branchId) {
        Optional<DailyMenu> existingOpt = resolveExistingFullCatalogMenu(tenantId, branchId);
        DailyMenu fullMenu;
        if (existingOpt.isPresent()) {
            fullMenu = existingOpt.get();
        } else {
            ReentrantLock lock = fullCatalogLocks.computeIfAbsent(
                fullCatalogLockKey(tenantId, branchId),
                ignored -> new ReentrantLock()
            );
            lock.lock();
            try {
                fullMenu = resolveExistingFullCatalogMenu(tenantId, branchId)
                    .orElseGet(() -> createOrAdoptFullCatalogMenuSafely(tenantId, branchId));
            } finally {
                lock.unlock();
            }
        }

        boolean changed = syncFullCatalogMenuContents(fullMenu, tenantId, branchId);
        if (changed || fullMenu.getId() == null) {
            return dailyMenuRepository.saveAndFlush(fullMenu);
        }
        return fullMenu;
    }

    private String fullCatalogLockKey(UUID tenantId, UUID branchId) {
        return tenantId + ":" + (branchId != null ? branchId : "TENANT");
    }

    private DailyMenu createOrAdoptFullCatalogMenuSafely(UUID tenantId, UUID branchId) {
        if (transactionManager != null) {
            TransactionTemplate requiresNew = new TransactionTemplate(transactionManager);
            requiresNew.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
            try {
                UUID createdId = requiresNew.execute(status -> {
                    DailyMenu isolated = resolveExistingFullCatalogMenu(tenantId, branchId)
                        .orElseGet(() -> createOrAdoptFullCatalogMenuInternal(tenantId, branchId));
                    boolean synced = syncFullCatalogMenuContents(isolated, tenantId, branchId);
                    if (synced || isolated.getId() == null) {
                        isolated = dailyMenuRepository.saveAndFlush(isolated);
                    }
                    return isolated.getId();
                });
                if (createdId != null) {
                    return dailyMenuRepository.findByIdAndTenantId(createdId, tenantId)
                        .orElseGet(() -> resolveExistingFullCatalogMenu(tenantId, branchId)
                            .orElseThrow(() -> new EntityNotFoundException("Menú Diario", createdId)));
                }
            } catch (DataIntegrityViolationException | ObjectOptimisticLockingFailureException ex) {
                // En PostgreSQL, si la inserción/adopción falló por unicidad en REQUIRES_NEW,
                // la transacción del llamador sigue limpia y puede leer el registro ya confirmado.
                Optional<DailyMenu> winner = resolveExistingFullCatalogMenu(tenantId, branchId);
                if (winner.isPresent()) {
                    return winner.get();
                }
                // Si el tenant/sucursal aún no están confirmados (ej. test @Transactional), crear en la tx actual.
                return createOrAdoptFullCatalogMenuInCurrentTx(tenantId, branchId);
            }
        }
        return createOrAdoptFullCatalogMenuInCurrentTx(tenantId, branchId);
    }

    private DailyMenu createOrAdoptFullCatalogMenuInCurrentTx(UUID tenantId, UUID branchId) {
        try {
            return createOrAdoptFullCatalogMenuInternal(tenantId, branchId);
        } catch (DataIntegrityViolationException | ObjectOptimisticLockingFailureException ex) {
            return resolveExistingFullCatalogMenu(tenantId, branchId)
                .orElseThrow(() -> ex);
        }
    }

    private DailyMenu createOrAdoptFullCatalogMenuInternal(UUID tenantId, UUID branchId) {
        // Si llega con branchId != null y solo existía una Carta Completa a nivel tenant (branchId == null)
        // y ninguna otra sucursal tiene Carta Completa propia, adoptarla para esa sucursal evitando duplicados.
        if (branchId != null) {
            List<DailyMenu> tenantWide = dailyMenuRepository.findFullCatalogMenusForTenant(tenantId);
            List<DailyMenu> allFull = dailyMenuRepository.findAllFullCatalogMenusByTenant(tenantId);
            if (!tenantWide.isEmpty() && allFull.size() == tenantWide.size()) {
                DailyMenu reusable = tenantWide.getFirst();
                reusable.setBranchId(branchId);
                return dailyMenuRepository.saveAndFlush(reusable);
            }
        }

        DailyMenu created = new DailyMenu(
            tenantId,
            branchId,
            FULL_CATALOG_NAME,
            "Lista automática con el catálogo completo activo",
            null,
            PriceMode.INDIVIDUAL_ITEMS,
            null,
            true,
            true
        );
        created.setFullCatalog(true);
        return dailyMenuRepository.saveAndFlush(created);
    }

    private Optional<DailyMenu> resolveExistingFullCatalogMenu(UUID tenantId, UUID branchId) {
        if (branchId != null) {
            return dailyMenuRepository.findFullCatalogMenusForBranch(tenantId, branchId).stream().findFirst();
        }
        List<DailyMenu> tenantWide = dailyMenuRepository.findFullCatalogMenusForTenant(tenantId);
        if (!tenantWide.isEmpty()) {
            return Optional.of(tenantWide.getFirst());
        }
        return dailyMenuRepository.findAllFullCatalogMenusByTenant(tenantId).stream().findFirst();
    }

    private boolean syncFullCatalogMenuContents(DailyMenu fullMenu, UUID tenantId, UUID branchId) {
        List<Dish> activeDishes = branchId != null
            ? dishRepository.findActiveDishesForBranch(tenantId, branchId)
            : dishRepository.findByTenantIdOrderByNameAsc(tenantId).stream()
                .filter(Dish::isActive)
                .toList();

        Map<UUID, Boolean> branchAvailability = new HashMap<>();
        if (branchId != null) {
            for (BranchDish bd : branchDishRepository.findByTenantIdAndBranchId(tenantId, branchId)) {
                branchAvailability.put(bd.getDishId(), bd.isAvailable());
            }
        }

        Set<UUID> validDishIds = new HashSet<>();
        for (Dish d : activeDishes) {
            if (Boolean.FALSE.equals(branchAvailability.get(d.getId()))) {
                continue;
            }
            validDishIds.add(d.getId());
        }

        boolean modified = fullMenu.getItems().removeIf(item -> !validDishIds.contains(item.getDish().getId()));
        Set<UUID> existingDishIds = fullMenu.getItems().stream()
            .map(i -> i.getDish().getId())
            .collect(Collectors.toSet());

        int nextSort = fullMenu.getItems().stream()
            .mapToInt(DailyMenuItem::getSortOrder)
            .max()
            .orElse(0) + 1;

        for (Dish d : activeDishes) {
            if (validDishIds.contains(d.getId()) && !existingDishIds.contains(d.getId())) {
                DailyMenuItem item = new DailyMenuItem(fullMenu, d, null, 0, null, false, nextSort++);
                item.setAllowIndividualSale(true);
                item.setUnlimited(true);
                fullMenu.addItem(item);
                existingDishIds.add(d.getId());
                modified = true;
            }
        }

        List<Combo> activeCombos = comboRepository.findActiveCombosForBranch(tenantId, branchId);
        Set<UUID> validComboIds = activeCombos.stream().map(Combo::getId).collect(Collectors.toSet());

        if (fullMenu.getCombos().removeIf(c -> !validComboIds.contains(c.getComboId()))) {
            modified = true;
        }
        Set<UUID> existingComboIds = fullMenu.getCombos().stream()
            .map(DailyMenuCombo::getComboId)
            .collect(Collectors.toSet());

        int nextComboSort = fullMenu.getCombos().stream()
            .mapToInt(DailyMenuCombo::getSortOrder)
            .max()
            .orElse(-1) + 1;

        for (Combo c : activeCombos) {
            if (!existingComboIds.contains(c.getId())) {
                fullMenu.addCombo(new DailyMenuCombo(fullMenu, c.getId(), nextComboSort++));
                existingComboIds.add(c.getId());
                modified = true;
            }
        }
        return modified;
    }

    void onDishCreatedOrActivated(Dish dish) {
        if (dish == null || !dish.isActive()) {
            return;
        }

        List<DailyMenu> fullMenus = dailyMenuRepository.findAllFullCatalogMenusByTenant(dish.getTenantId());
        for (DailyMenu fm : fullMenus) {
            if (dish.getBranchId() == null || dish.getBranchId().equals(fm.getBranchId())) {
                if (fm.getBranchId() != null && isDishDisabledInBranch(fm.getBranchId(), dish.getId())) {
                    continue;
                }
                addDishToFullCatalogMenuIfAbsent(fm, dish);
                dailyMenuRepository.save(fm);
            }
        }

        List<BranchServiceSession> openSessions = branchServiceSessionRepository.findOpenSessionsByTenant(dish.getTenantId());
        for (BranchServiceSession session : openSessions) {
            if (dish.getBranchId() != null && !dish.getBranchId().equals(session.getBranchId())) {
                continue;
            }
            if (isSessionFullCatalog(session)) {
                if (isDishDisabledInBranch(session.getBranchId(), dish.getId())) {
                    continue;
                }
                DailyMenu fullMenu = resolveOrBindFullCatalogMenuForSession(session);
                addDishToFullCatalogMenuIfAbsent(fullMenu, dish);
                dailyMenuRepository.save(fullMenu);
                addDishToFullCatalogSessionAssignment(session, fullMenu, dish);
                continue;
            }
            for (DailyMenu menu : resolveSessionMenuEntities(session)) {
                if (menu.getSelectionMode() == SalesListSelectionMode.EXCLUDE || !menu.getRules().isEmpty()) {
                    syncOpenSessionsUsingMenu(menu);
                }
            }
        }
    }

    void onDishUpdated(Dish dish) {
        if (dish == null) {
            return;
        }
        if (dish.isActive()) {
            onDishCreatedOrActivated(dish);
        }

        List<BranchServiceSession> openSessions = branchServiceSessionRepository.findOpenSessionsByTenant(dish.getTenantId());
        for (BranchServiceSession session : openSessions) {
            if (dish.getBranchId() != null && !dish.getBranchId().equals(session.getBranchId())) {
                continue;
            }
            if (!isSessionFullCatalog(session)) {
                for (DailyMenu menu : resolveSessionMenuEntities(session)) {
                    if (menu.getSelectionMode() == SalesListSelectionMode.EXCLUDE || !menu.getRules().isEmpty()) {
                        syncOpenSessionsUsingMenu(menu);
                    }
                }
                boolean availableInManualSession = dish.isActive() && !dish.isDeleted()
                    && !isDishDisabledInBranch(session.getBranchId(), dish.getId());
                if (!availableInManualSession) {
                    shiftMenuAssignmentRepository.findByServiceSessionId(session.getId()).ifPresent(assignment -> {
                        assignment.getItems().stream()
                            .filter(i -> i.getDish().getId().equals(dish.getId()))
                            .findFirst()
                            .ifPresent(item -> {
                                item.setUnlimited(false);
                                item.setCurrentQuota(0);
                                item.setSoldOut(true);
                                shiftMenuAssignmentRepository.save(assignment);
                            });
                    });
                }
                continue;
            }
            boolean available = dish.isActive() && !dish.isDeleted() && !isDishDisabledInBranch(session.getBranchId(), dish.getId());
            shiftMenuAssignmentRepository.findByServiceSessionId(session.getId()).ifPresent(assignment -> {
                Optional<ShiftMenuItem> existingOpt = assignment.getItems().stream()
                    .filter(i -> i.getDish().getId().equals(dish.getId()))
                    .findFirst();
                if (existingOpt.isPresent()) {
                    ShiftMenuItem item = existingOpt.get();
                    item.setEffectivePrice(resolveEffectivePrice(null, dish, session.getBranchId()));
                    if (!available) {
                        item.setUnlimited(false);
                        item.setCurrentQuota(0);
                        item.setSoldOut(true);
                    } else {
                        item.setUnlimited(true);
                        item.setSoldOut(false);
                    }
                    shiftMenuAssignmentRepository.save(assignment);
                }
            });
        }
    }

    void onBranchOverrideUpdated(UUID tenantId, UUID branchId, Dish dish) {
        if (dish == null || branchId == null) {
            return;
        }
        boolean available = dish.isActive() && !isDishDisabledInBranch(branchId, dish.getId());
        branchServiceSessionRepository.findOpenSessionByBranch(tenantId, branchId).ifPresent(session -> {
            if (!isSessionFullCatalog(session)) {
                return;
            }
            if (available) {
                DailyMenu fullMenu = resolveOrBindFullCatalogMenuForSession(session);
                addDishToFullCatalogMenuIfAbsent(fullMenu, dish);
                dailyMenuRepository.save(fullMenu);
                addDishToFullCatalogSessionAssignment(session, fullMenu, dish);
            }
            shiftMenuAssignmentRepository.findByServiceSessionId(session.getId()).ifPresent(assignment -> {
                assignment.getItems().stream()
                    .filter(i -> i.getDish().getId().equals(dish.getId()))
                    .findFirst()
                    .ifPresent(item -> {
                        item.setEffectivePrice(resolveEffectivePrice(null, dish, branchId));
                        if (!available) {
                            item.setUnlimited(false);
                            item.setCurrentQuota(0);
                            item.setSoldOut(true);
                        } else {
                            item.setUnlimited(true);
                            item.setSoldOut(false);
                        }
                        shiftMenuAssignmentRepository.save(assignment);
                    });
            });
        });
    }

    void onComboCreatedOrActivated(Combo combo) {
        if (combo == null || !combo.isActive()) {
            return;
        }
        List<DailyMenu> fullMenus = dailyMenuRepository.findAllFullCatalogMenusByTenant(combo.getTenantId());
        for (DailyMenu fm : fullMenus) {
            if (combo.getBranchId() == null || combo.getBranchId().equals(fm.getBranchId())) {
                addComboToFullCatalogMenuIfAbsent(fm, combo);
                dailyMenuRepository.save(fm);
            }
        }

        List<BranchServiceSession> openSessions = branchServiceSessionRepository.findOpenSessionsByTenant(combo.getTenantId());
        for (BranchServiceSession session : openSessions) {
            if (combo.getBranchId() != null && !combo.getBranchId().equals(session.getBranchId())) {
                continue;
            }
            if (!isSessionFullCatalog(session)) {
                continue;
            }
            DailyMenu fullMenu = resolveOrBindFullCatalogMenuForSession(session);
            addComboToFullCatalogMenuIfAbsent(fullMenu, combo);
            dailyMenuRepository.save(fullMenu);
        }
    }

    void onComboDeactivated(Combo combo) {
        if (combo == null) {
            return;
        }
        List<DailyMenu> fullMenus = dailyMenuRepository.findAllFullCatalogMenusByTenant(combo.getTenantId());
        for (DailyMenu fm : fullMenus) {
            boolean removed = fm.getCombos().removeIf(c -> c.getComboId().equals(combo.getId()));
            if (removed) {
                dailyMenuRepository.save(fm);
            }
        }
    }

    private DailyMenu resolveOrBindFullCatalogMenuForSession(BranchServiceSession session) {
        if (session.getDailyMenuId() != null) {
            Optional<DailyMenu> existing = dailyMenuRepository.findById(session.getDailyMenuId());
            if (existing.isPresent() && existing.get().isFullCatalog()) {
                return existing.get();
            }
        }
        DailyMenu fullMenu = ensureAndSyncFullCatalogMenuEntity(session.getTenantId(), session.getBranchId());
        session.setDailyMenuId(fullMenu.getId());
        branchServiceSessionRepository.save(session);
        return fullMenu;
    }

    private boolean isDishDisabledInBranch(UUID branchId, UUID dishId) {
        return branchDishRepository.findByBranchIdAndDishId(branchId, dishId)
            .map(bd -> !bd.isAvailable())
            .orElse(false);
    }

    private void addDishToFullCatalogMenuIfAbsent(DailyMenu fullMenu, Dish dish) {
        boolean exists = fullMenu.getItems().stream()
            .anyMatch(i -> i.getDish().getId().equals(dish.getId()));
        if (!exists) {
            int nextSort = fullMenu.getItems().stream()
                .mapToInt(DailyMenuItem::getSortOrder)
                .max()
                .orElse(0) + 1;
            DailyMenuItem item = new DailyMenuItem(fullMenu, dish, null, 0, null, false, nextSort);
            item.setAllowIndividualSale(true);
            item.setUnlimited(true);
            fullMenu.addItem(item);
        }
    }

    private void addComboToFullCatalogMenuIfAbsent(DailyMenu fullMenu, Combo combo) {
        boolean exists = fullMenu.getCombos().stream()
            .anyMatch(c -> c.getComboId().equals(combo.getId()));
        if (!exists) {
            int nextSort = fullMenu.getCombos().stream()
                .mapToInt(DailyMenuCombo::getSortOrder)
                .max()
                .orElse(-1) + 1;
            fullMenu.addCombo(new DailyMenuCombo(fullMenu, combo.getId(), nextSort));
        }
    }

    private void addDishToFullCatalogSessionAssignment(BranchServiceSession session, DailyMenu fullMenu, Dish dish) {
        ShiftMenuAssignment assignment = shiftMenuAssignmentRepository.findByServiceSessionId(session.getId())
            .orElseGet(() -> {
                UUID assignedBy = session.getConfiguredBy() != null ? session.getConfiguredBy() : UUID.randomUUID();
                ShiftMenuAssignment created = new ShiftMenuAssignment(
                    session.getTenantId(),
                    session.getBranchId(),
                    null,
                    fullMenu.getId(),
                    assignedBy
                );
                created.setServiceSessionId(session.getId());
                return created;
            });

        boolean alreadyPresent = assignment.getItems().stream()
            .anyMatch(i -> i.getDish().getId().equals(dish.getId()));
        if (!alreadyPresent) {
            BigDecimal effectivePrice = resolveEffectivePrice(null, dish, session.getBranchId());
            ShiftMenuItem shiftItem = new ShiftMenuItem(
                assignment,
                dish,
                null,
                0,
                0,
                0,
                effectivePrice,
                false
            );
            shiftItem.setAllowIndividualSale(true);
            shiftItem.setUnlimited(true);
            assignment.addItem(shiftItem);
            shiftMenuAssignmentRepository.save(assignment);
        }
    }

    private void syncOpenSessionsUsingMenu(DailyMenu menu) {
        List<BranchServiceSession> openSessions = branchServiceSessionRepository.findOpenSessionsByTenant(menu.getTenantId());
        for (BranchServiceSession session : openSessions) {
            List<UUID> sessionMenuIds = findSessionMenuIds(session.getId());
            boolean usesMenu = menu.getId().equals(session.getDailyMenuId()) || sessionMenuIds.contains(menu.getId());
            if (!usesMenu) {
                continue;
            }
            List<DailyMenu> allSessionMenus = resolveSessionMenuEntities(session);
            Set<UUID> siblingDishIds = new HashSet<>();
            for (DailyMenu other : allSessionMenus) {
                if (!other.getId().equals(menu.getId())) {
                    resolveEffectiveDishesForMenu(menu.getTenantId(), session.getBranchId(), other).stream()
                        .filter(i -> i.dish().isActive())
                        .forEach(i -> siblingDishIds.add(i.dish().getId()));
                }
            }

            shiftMenuAssignmentRepository.findByServiceSessionId(session.getId()).ifPresent(assignment -> {
                Map<UUID, ShiftMenuItem> existingByDish = assignment.getItems().stream()
                    .collect(Collectors.toMap(i -> i.getDish().getId(), i -> i, (a, b) -> a));

                Set<UUID> menuDishIds = new HashSet<>();
                for (ResolvedMenuDish resolved : resolveEffectiveDishesForMenu(menu.getTenantId(), session.getBranchId(), menu)) {
                    Dish dish = resolved.dish();
                    if (!dish.isActive()) {
                        continue;
                    }
                    menuDishIds.add(dish.getId());
                    boolean isUnlimited = resolved.unlimited();
                    BigDecimal effectivePrice = resolveEffectivePriceForAmount(resolved.overridePrice(), dish, session.getBranchId());
                    ShiftMenuItem existing = existingByDish.get(dish.getId());
                    if (existing != null) {
                        existing.setCourseType(resolved.courseType());
                        existing.setEffectivePrice(effectivePrice);
                        existing.setAllowIndividualSale(resolved.allowIndividualSale());
                        if (isUnlimited) {
                            existing.setUnlimited(true);
                            existing.setSoldOut(false);
                        } else if ("CONFIGURED".equalsIgnoreCase(session.getStatus())) {
                            existing.setUnlimited(false);
                            existing.setInitialQuota(resolved.suggestedQuota());
                            existing.setCurrentQuota(resolved.suggestedQuota());
                            existing.setSoldOut(resolved.suggestedQuota() <= 0);
                        }
                    } else {
                        int initialQuota = isUnlimited ? 0 : resolved.suggestedQuota();
                        ShiftMenuItem created = new ShiftMenuItem(
                            assignment,
                            dish,
                            resolved.courseType(),
                            initialQuota,
                            initialQuota,
                            0,
                            effectivePrice,
                            !isUnlimited && initialQuota <= 0
                        );
                        created.setAllowIndividualSale(resolved.allowIndividualSale());
                        created.setUnlimited(isUnlimited);
                        assignment.addItem(created);
                    }
                }

                if ("CONFIGURED".equalsIgnoreCase(session.getStatus())) {
                    assignment.getItems().removeIf(i ->
                        !menuDishIds.contains(i.getDish().getId()) && !siblingDishIds.contains(i.getDish().getId())
                    );
                } else {
                    for (ShiftMenuItem existingItem : assignment.getItems()) {
                        UUID dId = existingItem.getDish().getId();
                        if (!menuDishIds.contains(dId) && !siblingDishIds.contains(dId)
                            && (!existingItem.getDish().isActive() || (session.getBranchId() != null && isDishDisabledInBranch(session.getBranchId(), dId)))) {
                            existingItem.setUnlimited(false);
                            existingItem.setCurrentQuota(0);
                            existingItem.setSoldOut(true);
                        }
                    }
                }
                shiftMenuAssignmentRepository.save(assignment);
            });
        }
    }

    // -------------------------------------------------------------------------
    // Helpers de N-Menús por Jornada, Días Predeterminados, Zona Horaria y Mapeo
    // -------------------------------------------------------------------------

    private void validateNoMenuOverlap(UUID tenantId, List<DailyMenu> menus) {
        Map<UUID, String> dishOwners = new HashMap<>();
        Map<UUID, String> comboOwners = new HashMap<>();
        List<String> overlaps = new ArrayList<>();

        for (DailyMenu m : menus) {
            for (ResolvedMenuDish resolved : resolveEffectiveDishesForMenu(tenantId, m.getBranchId(), m)) {
                Dish dish = resolved.dish();
                if (dish == null || !dish.isActive()) {
                    continue;
                }
                String prev = dishOwners.putIfAbsent(dish.getId(), m.getName());
                if (prev != null) {
                    overlaps.add("Ítem '" + dish.getName() + "' en '" + prev + "' y '" + m.getName() + "'");
                }
            }
            for (UUID comboId : resolveEffectiveComboIdsForMenu(tenantId, m.getBranchId(), m)) {
                String prev = comboOwners.putIfAbsent(comboId, m.getName());
                if (prev != null) {
                    String comboName = comboRepository.findByIdAndTenantId(comboId, tenantId)
                        .map(Combo::getName)
                        .orElse(comboId.toString());
                    overlaps.add("Combo '" + comboName + "' en '" + prev + "' y '" + m.getName() + "'");
                }
            }
        }

        if (!overlaps.isEmpty()) {
            throw new ValidationException(
                "Lista de ventas incompatible: contiene ítems o combos repetidos ("
                + String.join("; ", overlaps.stream().distinct().limit(4).toList()) + ")."
            );
        }
    }

    private void saveSessionMenus(UUID sessionId, List<DailyMenu> menus) {
        if (jdbcClient == null || sessionId == null) {
            return;
        }
        branchServiceSessionRepository.flush();
        jdbcClient.sql("DELETE FROM branch_service_session_menus WHERE session_id = :sid")
            .param("sid", sessionId)
            .update();
        if (menus == null || menus.isEmpty()) {
            return;
        }
        int order = 0;
        Set<UUID> seen = new HashSet<>();
        for (DailyMenu m : menus) {
            if (m != null && m.getId() != null && seen.add(m.getId())) {
                jdbcClient.sql(
                    "INSERT INTO branch_service_session_menus (session_id, daily_menu_id, sort_order) VALUES (:sid, :mid, :sortOrder)"
                )
                    .param("sid", sessionId)
                    .param("mid", m.getId())
                    .param("sortOrder", order++)
                    .update();
            }
        }
    }

    private List<UUID> findSessionMenuIds(UUID sessionId) {
        if (jdbcClient == null || sessionId == null) {
            return List.of();
        }
        return jdbcClient.sql(
            "SELECT daily_menu_id FROM branch_service_session_menus WHERE session_id = :sid ORDER BY sort_order ASC"
        )
            .param("sid", sessionId)
            .query(UUID.class)
            .list();
    }

    private List<DailyMenu> resolveSessionMenuEntities(BranchServiceSession session) {
        if (session == null) {
            return List.of();
        }
        List<UUID> ids = findSessionMenuIds(session.getId());
        if (ids.isEmpty() && session.getDailyMenuId() != null) {
            ids = List.of(session.getDailyMenuId());
        }
        List<DailyMenu> result = new ArrayList<>();
        for (UUID id : ids) {
            dailyMenuRepository.findById(id).ifPresent(result::add);
        }
        return result;
    }

    private List<String> resolveNormalizedDefaultDays(CreateDailyMenuRequest request) {
        Set<String> days = new LinkedHashSet<>();
        if (request.defaultDaysOfWeek() != null && !request.defaultDaysOfWeek().isEmpty()) {
            for (String raw : request.defaultDaysOfWeek()) {
                String norm = normalizeDefaultDayOfWeek(raw);
                if (norm != null) {
                    days.add(norm);
                }
            }
        } else {
            String single = normalizeDefaultDayOfWeek(request.defaultDayOfWeek());
            if (single != null) {
                days.add(single);
            }
        }
        return List.copyOf(days);
    }

    private void validateDefaultDaysUniqueness(
        UUID tenantId,
        UUID branchId,
        List<String> days,
        UUID excludeMenuId,
        boolean replaceConflicts
    ) {
        if (days == null || days.isEmpty() || replaceConflicts) {
            return;
        }
        for (String day : days) {
            List<DailyMenu> conflicts = findDefaultMenusByDayScope(tenantId, branchId, day);
            for (DailyMenu existing : conflicts) {
                if (excludeMenuId == null || !existing.getId().equals(excludeMenuId)) {
                    throw new ResourceConflictException(
                        "Ya existe otro menú predeterminado ('" + existing.getName() + "') para el día " + day + "."
                    );
                }
            }
        }
    }

    private List<DailyMenu> findDefaultMenusByDayScope(UUID tenantId, UUID branchId, String normalizedDay) {
        if (normalizedDay == null) {
            return List.of();
        }
        Map<UUID, DailyMenu> found = new LinkedHashMap<>();
        if (jdbcClient != null) {
            String sql = branchId != null
                ? "SELECT dmd.daily_menu_id FROM daily_menu_default_days dmd "
                    + "JOIN daily_menus dm ON dm.id = dmd.daily_menu_id "
                    + "WHERE dmd.tenant_id = :tid AND dmd.branch_id = :bid AND UPPER(dmd.day_of_week) = UPPER(:day) AND dm.is_active = TRUE"
                : "SELECT dmd.daily_menu_id FROM daily_menu_default_days dmd "
                    + "JOIN daily_menus dm ON dm.id = dmd.daily_menu_id "
                    + "WHERE dmd.tenant_id = :tid AND dmd.branch_id IS NULL AND UPPER(dmd.day_of_week) = UPPER(:day) AND dm.is_active = TRUE";
            var stmt = jdbcClient.sql(sql).param("tid", tenantId).param("day", normalizedDay);
            if (branchId != null) {
                stmt = stmt.param("bid", branchId);
            }
            for (UUID menuId : stmt.query(UUID.class).list()) {
                dailyMenuRepository.findById(menuId).ifPresent(m -> found.putIfAbsent(m.getId(), m));
            }
        }
        List<DailyMenu> repoMatches = branchId != null
            ? dailyMenuRepository.findBranchDefaultMenusByDay(tenantId, branchId, normalizedDay)
            : dailyMenuRepository.findTenantDefaultMenusByDay(tenantId, normalizedDay);
        for (DailyMenu m : repoMatches) {
            found.putIfAbsent(m.getId(), m);
        }
        return List.copyOf(found.values());
    }

    private void saveDefaultDaysForMenu(DailyMenu menu, List<String> days, boolean replaceConflicts) {
        if (jdbcClient == null || menu == null || menu.getId() == null) {
            return;
        }
        dailyMenuRepository.flush();
        UUID tenantId = menu.getTenantId();
        UUID branchId = menu.getBranchId();

        Set<UUID> displacedMenuIds = new HashSet<>();
        if (replaceConflicts && days != null && !days.isEmpty()) {
            for (String day : days) {
                for (DailyMenu conflict : findDefaultMenusByDayScope(tenantId, branchId, day)) {
                    if (!conflict.getId().equals(menu.getId())) {
                        displacedMenuIds.add(conflict.getId());
                    }
                }
                String deleteConflictSql = branchId != null
                    ? "DELETE FROM daily_menu_default_days WHERE tenant_id = :tid AND branch_id = :bid AND UPPER(day_of_week) = UPPER(:day) AND daily_menu_id <> :mid"
                    : "DELETE FROM daily_menu_default_days WHERE tenant_id = :tid AND branch_id IS NULL AND UPPER(day_of_week) = UPPER(:day) AND daily_menu_id <> :mid";
                var delStmt = jdbcClient.sql(deleteConflictSql)
                    .param("tid", tenantId)
                    .param("day", day)
                    .param("mid", menu.getId());
                if (branchId != null) {
                    delStmt = delStmt.param("bid", branchId);
                }
                delStmt.update();
            }
        }

        deleteDefaultDaysForMenu(menu.getId());

        if (days != null) {
            for (String day : days) {
                String insertSql = branchId != null
                    ? "INSERT INTO daily_menu_default_days (daily_menu_id, tenant_id, branch_id, day_of_week) VALUES (:mid, :tid, :bid, :day)"
                    : "INSERT INTO daily_menu_default_days (daily_menu_id, tenant_id, branch_id, day_of_week) VALUES (:mid, :tid, NULL, :day)";
                var insStmt = jdbcClient.sql(insertSql)
                    .param("mid", menu.getId())
                    .param("tid", tenantId)
                    .param("day", day);
                if (branchId != null) {
                    insStmt = insStmt.param("bid", branchId);
                }
                insStmt.update();
            }
        }

        for (UUID displacedId : displacedMenuIds) {
            List<String> remaining = findDefaultDaysForMenu(displacedId, null);
            dailyMenuRepository.findById(displacedId).ifPresent(displaced -> {
                displaced.setDefaultDayOfWeek(remaining.isEmpty() ? null : remaining.getFirst());
                dailyMenuRepository.save(displaced);
            });
        }
    }

    private void deleteDefaultDaysForMenu(UUID menuId) {
        if (jdbcClient == null || menuId == null) {
            return;
        }
        jdbcClient.sql("DELETE FROM daily_menu_default_days WHERE daily_menu_id = :mid")
            .param("mid", menuId)
            .update();
    }

    private List<String> findDefaultDaysForMenu(UUID menuId, String fallbackSingleDay) {
        List<String> days = new ArrayList<>();
        if (jdbcClient != null && menuId != null) {
            days.addAll(
                jdbcClient.sql("SELECT day_of_week FROM daily_menu_default_days WHERE daily_menu_id = :mid ORDER BY day_of_week ASC")
                    .param("mid", menuId)
                    .query(String.class)
                    .list()
            );
        }
        if (days.isEmpty() && fallbackSingleDay != null && !fallbackSingleDay.isBlank()) {
            days.add(fallbackSingleDay.trim().toUpperCase(Locale.ROOT));
        }
        return List.copyOf(days);
    }

    static String normalizeDefaultDayOfWeek(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String normalized = Normalizer.normalize(raw.trim().toUpperCase(Locale.ROOT), Normalizer.Form.NFD)
            .replaceAll("\\p{M}", "");
        return switch (normalized) {
            case "MONDAY", "LUNES" -> DayOfWeek.MONDAY.name();
            case "TUESDAY", "MARTES" -> DayOfWeek.TUESDAY.name();
            case "WEDNESDAY", "MIERCOLES" -> DayOfWeek.WEDNESDAY.name();
            case "THURSDAY", "JUEVES" -> DayOfWeek.THURSDAY.name();
            case "FRIDAY", "VIERNES" -> DayOfWeek.FRIDAY.name();
            case "SATURDAY", "SABADO" -> DayOfWeek.SATURDAY.name();
            case "SUNDAY", "DOMINGO" -> DayOfWeek.SUNDAY.name();
            default -> throw new ValidationException(
                "Día de la semana inválido para defaultDayOfWeek: '" + raw +
                "'. Valores permitidos: MONDAY..SUNDAY o LUNES..DOMINGO."
            );
        };
    }

    private DailyMenuDto toDailyMenuDto(DailyMenu menu, ZoneId branchZone) {
        List<DailyMenuItemDto> items = menu.getItems().stream()
            .sorted(Comparator.comparingInt(DailyMenuItem::getSortOrder))
            .map(i -> new DailyMenuItemDto(
                i.getId(),
                i.getDish().getId(),
                i.getDish().getName(),
                i.getDish().getCode(),
                i.getCourseType(),
                i.getSuggestedQuota(),
                i.getOverridePrice(),
                i.isMandatoryInPackage(),
                i.getSortOrder(),
                i.isAllowIndividualSale(),
                i.isUnlimited()
            ))
            .toList();

        List<UUID> comboIds = menu.getCombos().stream()
            .sorted(Comparator.comparingInt(DailyMenuCombo::getSortOrder))
            .map(DailyMenuCombo::getComboId)
            .toList();

        List<String> defaultDays = findDefaultDaysForMenu(menu.getId(), menu.getDefaultDayOfWeek());
        String primaryDefaultDay = !defaultDays.isEmpty() ? defaultDays.getFirst() : menu.getDefaultDayOfWeek();

        DayOfWeek todayDow = LocalDate.now(branchZone).getDayOfWeek();
        boolean isDefaultForToday = menu.isActive()
            && defaultDays.stream().anyMatch(d -> todayDow.name().equalsIgnoreCase(d));

        List<SalesListRuleDto> ruleDtos = menu.getRules().stream()
            .sorted(Comparator.comparingInt(DailyMenuRule::getSortOrder))
            .map(r -> new SalesListRuleDto(r.getRuleType(), r.getTargetValue()))
            .toList();

        int resolvedCount = resolveEffectiveDishesForMenu(menu.getTenantId(), menu.getBranchId(), menu).size();

        return new DailyMenuDto(
            menu.getId(),
            menu.getTenantId(),
            menu.getBranchId(),
            menu.getName(),
            menu.getDescription(),
            menu.getDayOfWeek(),
            menu.getPriceMode(),
            menu.getPackagePrice(),
            menu.isTemplate(),
            menu.isActive(),
            menu.getCreatedAt(),
            menu.getUpdatedAt(),
            menu.getVersion(),
            items,
            comboIds,
            menu.isFullCatalog(),
            primaryDefaultDay,
            isDefaultForToday,
            defaultDays,
            menu.getSelectionMode(),
            ruleDtos,
            resolvedCount
        );
    }

    private record ResolvedMenuDish(
        Dish dish,
        boolean unlimited,
        int suggestedQuota,
        BigDecimal overridePrice,
        CourseType courseType,
        boolean allowIndividualSale
    ) {
    }

    private List<Dish> listActiveBranchDishes(UUID tenantId, UUID branchId) {
        List<Dish> activeDishes = branchId != null
            ? dishRepository.findActiveDishesForBranch(tenantId, branchId)
            : dishRepository.findByTenantIdOrderByNameAsc(tenantId).stream()
                .filter(Dish::isActive)
                .toList();

        Map<UUID, Boolean> branchAvailability = new HashMap<>();
        if (branchId != null) {
            for (BranchDish bd : branchDishRepository.findByTenantIdAndBranchId(tenantId, branchId)) {
                branchAvailability.put(bd.getDishId(), bd.isAvailable());
            }
        }

        List<Dish> available = new ArrayList<>();
        for (Dish d : activeDishes) {
            if (d.isActive() && !Boolean.FALSE.equals(branchAvailability.get(d.getId()))) {
                available.add(d);
            }
        }
        return available;
    }

    private boolean matchesAnyRule(Dish dish, List<DailyMenuRule> rules) {
        if (dish == null || rules == null || rules.isEmpty()) {
            return false;
        }
        for (DailyMenuRule rule : rules) {
            if ("CATEGORY".equalsIgnoreCase(rule.getRuleType())) {
                if (dish.getCategoryId() != null && dish.getCategoryId().toString().equalsIgnoreCase(rule.getTargetValue())) {
                    return true;
                }
            } else if ("ITEM_TYPE".equalsIgnoreCase(rule.getRuleType())) {
                String target = rule.getTargetValue() != null ? rule.getTargetValue().toUpperCase(Locale.ROOT) : "";
                boolean isService = dish.getItemType() == CatalogItemType.SERVICE;
                boolean matches = switch (target) {
                    case "SERVICE" -> isService;
                    case "PHYSICAL_PREPARED" -> !isService && dish.getInventoryStrategy() == InventoryStrategy.RECIPE_BOM_STRICT;
                    case "PHYSICAL_DIRECT" -> !isService && dish.getInventoryStrategy() != InventoryStrategy.RECIPE_BOM_STRICT;
                    case "PHYSICAL_PRODUCT" -> !isService;
                    default -> false;
                };
                if (matches) {
                    return true;
                }
            }
        }
        return false;
    }

    private List<ResolvedMenuDish> resolveEffectiveDishesForMenu(UUID tenantId, UUID branchId, DailyMenu menu) {
        if (menu == null) {
            return List.of();
        }
        if (menu.isFullCatalog()) {
            return listActiveBranchDishes(tenantId, branchId).stream()
                .map(d -> new ResolvedMenuDish(d, true, 0, null, null, true))
                .toList();
        }

        if (menu.getSelectionMode() == SalesListSelectionMode.EXCLUDE) {
            Set<UUID> excludedDishIds = menu.getItems().stream()
                .map(i -> i.getDish().getId())
                .collect(Collectors.toSet());
            List<DailyMenuRule> rules = menu.getRules();
            return listActiveBranchDishes(tenantId, branchId).stream()
                .filter(d -> !excludedDishIds.contains(d.getId()))
                .filter(d -> !matchesAnyRule(d, rules))
                .map(d -> new ResolvedMenuDish(d, true, 0, null, null, true))
                .toList();
        }

        List<ResolvedMenuDish> resolved = new ArrayList<>();
        Set<UUID> addedIds = new HashSet<>();
        for (DailyMenuItem item : menu.getItems().stream().sorted(Comparator.comparingInt(DailyMenuItem::getSortOrder)).toList()) {
            Dish d = item.getDish();
            if (d != null && d.isActive() && (branchId == null || !isDishDisabledInBranch(branchId, d.getId()))) {
                if (addedIds.add(d.getId())) {
                    resolved.add(new ResolvedMenuDish(
                        d,
                        item.isUnlimited(),
                        item.getSuggestedQuota(),
                        item.getOverridePrice(),
                        item.getCourseType(),
                        item.isAllowIndividualSale()
                    ));
                }
            }
        }

        List<DailyMenuRule> rules = menu.getRules();
        if (rules != null && !rules.isEmpty()) {
            for (Dish d : listActiveBranchDishes(tenantId, branchId)) {
                if (!addedIds.contains(d.getId()) && matchesAnyRule(d, rules)) {
                    addedIds.add(d.getId());
                    resolved.add(new ResolvedMenuDish(d, true, 0, null, null, true));
                }
            }
        }
        return resolved;
    }

    private List<UUID> resolveEffectiveComboIdsForMenu(UUID tenantId, UUID branchId, DailyMenu menu) {
        if (menu == null) {
            return List.of();
        }
        List<UUID> configuredComboIds = menu.getCombos().stream()
            .sorted(Comparator.comparingInt(DailyMenuCombo::getSortOrder))
            .map(DailyMenuCombo::getComboId)
            .toList();
        if (menu.getSelectionMode() == SalesListSelectionMode.EXCLUDE) {
            Set<UUID> excluded = new HashSet<>(configuredComboIds);
            return comboRepository.findActiveCombosForBranch(tenantId, branchId).stream()
                .map(Combo::getId)
                .filter(id -> !excluded.contains(id))
                .toList();
        }
        return configuredComboIds;
    }

    private ShiftMenuDto toShiftMenuDto(ShiftMenuAssignment assignment, List<DailyMenu> menus) {
        Map<UUID, Integer> covered = counterServings(assignment, assignment.getItems());
        List<ShiftMenuItemDto> items = assignment.getItems().stream()
            .map(item -> toShiftMenuItemDto(item, covered.get(item.getDish().getId())))
            .toList();

        List<DailyMenu> activeMenus = menus != null
            ? menus.stream().filter(Objects::nonNull).toList()
            : List.of();

        List<UUID> allComboIds = new ArrayList<>();
        Set<UUID> seenComboIds = new HashSet<>();
        for (DailyMenu menu : activeMenus) {
            for (UUID comboId : resolveEffectiveComboIdsForMenu(assignment.getTenantId(), assignment.getBranchId(), menu)) {
                if (seenComboIds.add(comboId)) {
                    allComboIds.add(comboId);
                }
            }
        }

        List<ComboDto> combos = List.of();
        if (!allComboIds.isEmpty()) {
            Map<UUID, String> dishNames = dishRepository.findByTenantId(assignment.getTenantId()).stream()
                .collect(Collectors.toMap(Dish::getId, Dish::getName, (a, b) -> a));
            Map<UUID, String> categoryNames = categoryRepository.findByTenantIdOrderBySortOrderAscNameAsc(assignment.getTenantId()).stream()
                .collect(Collectors.toMap(Category::getId, Category::getName, (a, b) -> a));

            comboRepository.findWithModifierGroupsByIdIn(allComboIds);

            combos = allComboIds.stream()
                .map(cid -> comboRepository.findByIdAndTenantId(cid, assignment.getTenantId()).orElse(null))
                .filter(c -> c != null && c.isActive())
                .map(c -> CatalogMapper.toComboDto(c, dishNames, categoryNames))
                .toList();
        }

        String joinedMenuNames = activeMenus.isEmpty()
            ? null
            : activeMenus.stream().map(DailyMenu::getName).collect(Collectors.joining(" + "));

        return new ShiftMenuDto(
            assignment.getId(),
            assignment.getTenantId(),
            assignment.getBranchId(),
            assignment.getCashShiftId(),
            assignment.getMenuId(),
            joinedMenuNames,
            assignment.getAssignedBy(),
            assignment.getAssignedAt(),
            items,
            assignment.getServiceSessionId(),
            combos
        );
    }

    private ShiftMenuItemDto toShiftMenuItemDto(ShiftMenuItem item) {
        return toShiftMenuItemDto(item, counterServings(item.getAssignment(), List.of(item)).get(item.getDish().getId()));
    }

    /** El cupo disponible nunca supera lo que hay en el mostrador ({@code covered} nulo: sin límite). */
    private ShiftMenuItemDto toShiftMenuItemDto(ShiftMenuItem item, Integer covered) {
        boolean capped = covered != null && !item.isUnlimited();
        return new ShiftMenuItemDto(
            item.getId(),
            item.getAssignment().getId(),
            item.getDish().getId(),
            item.getDish().getName(),
            item.getDish().getCode(),
            item.getCourseType(),
            item.getInitialQuota(),
            capped ? Math.min(item.getCurrentQuota(), covered) : item.getCurrentQuota(),
            item.getSoldCount(),
            item.getEffectivePrice(),
            item.isSoldOut() || (capped && covered == 0),
            item.getVersion(),
            item.isAllowIndividualSale(),
            item.isUnlimited()
        );
    }

    private BranchServiceSessionDto toServiceSessionDto(BranchServiceSession session) {
        ShiftMenuDto shiftMenu = shiftMenuAssignmentRepository.findByServiceSessionId(session.getId())
            .map(this::resolveAndMapAssignment)
            .orElse(null);

        List<DailyMenu> sessionMenus = resolveSessionMenuEntities(session);
        List<UUID> menuIds = sessionMenus.stream().map(DailyMenu::getId).toList();
        List<String> menuNames = sessionMenus.stream().map(DailyMenu::getName).toList();

        if (menuIds.isEmpty() && session.getDailyMenuId() != null) {
            menuIds = List.of(session.getDailyMenuId());
        }
        if (menuNames.isEmpty()) {
            String fallbackName = shiftMenu != null && shiftMenu.menuName() != null
                ? shiftMenu.menuName()
                : (session.getDailyMenuId() != null
                    ? dailyMenuRepository.findById(session.getDailyMenuId()).map(DailyMenu::getName).orElse(FULL_CATALOG_NAME)
                    : FULL_CATALOG_NAME);
            menuNames = List.of(fallbackName);
        }
        String joinedNames = String.join(" + ", menuNames);

        return new BranchServiceSessionDto(
            session.getId(),
            session.getTenantId(),
            session.getBranchId(),
            session.getServiceDate(),
            session.getMenuMode(),
            session.getDailyMenuId(),
            joinedNames,
            session.getStatus(),
            session.getConfiguredBy(),
            session.getNotes(),
            session.getCreatedAt(),
            session.getActivatedAt(),
            session.getClosedAt(),
            shiftMenu,
            menuIds,
            menuNames
        );
    }

    private LocalDate resolveBranchServiceDate(UUID branchId) {
        return LocalDate.now(resolveBranchZoneId(branchId));
    }

    private ZoneId resolveBranchZoneId(UUID branchId) {
        if (branchId == null) {
            return ZoneId.of(DEFAULT_TIMEZONE);
        }
        try {
            String tz = branchPublicApi.getBranchTimezone(branchId);
            return ZoneId.of(tz != null && !tz.isBlank() ? tz : DEFAULT_TIMEZONE);
        } catch (Exception ignored) {
            return ZoneId.of(DEFAULT_TIMEZONE);
        }
    }
}
