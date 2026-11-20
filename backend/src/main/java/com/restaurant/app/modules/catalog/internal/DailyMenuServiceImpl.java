package com.restaurant.app.modules.catalog.internal;

import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.common.exception.ItemSoldOutException;
import com.restaurant.app.core.common.exception.ResourceConflictException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.catalog.api.BranchServiceSessionDto;
import com.restaurant.app.modules.catalog.api.ComboDto;
import com.restaurant.app.modules.catalog.api.ConfigureServiceSessionRequest;
import com.restaurant.app.modules.catalog.api.CourseType;
import com.restaurant.app.modules.catalog.api.CreateDailyMenuItemRequest;
import com.restaurant.app.modules.catalog.api.CreateDailyMenuRequest;
import com.restaurant.app.modules.catalog.api.DailyMenuDto;
import com.restaurant.app.modules.catalog.api.DailyMenuItemDto;
import com.restaurant.app.modules.catalog.api.DailyMenuPublicApi;
import com.restaurant.app.modules.catalog.api.PriceMode;
import com.restaurant.app.modules.catalog.api.ShiftMenuDto;
import com.restaurant.app.modules.catalog.api.ShiftMenuItemDto;
import com.restaurant.app.modules.catalog.api.SuggestedMenuResponse;
import com.restaurant.app.modules.company.api.BranchPublicApi;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional
class DailyMenuServiceImpl implements DailyMenuPublicApi {

    private static final String DEFAULT_TIMEZONE = "America/La_Paz";
    private static final String FULL_CATALOG_NAME = "Carta Completa";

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
    }

    @Override
    public DailyMenuDto createMenu(UUID tenantId, CreateDailyMenuRequest request) {
        String normalizedDefaultDay = normalizeDefaultDayOfWeek(request.defaultDayOfWeek());
        validateDefaultDayOfWeekUniqueness(tenantId, request.branchId(), normalizedDefaultDay, null);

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
        menu.setDefaultDayOfWeek(normalizedDefaultDay);

        applyMenuItemsAndCombos(tenantId, menu, request);

        DailyMenu saved = dailyMenuRepository.save(menu);
        return toDailyMenuDto(saved, resolveBranchZoneId(saved.getBranchId()));
    }

    @Override
    public DailyMenuDto updateMenu(UUID tenantId, UUID menuId, CreateDailyMenuRequest request) {
        DailyMenu menu = dailyMenuRepository.findByIdAndTenantId(menuId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Menú Diario", menuId));

        String normalizedDefaultDay = normalizeDefaultDayOfWeek(request.defaultDayOfWeek());
        UUID targetBranchId = menu.isFullCatalog() ? menu.getBranchId() : request.branchId();
        validateDefaultDayOfWeekUniqueness(tenantId, targetBranchId, normalizedDefaultDay, menuId);

        menu.setBranchId(targetBranchId);
        menu.setName(request.name().trim());
        menu.setDescription(request.description());
        menu.setDayOfWeek(request.dayOfWeek());
        menu.setDefaultDayOfWeek(normalizedDefaultDay);
        menu.setPriceMode(request.priceMode());
        menu.setPackagePrice(request.packagePrice());
        menu.setTemplate(request.isTemplate());

        if (!menu.isFullCatalog()) {
            menu.getItems().clear();
            menu.getCombos().clear();
            dailyMenuRepository.flush();
            applyMenuItemsAndCombos(tenantId, menu, request);
        }

        DailyMenu saved = dailyMenuRepository.saveAndFlush(menu);
        if (saved.isFullCatalog()) {
            syncFullCatalogMenuContents(saved, tenantId, saved.getBranchId());
            saved = dailyMenuRepository.saveAndFlush(saved);
        }

        syncOpenSessionsUsingMenu(saved);
        return toDailyMenuDto(saved, resolveBranchZoneId(saved.getBranchId()));
    }

    @Override
    public void deleteMenu(UUID tenantId, UUID menuId) {
        DailyMenu menu = dailyMenuRepository.findByIdAndTenantId(menuId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Menú Diario", menuId));
        if (menu.isFullCatalog()) {
            throw new BusinessRuleException("No se puede eliminar el menú predeterminado 'Carta Completa'.");
        }
        menu.setActive(false);
        menu.setDefaultDayOfWeek(null);
        dailyMenuRepository.save(menu);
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
        Set<CourseType> presentCourses = new HashSet<>();
        if (request.items() != null) {
            for (CreateDailyMenuItemRequest itemReq : request.items()) {
                if (itemReq.overridePrice() != null && itemReq.overridePrice().compareTo(BigDecimal.ZERO) < 0) {
                    throw new ValidationException("El precio personalizado del plato en el menú no puede ser negativo.");
                }
                Dish dish = dishRepository.findByIdAndTenantId(itemReq.dishId(), tenantId)
                    .orElseThrow(() -> new EntityNotFoundException("Plato", itemReq.dishId()));

                DailyMenuItem item = new DailyMenuItem(
                    menu,
                    dish,
                    itemReq.courseType(),
                    itemReq.suggestedQuota(),
                    itemReq.overridePrice(),
                    itemReq.isMandatoryInPackage(),
                    itemReq.sortOrder()
                );
                item.setAllowIndividualSale(itemReq.resolvedAllowIndividualSale());
                item.setUnlimited(itemReq.resolvedIsUnlimited());
                menu.addItem(item);
                if (itemReq.courseType() != null) {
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
                for (ComboItem ci : combo.getItems()) {
                    if ("MENU_COURSE".equalsIgnoreCase(ci.getSelectionSource()) && ci.getCourseType() != null) {
                        if (!presentCourses.contains(ci.getCourseType())) {
                            throw new BusinessRuleException(
                                "El combo armable '" + combo.getName() + "' requiere al menos un plato del tiempo '" +
                                ci.getCourseType() + "' dentro del menú."
                            );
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
        return dailyMenuRepository.findMenus(tenantId, branchId, templateOnly).stream()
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
            suggested = dailyMenuRepository.findBranchDefaultMenusByDay(tenantId, branchId, dayKey)
                .stream().findFirst().orElse(null);
        }
        if (suggested == null) {
            suggested = dailyMenuRepository.findTenantDefaultMenusByDay(tenantId, dayKey)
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
        if ("DAILY_MENU".equals(mode) && request.dailyMenuId() == null) {
            throw new ValidationException("Debe seleccionar una plantilla de Menú del Día para el modo DAILY_MENU");
        }

        DailyMenu targetMenu = null;
        if ("DAILY_MENU".equals(mode)) {
            targetMenu = dailyMenuRepository.findByIdAndTenantId(request.dailyMenuId(), tenantId)
                .orElseThrow(() -> new EntityNotFoundException("Plantilla de Menú", request.dailyMenuId()));
            if (targetMenu.isFullCatalog()) {
                mode = "FULL_CATALOG";
            }
        }

        if ("FULL_CATALOG".equals(mode)) {
            if (request.dailyMenuId() != null && targetMenu == null) {
                Optional<DailyMenu> requestedMenu = dailyMenuRepository.findByIdAndTenantId(request.dailyMenuId(), tenantId);
                if (requestedMenu.isPresent() && requestedMenu.get().isFullCatalog()) {
                    targetMenu = requestedMenu.get();
                    syncFullCatalogMenuContents(targetMenu, tenantId, branchId);
                    targetMenu = dailyMenuRepository.saveAndFlush(targetMenu);
                }
            }
            if (targetMenu == null) {
                targetMenu = ensureAndSyncFullCatalogMenuEntity(tenantId, branchId);
            }
        }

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
        session.setDailyMenuId(targetMenu.getId());
        session.setConfiguredBy(userId);
        session.setNotes(request.notes());
        session = branchServiceSessionRepository.save(session);

        Optional<ShiftMenuAssignment> existingAssignmentOpt = shiftMenuAssignmentRepository.findByServiceSessionId(session.getId());
        if (existingAssignmentOpt.isPresent()) {
            shiftMenuAssignmentRepository.delete(existingAssignmentOpt.get());
            shiftMenuAssignmentRepository.flush();
        }

        instantiateForServiceSession(
            tenantId,
            branchId,
            session.getId(),
            null,
            targetMenu.getId(),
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

                session = branchServiceSessionRepository.save(new BranchServiceSession(
                    tenantId,
                    branchId,
                    resolveBranchServiceDate(branchId),
                    sessionMode,
                    template.getId(),
                    "ACTIVE",
                    openedBy,
                    null
                ));
                instantiateForServiceSession(tenantId, branchId, session.getId(), cashShiftId, template.getId(), customQuotas, List.of(), openedBy);
            } else {
                session = activateSessionAndEnsureAssignment(existingOpt.get(), openedBy);
            }
            return toServiceSessionDto(session);
        }

        if (existingOpt.isEmpty()) {
            if (!allowAutoFullCatalog) {
                throw new BusinessRuleException(
                    "El administrador aún no ha configurado la jornada ni el menú del día para esta sucursal."
                );
            }
            DailyMenu fullMenu = ensureAndSyncFullCatalogMenuEntity(tenantId, branchId);
            session = branchServiceSessionRepository.save(new BranchServiceSession(
                tenantId,
                branchId,
                resolveBranchServiceDate(branchId),
                "FULL_CATALOG",
                fullMenu.getId(),
                "ACTIVE",
                openedBy,
                "Jornada automática Carta Completa"
            ));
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

        if (template.isFullCatalog() && branchId != null) {
            syncFullCatalogMenuContents(template, tenantId, branchId);
            template = dailyMenuRepository.saveAndFlush(template);
        }

        ShiftMenuAssignment assignment = new ShiftMenuAssignment(
            tenantId,
            branchId,
            cashShiftId,
            template.getId(),
            assignedBy
        );
        assignment.setServiceSessionId(serviceSessionId);

        Set<UUID> unlimitedSet = unlimitedDishIds != null ? new HashSet<>(unlimitedDishIds) : Set.of();

        for (DailyMenuItem templateItem : template.getItems()) {
            Dish dish = templateItem.getDish();
            if (!dish.isActive()) {
                continue;
            }

            boolean isUnlimited = template.isFullCatalog() || templateItem.isUnlimited() || unlimitedSet.contains(dish.getId());
            int initialQuota = isUnlimited
                ? 0
                : ((customQuotas != null && customQuotas.containsKey(dish.getId()))
                    ? customQuotas.get(dish.getId())
                    : templateItem.getSuggestedQuota());

            BigDecimal effectivePrice = resolveEffectivePrice(templateItem, dish, branchId);

            ShiftMenuItem shiftItem = new ShiftMenuItem(
                assignment,
                dish,
                templateItem.getCourseType(),
                initialQuota,
                initialQuota,
                0,
                effectivePrice,
                !isUnlimited && initialQuota <= 0
            );
            shiftItem.setAllowIndividualSale(templateItem.isAllowIndividualSale());
            shiftItem.setUnlimited(isUnlimited);
            assignment.addItem(shiftItem);
        }

        ShiftMenuAssignment saved = shiftMenuAssignmentRepository.save(assignment);
        return toShiftMenuDto(saved, template);
    }

    private BigDecimal resolveEffectivePrice(DailyMenuItem templateItem, Dish dish, UUID branchId) {
        if (templateItem != null && templateItem.getOverridePrice() != null) {
            return templateItem.getOverridePrice();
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
        DailyMenu menu = assignment.getMenuId() != null
            ? dailyMenuRepository.findById(assignment.getMenuId()).orElse(null)
            : null;
        return toShiftMenuDto(assignment, menu);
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

        if (shiftItemOpt.isEmpty()) {
            return;
        }

        ShiftMenuItem item = shiftItemOpt.get();
        if (!item.isUnlimited() && (item.getCurrentQuota() < quantity || item.isSoldOut())) {
            throw new ItemSoldOutException(
                "El plato '" + item.getDish().getName() + "' solo dispone de " +
                item.getCurrentQuota() + " raciones y se solicitaron " + quantity + "."
            );
        }

        int updatedRows = shiftMenuItemRepository.decrementQuota(item.getId(), quantity, item.getVersion());
        if (updatedRows == 0) {
            ShiftMenuItem reloaded = shiftMenuItemRepository.findById(item.getId())
                .orElseThrow(() -> new EntityNotFoundException("Ítem de Menú", item.getId()));
            if (!reloaded.isUnlimited() && (reloaded.getCurrentQuota() < quantity || reloaded.isSoldOut())) {
                throw new ItemSoldOutException(
                    "El plato '" + reloaded.getDish().getName() + "' solo dispone de " +
                    reloaded.getCurrentQuota() + " raciones y se solicitaron " + quantity + "."
                );
            }
            throw new ResourceConflictException("Conflicto concurrente al decrementar cupo para el plato: " + reloaded.getDish().getName());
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
        Optional<DailyMenu> existingOpt = branchId != null
            ? dailyMenuRepository.findFullCatalogMenusForBranch(tenantId, branchId).stream().findFirst()
            : dailyMenuRepository.findFullCatalogMenusForTenant(tenantId).stream().findFirst();

        DailyMenu fullMenu = existingOpt.orElseGet(() -> {
            DailyMenu created = new DailyMenu(
                tenantId,
                branchId,
                FULL_CATALOG_NAME,
                "Menú automático con el catálogo completo activo",
                null,
                PriceMode.INDIVIDUAL_ITEMS,
                null,
                true,
                true
            );
            created.setFullCatalog(true);
            return dailyMenuRepository.save(created);
        });

        syncFullCatalogMenuContents(fullMenu, tenantId, branchId);
        return dailyMenuRepository.saveAndFlush(fullMenu);
    }

    private void syncFullCatalogMenuContents(DailyMenu fullMenu, UUID tenantId, UUID branchId) {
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

        fullMenu.getItems().removeIf(item -> !validDishIds.contains(item.getDish().getId()));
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
            }
        }

        List<Combo> activeCombos = comboRepository.findActiveCombosForBranch(tenantId, branchId);
        Set<UUID> validComboIds = activeCombos.stream().map(Combo::getId).collect(Collectors.toSet());

        fullMenu.getCombos().removeIf(c -> !validComboIds.contains(c.getComboId()));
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
            }
        }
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
            if (!isSessionFullCatalog(session)) {
                continue;
            }
            if (isDishDisabledInBranch(session.getBranchId(), dish.getId())) {
                continue;
            }

            DailyMenu fullMenu = resolveOrBindFullCatalogMenuForSession(session);
            addDishToFullCatalogMenuIfAbsent(fullMenu, dish);
            dailyMenuRepository.save(fullMenu);
            addDishToFullCatalogSessionAssignment(session, fullMenu, dish);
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
                continue;
            }
            boolean available = dish.isActive() && !isDishDisabledInBranch(session.getBranchId(), dish.getId());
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
            if (!menu.getId().equals(session.getDailyMenuId())) {
                continue;
            }
            shiftMenuAssignmentRepository.findByServiceSessionId(session.getId()).ifPresent(assignment -> {
                Map<UUID, ShiftMenuItem> existingByDish = assignment.getItems().stream()
                    .collect(Collectors.toMap(i -> i.getDish().getId(), i -> i, (a, b) -> a));

                Set<UUID> menuDishIds = new HashSet<>();
                for (DailyMenuItem templateItem : menu.getItems()) {
                    Dish dish = templateItem.getDish();
                    if (!dish.isActive()) {
                        continue;
                    }
                    menuDishIds.add(dish.getId());
                    boolean isUnlimited = menu.isFullCatalog() || templateItem.isUnlimited();
                    BigDecimal effectivePrice = resolveEffectivePrice(templateItem, dish, session.getBranchId());
                    ShiftMenuItem existing = existingByDish.get(dish.getId());
                    if (existing != null) {
                        existing.setCourseType(templateItem.getCourseType());
                        existing.setEffectivePrice(effectivePrice);
                        existing.setAllowIndividualSale(templateItem.isAllowIndividualSale());
                        if (isUnlimited) {
                            existing.setUnlimited(true);
                            existing.setSoldOut(false);
                        } else if ("CONFIGURED".equalsIgnoreCase(session.getStatus())) {
                            existing.setUnlimited(false);
                            existing.setInitialQuota(templateItem.getSuggestedQuota());
                            existing.setCurrentQuota(templateItem.getSuggestedQuota());
                            existing.setSoldOut(templateItem.getSuggestedQuota() <= 0);
                        }
                    } else {
                        int initialQuota = isUnlimited ? 0 : templateItem.getSuggestedQuota();
                        ShiftMenuItem created = new ShiftMenuItem(
                            assignment,
                            dish,
                            templateItem.getCourseType(),
                            initialQuota,
                            initialQuota,
                            0,
                            effectivePrice,
                            !isUnlimited && initialQuota <= 0
                        );
                        created.setAllowIndividualSale(templateItem.isAllowIndividualSale());
                        created.setUnlimited(isUnlimited);
                        assignment.addItem(created);
                    }
                }

                if ("CONFIGURED".equalsIgnoreCase(session.getStatus())) {
                    assignment.getItems().removeIf(i -> !menuDishIds.contains(i.getDish().getId()));
                }
                shiftMenuAssignmentRepository.save(assignment);
            });
        }
    }

    // -------------------------------------------------------------------------
    // Helpers de Día, Zona Horaria y Mapeo
    // -------------------------------------------------------------------------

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

    private void validateDefaultDayOfWeekUniqueness(UUID tenantId, UUID branchId, String normalizedDay, UUID excludeMenuId) {
        if (normalizedDay == null) {
            return;
        }
        List<DailyMenu> conflicts = branchId != null
            ? dailyMenuRepository.findBranchDefaultMenusByDay(tenantId, branchId, normalizedDay)
            : dailyMenuRepository.findTenantDefaultMenusByDay(tenantId, normalizedDay);

        for (DailyMenu existing : conflicts) {
            if (excludeMenuId == null || !existing.getId().equals(excludeMenuId)) {
                throw new ResourceConflictException(
                    "Ya existe otro menú predeterminado ('" + existing.getName() + "') para el día " + normalizedDay + "."
                );
            }
        }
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

        DayOfWeek todayDow = LocalDate.now(branchZone).getDayOfWeek();
        boolean isDefaultForToday = menu.isActive()
            && menu.getDefaultDayOfWeek() != null
            && todayDow.name().equalsIgnoreCase(menu.getDefaultDayOfWeek());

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
            menu.getDefaultDayOfWeek(),
            isDefaultForToday
        );
    }

    private ShiftMenuDto toShiftMenuDto(ShiftMenuAssignment assignment, DailyMenu menu) {
        List<ShiftMenuItemDto> items = assignment.getItems().stream()
            .map(this::toShiftMenuItemDto)
            .toList();

        List<ComboDto> combos = List.of();
        if (menu != null && !menu.getCombos().isEmpty()) {
            Map<UUID, String> dishNames = dishRepository.findByTenantId(assignment.getTenantId()).stream()
                .collect(Collectors.toMap(Dish::getId, Dish::getName, (a, b) -> a));
            Map<UUID, String> categoryNames = categoryRepository.findByTenantIdOrderBySortOrderAscNameAsc(assignment.getTenantId()).stream()
                .collect(Collectors.toMap(Category::getId, Category::getName, (a, b) -> a));

            List<UUID> comboIds = menu.getCombos().stream().map(DailyMenuCombo::getComboId).toList();
            if (!comboIds.isEmpty()) {
                comboRepository.findWithModifierGroupsByIdIn(comboIds);
            }

            combos = menu.getCombos().stream()
                .sorted(Comparator.comparingInt(DailyMenuCombo::getSortOrder))
                .map(c -> comboRepository.findByIdAndTenantId(c.getComboId(), assignment.getTenantId()).orElse(null))
                .filter(c -> c != null && c.isActive())
                .map(c -> CatalogMapper.toComboDto(c, dishNames, categoryNames))
                .toList();
        }

        return new ShiftMenuDto(
            assignment.getId(),
            assignment.getTenantId(),
            assignment.getBranchId(),
            assignment.getCashShiftId(),
            assignment.getMenuId(),
            menu != null ? menu.getName() : null,
            assignment.getAssignedBy(),
            assignment.getAssignedAt(),
            items,
            assignment.getServiceSessionId(),
            combos
        );
    }

    private ShiftMenuItemDto toShiftMenuItemDto(ShiftMenuItem item) {
        return new ShiftMenuItemDto(
            item.getId(),
            item.getAssignment().getId(),
            item.getDish().getId(),
            item.getDish().getName(),
            item.getDish().getCode(),
            item.getCourseType(),
            item.getInitialQuota(),
            item.getCurrentQuota(),
            item.getSoldCount(),
            item.getEffectivePrice(),
            item.isSoldOut(),
            item.getVersion(),
            item.isAllowIndividualSale(),
            item.isUnlimited()
        );
    }

    private BranchServiceSessionDto toServiceSessionDto(BranchServiceSession session) {
        ShiftMenuDto shiftMenu = shiftMenuAssignmentRepository.findByServiceSessionId(session.getId())
            .map(this::resolveAndMapAssignment)
            .orElse(null);

        String menuName = shiftMenu != null && shiftMenu.menuName() != null
            ? shiftMenu.menuName()
            : (session.getDailyMenuId() != null
                ? dailyMenuRepository.findById(session.getDailyMenuId()).map(DailyMenu::getName).orElse(FULL_CATALOG_NAME)
                : FULL_CATALOG_NAME);

        return new BranchServiceSessionDto(
            session.getId(),
            session.getTenantId(),
            session.getBranchId(),
            session.getServiceDate(),
            session.getMenuMode(),
            session.getDailyMenuId(),
            menuName,
            session.getStatus(),
            session.getConfiguredBy(),
            session.getNotes(),
            session.getCreatedAt(),
            session.getActivatedAt(),
            session.getClosedAt(),
            shiftMenu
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
