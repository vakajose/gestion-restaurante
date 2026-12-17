package com.restaurant.app.modules.catalog.internal;

import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.common.exception.ResourceConflictException;
import com.restaurant.app.core.common.exception.UnauthorizedOperationException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.core.entitlements.api.QuotaResource;
import com.restaurant.app.core.entitlements.api.TenantEntitlementService;
import com.restaurant.app.core.inventory.api.CreateDirectSellableInventoryCommand;
import com.restaurant.app.core.inventory.api.CreateInventoryBridgeItemCommand;
import com.restaurant.app.core.inventory.api.InventoryBridgePort;
import com.restaurant.app.core.inventory.api.InventoryItemRef;
import com.restaurant.app.core.inventory.api.InventoryItemSnapshot;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.core.storage.api.MediaStorageService;
import com.restaurant.app.modules.catalog.api.BranchOverrideRequest;
import com.restaurant.app.modules.catalog.api.CatalogItemType;
import com.restaurant.app.modules.catalog.api.CatalogPublicApi;
import com.restaurant.app.modules.catalog.api.CategoryDto;
import com.restaurant.app.modules.catalog.api.CloneDishRequest;
import com.restaurant.app.modules.catalog.api.ComboDto;
import com.restaurant.app.modules.catalog.api.CourseType;
import com.restaurant.app.modules.catalog.api.CreateCategoryRequest;
import com.restaurant.app.modules.catalog.api.CreateComboItemOptionRequest;
import com.restaurant.app.modules.catalog.api.CreateComboItemRequest;
import com.restaurant.app.modules.catalog.api.CreateComboRequest;
import com.restaurant.app.modules.catalog.api.CreateDailyMenuItemRequest;
import com.restaurant.app.modules.catalog.api.CreateDailyMenuRequest;
import com.restaurant.app.modules.catalog.api.CreateDishRequest;
import com.restaurant.app.modules.catalog.api.CreateIngredientRequest;
import com.restaurant.app.modules.catalog.api.CreateModifierGroupRequest;
import com.restaurant.app.modules.catalog.api.CreateModifierRequest;
import com.restaurant.app.modules.catalog.api.DishDto;
import com.restaurant.app.modules.catalog.api.DishPriceDto;
import com.restaurant.app.modules.catalog.api.DishRecipeDto;
import com.restaurant.app.modules.catalog.api.DishRecipeItemRequest;
import com.restaurant.app.modules.catalog.api.IngredientDto;
import com.restaurant.app.modules.catalog.api.InventoryStrategy;
import com.restaurant.app.modules.catalog.api.LinkIngredientInventoryRequest;
import com.restaurant.app.modules.catalog.api.ModifierGroupDto;
import com.restaurant.app.modules.catalog.api.NextDishCodeResponse;
import com.restaurant.app.modules.catalog.api.PriceMode;
import com.restaurant.app.modules.catalog.api.RecipeIngredientDto;
import com.restaurant.app.modules.configuration.api.ConfigurationPublicApi;
import com.restaurant.app.modules.configuration.api.SystemParameter;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional
class CatalogServiceImpl implements CatalogPublicApi {

    private static final Set<String> VALID_COMBO_SELECTION_SOURCES = Set.of(
        "FIXED", "SPECIFIC_OPTIONS", "CATEGORY", "MENU_COURSE"
    );

    private final CategoryRepository categoryRepository;
    private final IngredientRepository ingredientRepository;
    private final DishRepository dishRepository;
    private final DishRecipeRepository dishRecipeRepository;
    private final BranchDishRepository branchDishRepository;
    private final ComboRepository comboRepository;
    private final ModifierGroupRepository modifierGroupRepository;
    private final ModifierRepository modifierRepository;
    private final MediaStorageService mediaStorageService;
    private final TenantEntitlementService tenantEntitlementService;
    private final ObjectProvider<ConfigurationPublicApi> configurationPublicApiProvider;
    private final ObjectProvider<DailyMenuServiceImpl> dailyMenuServiceProvider;
    private final ObjectProvider<InventoryBridgePort> inventoryBridgePortProvider;
    private final CatalogCacheSupport catalogCacheSupport;
    private final ObjectProvider<ApplicationEventPublisher> eventPublisherProvider;

    CatalogServiceImpl(
        CategoryRepository categoryRepository,
        IngredientRepository ingredientRepository,
        DishRepository dishRepository,
        DishRecipeRepository dishRecipeRepository,
        BranchDishRepository branchDishRepository,
        ComboRepository comboRepository,
        ModifierGroupRepository modifierGroupRepository,
        ModifierRepository modifierRepository,
        MediaStorageService mediaStorageService,
        TenantEntitlementService tenantEntitlementService
    ) {
        this(categoryRepository, ingredientRepository, dishRepository, dishRecipeRepository,
            branchDishRepository, comboRepository, modifierGroupRepository, modifierRepository,
            mediaStorageService, tenantEntitlementService, null, null, null, null, null);
    }

    CatalogServiceImpl(
        CategoryRepository categoryRepository,
        IngredientRepository ingredientRepository,
        DishRepository dishRepository,
        DishRecipeRepository dishRecipeRepository,
        BranchDishRepository branchDishRepository,
        ComboRepository comboRepository,
        ModifierGroupRepository modifierGroupRepository,
        ModifierRepository modifierRepository,
        MediaStorageService mediaStorageService,
        TenantEntitlementService tenantEntitlementService,
        ObjectProvider<ConfigurationPublicApi> configurationPublicApiProvider,
        ObjectProvider<DailyMenuServiceImpl> dailyMenuServiceProvider,
        ObjectProvider<InventoryBridgePort> inventoryBridgePortProvider
    ) {
        this(categoryRepository, ingredientRepository, dishRepository, dishRecipeRepository,
            branchDishRepository, comboRepository, modifierGroupRepository, modifierRepository,
            mediaStorageService, tenantEntitlementService, configurationPublicApiProvider,
            dailyMenuServiceProvider, inventoryBridgePortProvider, null, null);
    }

    @Autowired
    CatalogServiceImpl(
        CategoryRepository categoryRepository,
        IngredientRepository ingredientRepository,
        DishRepository dishRepository,
        DishRecipeRepository dishRecipeRepository,
        BranchDishRepository branchDishRepository,
        ComboRepository comboRepository,
        ModifierGroupRepository modifierGroupRepository,
        ModifierRepository modifierRepository,
        MediaStorageService mediaStorageService,
        TenantEntitlementService tenantEntitlementService,
        ObjectProvider<ConfigurationPublicApi> configurationPublicApiProvider,
        ObjectProvider<DailyMenuServiceImpl> dailyMenuServiceProvider,
        ObjectProvider<InventoryBridgePort> inventoryBridgePortProvider,
        ObjectProvider<CatalogCacheSupport> catalogCacheSupportProvider,
        ObjectProvider<ApplicationEventPublisher> eventPublisherProvider
    ) {
        this.categoryRepository = categoryRepository;
        this.ingredientRepository = ingredientRepository;
        this.dishRepository = dishRepository;
        this.dishRecipeRepository = dishRecipeRepository;
        this.branchDishRepository = branchDishRepository;
        this.comboRepository = comboRepository;
        this.modifierGroupRepository = modifierGroupRepository;
        this.modifierRepository = modifierRepository;
        this.mediaStorageService = mediaStorageService;
        this.tenantEntitlementService = tenantEntitlementService;
        this.configurationPublicApiProvider = configurationPublicApiProvider;
        this.dailyMenuServiceProvider = dailyMenuServiceProvider;
        this.inventoryBridgePortProvider = inventoryBridgePortProvider;
        this.catalogCacheSupport = catalogCacheSupportProvider != null ? catalogCacheSupportProvider.getIfAvailable() : null;
        this.eventPublisherProvider = eventPublisherProvider;
    }

    void invalidateCatalogCache(UUID tenantId, UUID branchId) {
        if (tenantId == null) {
            return;
        }
        if (catalogCacheSupport != null) {
            catalogCacheSupport.evictTenantOrBranch(tenantId, branchId);
        }
        ApplicationEventPublisher publisher = eventPublisherProvider != null ? eventPublisherProvider.getIfAvailable() : null;
        if (publisher != null) {
            publisher.publishEvent(new CatalogCacheInvalidatedEvent(tenantId, branchId));
        }
    }

    private boolean isBranchIsolatedScope(UUID tenantId) {
        ConfigurationPublicApi configApi = configurationPublicApiProvider != null
            ? configurationPublicApiProvider.getIfAvailable()
            : null;
        if (configApi == null) {
            return true;
        }
        try {
            String mode = configApi.getString(SystemParameter.CATALOG_SCOPE_MODE, null, tenantId);
            return !"GLOBAL_SHARED".equalsIgnoreCase(mode);
        } catch (Exception ignored) {
            return true;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public long countDishesByTenant(UUID tenantId, boolean activeOnly) {
        return activeOnly
            ? dishRepository.countByTenantIdAndIsActiveTrue(tenantId)
            : dishRepository.countByTenantId(tenantId);
    }

    @Override
    @Transactional(readOnly = true)
    public long countIngredientsByTenant(UUID tenantId) {
        return ingredientRepository.countByTenantId(tenantId);
    }

    private UUID currentTenantId() {
        UUID tenantId = TenantContextHolder.getTenantId();
        if (tenantId == null) {
            throw new UnauthorizedOperationException("Contexto de tenant requerido para esta operación");
        }
        return tenantId;
    }

    // -------------------------------------------------------------------------
    // Categories
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<CategoryDto> getCategories() {
        UUID tenantId = currentTenantId();
        return categoryRepository.findByTenantIdOrderBySortOrderAscNameAsc(tenantId)
            .stream()
            .map(this::toCategoryDto)
            .toList();
    }

    public CategoryDto createCategory(CreateCategoryRequest request) {
        UUID tenantId = currentTenantId();
        if (categoryRepository.existsByTenantIdAndNameIgnoreCase(tenantId, request.name().trim())) {
            throw new ResourceConflictException("Ya existe una categoría con el nombre '" + request.name() + "'");
        }

        String rawPrefix = request.codePrefix();
        if (rawPrefix == null || rawPrefix.isBlank()) {
            rawPrefix = request.name().trim().replaceAll("[^a-zA-Z0-9]", "");
            if (rawPrefix.length() > 3) {
                rawPrefix = rawPrefix.substring(0, 3);
            }
            if (rawPrefix.isBlank()) {
                rawPrefix = "CAT";
            }
        }
        String prefix = rawPrefix.trim().toUpperCase();

        if (categoryRepository.existsByTenantIdAndCodePrefixIgnoreCase(tenantId, prefix)) {
            throw new ResourceConflictException("Ya existe una categoría con el prefijo '" + prefix + "'");
        }

        Category category = new Category(
            tenantId,
            request.name().trim(),
            request.icon(),
            request.resolvedSortOrder(),
            prefix
        );
        Category saved = categoryRepository.save(category);
        invalidateCatalogCache(tenantId, null);
        return toCategoryDto(saved);
    }

    public CategoryDto updateCategory(UUID categoryId, CreateCategoryRequest request) {
        UUID tenantId = currentTenantId();
        Category category = categoryRepository.findByIdAndTenantId(categoryId, tenantId)
            .filter(c -> !c.isDeleted())
            .orElseThrow(() -> new EntityNotFoundException("Categoría", categoryId));

        String trimmedName = request.name().trim();
        if (categoryRepository.existsByTenantIdAndNameIgnoreCaseAndIdNot(tenantId, trimmedName, categoryId)) {
            throw new ResourceConflictException("Ya existe una categoría con el nombre '" + trimmedName + "'");
        }

        String prefix = (request.codePrefix() != null && !request.codePrefix().isBlank())
            ? request.codePrefix().trim().toUpperCase()
            : category.getCodePrefix();

        if (categoryRepository.existsByTenantIdAndCodePrefixIgnoreCaseAndIdNot(tenantId, prefix, categoryId)) {
            throw new ResourceConflictException("Ya existe una categoría con el prefijo '" + prefix + "'");
        }

        category.setName(trimmedName);
        category.setIcon(request.icon());
        if (request.sortOrder() != null) {
            category.setSortOrder(request.sortOrder());
        }
        category.setCodePrefix(prefix);

        Category saved = categoryRepository.save(category);
        invalidateCatalogCache(tenantId, null);
        return toCategoryDto(saved);
    }

    public void deleteCategory(UUID categoryId) {
        UUID tenantId = currentTenantId();
        Category category = categoryRepository.findByIdAndTenantId(categoryId, tenantId)
            .filter(c -> !c.isDeleted())
            .orElseThrow(() -> new EntityNotFoundException("Categoría", categoryId));

        if (categoryRepository.countByTenantId(tenantId) <= 1) {
            throw new BusinessRuleException("No se puede eliminar la última categoría del catálogo.");
        }

        if (dishRepository.existsByTenantIdAndCategoryId(tenantId, categoryId)) {
            throw new ResourceConflictException("No se puede eliminar la categoría porque tiene platos asociados.");
        }

        category.markDeleted(TenantContextHolder.getUserId());
        categoryRepository.save(category);
        invalidateCatalogCache(tenantId, null);
    }

    @Transactional(readOnly = true)
    public NextDishCodeResponse suggestNextDishCode(UUID categoryId) {
        return suggestNextCodeByCategory(categoryId);
    }

    @Transactional(readOnly = true)
    public NextDishCodeResponse suggestNextComboCode(UUID categoryId) {
        return suggestNextCodeByCategory(categoryId);
    }

    private NextDishCodeResponse suggestNextCodeByCategory(UUID categoryId) {
        UUID tenantId = currentTenantId();
        Category category = categoryRepository.findByIdAndTenantId(categoryId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Categoría no encontrada"));
        String prefix = category.getCodePrefix().toUpperCase();
        String pattern = prefix + "-%";

        List<String> codes = new ArrayList<>();
        codes.addAll(dishRepository.findCodesByTenantAndPrefixPattern(tenantId, pattern));
        codes.addAll(comboRepository.findCodesByTenantAndPrefixPattern(tenantId, pattern));

        int maxSeq = 0;
        for (String code : codes) {
            if (code != null && code.length() > prefix.length() + 1) {
                String suffix = code.substring(prefix.length() + 1);
                try {
                    int seq = Integer.parseInt(suffix);
                    if (seq > maxSeq) {
                        maxSeq = seq;
                    }
                } catch (NumberFormatException ignored) {}
            }
        }
        int next = maxSeq + 1;
        return new NextDishCodeResponse(prefix + "-" + next, prefix, next);
    }

    // -------------------------------------------------------------------------
    // Ingredients
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<IngredientDto> getIngredients() {
        UUID tenantId = currentTenantId();
        List<Ingredient> list = ingredientRepository.findByTenantIdOrderByNameAsc(tenantId);
        return toEnrichedIngredientDtos(tenantId, list);
    }

    public IngredientDto createIngredient(CreateIngredientRequest request) {
        UUID tenantId = currentTenantId();
        UUID branchId = TenantContextHolder.getBranchId();
        long currentCount = ingredientRepository.countByTenantId(tenantId);
        tenantEntitlementService.assertQuotaAvailable(tenantId, QuotaResource.INVENTORY_ITEMS, currentCount + 1);

        if (ingredientRepository.existsByTenantIdAndNameIgnoreCase(tenantId, request.name().trim())) {
            throw new ResourceConflictException("Ya existe un ingrediente con el nombre '" + request.name() + "'");
        }

        Ingredient ingredient = new Ingredient(
            tenantId,
            request.name().trim(),
            request.unitOfMeasure().toUpperCase().trim(),
            request.minStockAlert()
        );
        Ingredient saved = ingredientRepository.save(ingredient);

        boolean shouldSync = request.syncToInventory() != null
            ? request.syncToInventory()
            : isInventoryAutoSyncEnabled(tenantId, branchId);

        if (shouldSync) {
            InventoryBridgePort bridgePort = inventoryBridgePortProvider != null
                ? inventoryBridgePortProvider.getIfAvailable()
                : null;
            if (bridgePort != null) {
                Optional<InventoryItemRef> refOpt = bridgePort.createOrLinkCatalogItem(
                    new CreateInventoryBridgeItemCommand(
                        tenantId,
                        branchId,
                        saved.getId(),
                        request.inventoryCode(),
                        saved.getName(),
                        saved.getUnitOfMeasure(),
                        saved.getMinStockAlert()
                    )
                );
                if (refOpt.isPresent()) {
                    saved.setInventoryItemId(refOpt.get().id());
                    saved = ingredientRepository.save(saved);
                }
            }
        }

        invalidateCatalogCache(tenantId, null);
        return toIngredientDto(saved);
    }

    public IngredientDto linkIngredientToInventory(UUID ingredientId, LinkIngredientInventoryRequest request) {
        UUID tenantId = currentTenantId();
        UUID branchId = TenantContextHolder.getBranchId();
        Ingredient ingredient = ingredientRepository.findByIdAndTenantId(ingredientId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Insumo", ingredientId));

        if (ingredient.getInventoryItemId() != null) {
            return toIngredientDto(ingredient);
        }

        InventoryBridgePort bridgePort = inventoryBridgePortProvider != null
            ? inventoryBridgePortProvider.getIfAvailable()
            : null;
        if (bridgePort == null) {
            throw new BusinessRuleException("El módulo de inventario no está disponible para vincular el insumo");
        }

        String suggestedCode = request != null ? request.inventoryCode() : null;
        Optional<InventoryItemRef> refOpt = bridgePort.createOrLinkCatalogItem(
            new CreateInventoryBridgeItemCommand(
                tenantId,
                branchId,
                ingredient.getId(),
                suggestedCode,
                ingredient.getName(),
                ingredient.getUnitOfMeasure(),
                ingredient.getMinStockAlert()
            )
        );
        if (refOpt.isPresent()) {
            ingredient.setInventoryItemId(refOpt.get().id());
            ingredient = ingredientRepository.save(ingredient);
        }
        invalidateCatalogCache(tenantId, null);
        return toIngredientDto(ingredient);
    }

    private boolean isInventoryAutoSyncEnabled(UUID tenantId, UUID branchId) {
        ConfigurationPublicApi configApi = configurationPublicApiProvider != null
            ? configurationPublicApiProvider.getIfAvailable()
            : null;
        if (configApi == null) {
            return true;
        }
        try {
            return configApi.getBoolean(SystemParameter.INVENTORY_AUTO_SYNC_FROM_CATALOG, branchId, tenantId);
        } catch (Exception ignored) {
            return true;
        }
    }

    public IngredientDto updateIngredient(UUID ingredientId, CreateIngredientRequest request) {
        UUID tenantId = currentTenantId();
        Ingredient ingredient = ingredientRepository.findByIdAndTenantId(ingredientId, tenantId)
            .filter(i -> !i.isDeleted())
            .orElseThrow(() -> new EntityNotFoundException("Insumo no encontrado con ID: " + ingredientId));

        String newName = request.name().trim();
        if (!ingredient.getName().equalsIgnoreCase(newName)
            && ingredientRepository.existsByTenantIdAndNameIgnoreCase(tenantId, newName)) {
            throw new ResourceConflictException("Ya existe un ingrediente con el nombre '" + newName + "'");
        }

        ingredient.setName(newName);
        ingredient.setUnitOfMeasure(request.unitOfMeasure().toUpperCase().trim());
        ingredient.setMinStockAlert(request.minStockAlert());

        Ingredient updated = ingredientRepository.save(ingredient);
        invalidateCatalogCache(tenantId, null);
        return toIngredientDto(updated);
    }

    public void deleteIngredient(UUID ingredientId) {
        UUID tenantId = currentTenantId();
        Ingredient ingredient = ingredientRepository.findByIdAndTenantId(ingredientId, tenantId)
            .filter(i -> !i.isDeleted())
            .orElseThrow(() -> new EntityNotFoundException("Insumo no encontrado con ID: " + ingredientId));

        if (dishRecipeRepository.existsByIngredientId(ingredientId)) {
            throw new BusinessRuleException("No se puede eliminar un insumo que ya forma parte de recetas de platos.");
        }

        ingredient.markDeleted(TenantContextHolder.getUserId());
        ingredientRepository.save(ingredient);
        invalidateCatalogCache(tenantId, null);
    }

    // -------------------------------------------------------------------------
    // Dishes
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<DishDto> getDishes() {
        UUID tenantId = currentTenantId();
        Map<UUID, String> categoryMap = getCategoryMap(tenantId);

        return dishRepository.findByTenantIdOrderByNameAsc(tenantId)
            .stream()
            .map(dish -> toDishDto(dish, categoryMap.getOrDefault(dish.getCategoryId(), "")))
            .toList();
    }

    @Transactional(readOnly = true)
    public DishDto getDishById(UUID dishId) {
        UUID tenantId = currentTenantId();
        Dish dish = dishRepository.findByIdAndTenantId(dishId, tenantId)
            .filter(d -> !d.isDeleted())
            .orElseThrow(() -> new NoSuchElementException("Plato no encontrado con ID: " + dishId));

        Category category = categoryRepository.findByIdAndTenantId(dish.getCategoryId(), tenantId).orElse(null);
        String categoryName = category != null ? category.getName() : "";

        return toDishDto(dish, categoryName);
    }

    public DishDto createDish(CreateDishRequest request) {
        UUID tenantId = currentTenantId();
        if (request.resolvedIsActive()) {
            long activeDishes = dishRepository.countByTenantIdAndIsActiveTrue(tenantId);
            tenantEntitlementService.assertQuotaAvailable(tenantId, QuotaResource.DISHES, activeDishes + 1);
        }

        Category category = categoryRepository.findByIdAndTenantId(request.categoryId(), tenantId)
            .orElseThrow(() -> new IllegalArgumentException("Categoría no encontrada con ID: " + request.categoryId()));

        validateDishCodeUniqueness(tenantId, request.branchId(), request.code().trim(), null);

        Dish dish = new Dish(
            tenantId,
            request.branchId(),
            null,
            request.categoryId(),
            request.code().trim(),
            request.name().trim(),
            request.description(),
            request.salePrice(),
            request.resolvedIsActive()
        );
        dish.setItemType(request.resolvedItemType());
        dish.setInventoryStrategy(request.resolvedInventoryStrategy());
        dish.setAllowNegativeStockOverride(request.allowNegativeStockOverride());
        dish.setSortOrder(request.resolvedSortOrder());
        if (request.imageUrl() != null && !request.imageUrl().isBlank()) {
            dish.setImageUrl(request.imageUrl().trim());
        }
        Dish saved = dishRepository.save(dish);

        if (request.recipeItems() != null && !request.recipeItems().isEmpty()) {
            setDishRecipeInternal(saved.getId(), tenantId, request.recipeItems());
        }

        if (Boolean.TRUE.equals(request.syncToInventory())
            && saved.getInventoryStrategy() == InventoryStrategy.DISH_AS_INVENTORY_UNIT) {
            InventoryBridgePort bridgePort = inventoryBridgePortProvider != null
                ? inventoryBridgePortProvider.getIfAvailable()
                : null;
            if (bridgePort != null) {
                UUID effectiveBranchId = saved.getBranchId() != null
                    ? saved.getBranchId()
                    : TenantContextHolder.getBranchId();
                bridgePort.createDirectSellableInventory(
                    new CreateDirectSellableInventoryCommand(
                        tenantId,
                        effectiveBranchId,
                        saved.getId(),
                        saved.getCode(),
                        saved.getName(),
                        request.inventoryUnit(),
                        request.initialStock(),
                        request.minStock(),
                        request.baseUnitCost()
                    )
                );
            }
        }

        DailyMenuServiceImpl dailyMenuService = getDailyMenuService();
        if (dailyMenuService != null && saved.isActive()) {
            dailyMenuService.onDishCreatedOrActivated(saved);
        }
        invalidateCatalogCache(tenantId, saved.getBranchId());

        return toDishDto(saved, category.getName());
    }

    public DishDto createDishForScopeDefault(CreateDishRequest request) {
        UUID tenantId = currentTenantId();
        if (request.branchId() != null || !isBranchIsolatedScope(tenantId)) {
            return createDish(request);
        }
        UUID branchId = TenantContextHolder.getBranchId();
        CreateDishRequest scopedRequest = new CreateDishRequest(
            request.categoryId(),
            branchId,
            request.code(),
            request.name(),
            request.description(),
            request.salePrice(),
            request.isActive(),
            request.recipeItems(),
            request.inventoryStrategy(),
            request.allowNegativeStockOverride(),
            request.imageUrl(),
            request.itemType(),
            request.syncToInventory(),
            request.inventoryUnit(),
            request.initialStock(),
            request.minStock(),
            request.baseUnitCost(),
            request.sortOrder()
        );
        return createDish(scopedRequest);
    }

    public DishDto updateDish(UUID dishId, CreateDishRequest request) {
        UUID tenantId = currentTenantId();

        Dish dish = dishRepository.findByIdAndTenantId(dishId, tenantId)
            .filter(d -> !d.isDeleted())
            .orElseThrow(() -> new NoSuchElementException("Plato no encontrado con ID: " + dishId));

        Category category = categoryRepository.findByIdAndTenantId(request.categoryId(), tenantId)
            .orElseThrow(() -> new IllegalArgumentException("Categoría no encontrada con ID: " + request.categoryId()));

        if (!dish.getCode().equalsIgnoreCase(request.code().trim())) {
            validateDishCodeUniqueness(tenantId, dish.getBranchId(), request.code().trim(), dishId);
        }

        dish.setCategoryId(request.categoryId());
        dish.setCode(request.code().trim());
        dish.setName(request.name().trim());
        dish.setDescription(request.description());
        dish.setSalePrice(request.salePrice());
        if (request.isActive() != null) {
            if (!dish.isActive() && Boolean.TRUE.equals(request.isActive())) {
                long activeDishes = dishRepository.countByTenantIdAndIsActiveTrue(tenantId);
                tenantEntitlementService.assertQuotaAvailable(tenantId, QuotaResource.DISHES, activeDishes + 1);
            }
            dish.setActive(request.isActive());
        }
        if (request.imageUrl() != null) {
            dish.setImageUrl(request.imageUrl().isBlank() ? null : request.imageUrl().trim());
        }
        if (request.itemType() != null) {
            dish.setItemType(request.itemType());
        }
        if (dish.getItemType() == CatalogItemType.SERVICE) {
            dish.setInventoryStrategy(InventoryStrategy.COMMERCIAL_NO_INVENTORY);
        } else if (request.inventoryStrategy() != null) {
            dish.setInventoryStrategy(request.inventoryStrategy());
        }
        if (request.allowNegativeStockOverride() != null) {
            dish.setAllowNegativeStockOverride(request.allowNegativeStockOverride());
        }
        if (request.sortOrder() != null && request.sortOrder() >= 0) {
            dish.setSortOrder(request.sortOrder());
        }

        Dish updated = dishRepository.save(dish);
        DailyMenuServiceImpl dailyMenuService = getDailyMenuService();
        if (dailyMenuService != null) {
            dailyMenuService.onDishUpdated(updated);
        }
        invalidateCatalogCache(tenantId, updated.getBranchId());
        return toDishDto(updated, category.getName());
    }

    public DishDto updateDishInventoryStrategy(UUID dishId, String rawStrategy) {
        UUID tenantId = currentTenantId();
        if (rawStrategy == null || rawStrategy.isBlank()) {
            throw new ValidationException("La estrategia de inventario es obligatoria");
        }

        InventoryStrategy strategy;
        try {
            strategy = InventoryStrategy.valueOf(rawStrategy.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new ValidationException(
                "Estrategia de inventario inválida: '" + rawStrategy +
                "'. Valores permitidos: RECIPE_BOM_STRICT, DISH_AS_INVENTORY_UNIT, COMMERCIAL_NO_INVENTORY"
            );
        }

        Dish dish = dishRepository.findByIdAndTenantId(dishId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Plato", dishId));

        if (dish.getItemType() == CatalogItemType.SERVICE
            && strategy != InventoryStrategy.COMMERCIAL_NO_INVENTORY) {
            throw new ValidationException("Un servicio no puede usar estrategia de inventario físico.");
        }

        dish.setInventoryStrategy(strategy);
        Dish saved = dishRepository.save(dish);
        invalidateCatalogCache(tenantId, saved.getBranchId());

        Category category = categoryRepository.findByIdAndTenantId(saved.getCategoryId(), tenantId).orElse(null);
        String categoryName = category != null ? category.getName() : "";
        return toDishDto(saved, categoryName);
    }

    @Transactional
    public DishDto uploadDishImage(UUID dishId, org.springframework.web.multipart.MultipartFile file) {
        UUID tenantId = currentTenantId();
        Dish dish = dishRepository.findByIdAndTenantId(dishId, tenantId)
            .filter(d -> !d.isDeleted())
            .orElseThrow(() -> new NoSuchElementException("Plato no encontrado con ID: " + dishId));

        String previousImageUrl = dish.getImageUrl();
        String imageUrl = mediaStorageService.storeDishImage(tenantId, dishId, file);
        dish.setImageUrl(imageUrl);
        Dish updated = dishRepository.save(dish);

        if (previousImageUrl != null && !previousImageUrl.isBlank() && !previousImageUrl.equals(imageUrl)) {
            mediaStorageService.deleteByUrl(previousImageUrl);
        }
        invalidateCatalogCache(tenantId, updated.getBranchId());

        Category category = categoryRepository.findByIdAndTenantId(updated.getCategoryId(), tenantId).orElse(null);
        String categoryName = category != null ? category.getName() : "";
        return toDishDto(updated, categoryName);
    }

    // -------------------------------------------------------------------------
    // Recipes (BOM)
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public DishRecipeDto getDishRecipe(UUID dishId) {
        UUID tenantId = currentTenantId();
        Dish dish = dishRepository.findByIdAndTenantId(dishId, tenantId)
            .filter(d -> !d.isDeleted())
            .orElseThrow(() -> new NoSuchElementException("Plato no encontrado con ID: " + dishId));

        return buildDishRecipeDto(dish);
    }

    public DishRecipeDto setDishRecipe(UUID dishId, List<DishRecipeItemRequest> items) {
        UUID tenantId = currentTenantId();
        Dish dish = dishRepository.findByIdAndTenantId(dishId, tenantId)
            .filter(d -> !d.isDeleted())
            .orElseThrow(() -> new NoSuchElementException("Plato no encontrado con ID: " + dishId));

        setDishRecipeInternal(dishId, tenantId, items);
        invalidateCatalogCache(tenantId, dish.getBranchId());
        return buildDishRecipeDto(dish);
    }

    private void setDishRecipeInternal(UUID dishId, UUID tenantId, List<DishRecipeItemRequest> items) {
        if (items == null || items.isEmpty()) {
            dishRecipeRepository.deleteByDishId(dishId);
            return;
        }

        Set<UUID> ingredientIds = new HashSet<>();
        for (DishRecipeItemRequest item : items) {
            if (!ingredientIds.add(item.ingredientId())) {
                throw new BusinessRuleException("No se permiten ingredientes duplicados en la receta");
            }
        }

        List<Ingredient> ingredients = ingredientRepository.findByTenantIdAndIdIn(tenantId, ingredientIds);
        if (ingredients.size() != ingredientIds.size()) {
            throw new EntityNotFoundException("Uno o más ingredientes especificados no existen o no pertenecen a la empresa");
        }

        dishRecipeRepository.deleteByDishId(dishId);

        for (DishRecipeItemRequest item : items) {
            DishRecipe recipe = new DishRecipe(dishId, item.ingredientId(), item.quantity());
            dishRecipeRepository.save(recipe);
        }
    }

    // -------------------------------------------------------------------------
    // Branch Overrides
    // -------------------------------------------------------------------------

    public DishPriceDto setBranchOverride(UUID dishId, BranchOverrideRequest request) {
        UUID tenantId = currentTenantId();
        Dish dish = dishRepository.findByIdAndTenantId(dishId, tenantId)
            .filter(d -> !d.isDeleted())
            .orElseThrow(() -> new NoSuchElementException("Plato no encontrado con ID: " + dishId));

        BranchDish branchDish = branchDishRepository.findByBranchIdAndDishId(request.branchId(), dishId)
            .orElseGet(() -> new BranchDish(tenantId, request.branchId(), dishId, true, null));

        if (request.isAvailable() != null) {
            branchDish.setAvailable(request.isAvailable());
        }
        branchDish.setPriceOverride(request.priceOverride());

        branchDishRepository.save(branchDish);

        DailyMenuServiceImpl dailyMenuService = getDailyMenuService();
        if (dailyMenuService != null) {
            dailyMenuService.onBranchOverrideUpdated(tenantId, request.branchId(), dish);
        }
        invalidateCatalogCache(tenantId, request.branchId());

        Category category = categoryRepository.findByIdAndTenantId(dish.getCategoryId(), tenantId).orElse(null);
        String categoryName = category != null ? category.getName() : "";

        boolean hasOverride = branchDish.getPriceOverride() != null;
        BigDecimal effectivePrice = hasOverride ? branchDish.getPriceOverride() : dish.getSalePrice();

        return new DishPriceDto(
            dish.getId(),
            dish.getCode(),
            dish.getName(),
            dish.getDescription(),
            dish.getCategoryId(),
            categoryName,
            dish.getSalePrice(),
            effectivePrice,
            hasOverride,
            branchDish.isAvailable(),
            List.of(),
            dish.getImageUrl(),
            dish.getBranchId(),
            dish.getInventoryStrategy(),
            dish.getItemType(),
            dish.isActive(),
            dish.getSortOrder()
        );
    }

    // -------------------------------------------------------------------------
    // Dish Cloning
    // -------------------------------------------------------------------------

    public DishDto cloneDish(UUID dishId, CloneDishRequest request) {
        UUID tenantId = currentTenantId();
        long activeDishes = dishRepository.countByTenantIdAndIsActiveTrue(tenantId);
        tenantEntitlementService.assertQuotaAvailable(tenantId, QuotaResource.DISHES, activeDishes + 1);

        Dish sourceDish = dishRepository.findByIdAndTenantId(dishId, tenantId)
            .orElseThrow(() -> new NoSuchElementException("Plato de origen no encontrado con ID: " + dishId));

        UUID targetBranchId = request.targetBranchId();
        if (targetBranchId == null && isBranchIsolatedScope(tenantId)) {
            targetBranchId = TenantContextHolder.getBranchId();
        }

        validateDishCodeUniqueness(tenantId, targetBranchId, request.newCode().trim(), null);

        BigDecimal salePrice = request.newSalePrice() != null ? request.newSalePrice() : sourceDish.getSalePrice();

        Dish cloned = new Dish(
            tenantId,
            targetBranchId,
            sourceDish.getId(),
            sourceDish.getCategoryId(),
            request.newCode().trim(),
            request.newName().trim(),
            sourceDish.getDescription(),
            salePrice,
            true
        );
        cloned.setInventoryStrategy(sourceDish.getInventoryStrategy());
        cloned.setAllowNegativeStockOverride(sourceDish.getAllowNegativeStockOverride());
        cloned.setImageUrl(sourceDish.getImageUrl());
        cloned.setSortOrder(sourceDish.getSortOrder());
        Dish savedCloned = dishRepository.save(cloned);

        if (request.customRecipe() != null) {
            setDishRecipeInternal(savedCloned.getId(), tenantId, request.customRecipe());
        } else {
            List<DishRecipe> sourceRecipes = dishRecipeRepository.findByDishId(sourceDish.getId());
            for (DishRecipe sr : sourceRecipes) {
                dishRecipeRepository.save(new DishRecipe(savedCloned.getId(), sr.getIngredientId(), sr.getQuantity()));
            }
        }

        Category category = categoryRepository.findByIdAndTenantId(savedCloned.getCategoryId(), tenantId).orElse(null);
        String categoryName = category != null ? category.getName() : "";

        DailyMenuServiceImpl dailyMenuService = getDailyMenuService();
        if (dailyMenuService != null && savedCloned.isActive()) {
            dailyMenuService.onDishCreatedOrActivated(savedCloned);
        }
        invalidateCatalogCache(tenantId, savedCloned.getBranchId());

        return toDishDto(savedCloned, categoryName);
    }

    // -------------------------------------------------------------------------
    // CatalogPublicApi Implementation
    // -------------------------------------------------------------------------

    @Override
    @Transactional(readOnly = true)
    public Optional<DishRecipeDto> getRecipeByDishId(UUID dishId) {
        if (dishId == null) {
            return Optional.empty();
        }
        return dishRepository.findById(dishId).map(this::buildDishRecipeDto);
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal getEffectiveDishPrice(UUID dishId, UUID branchId) {
        Dish dish = dishRepository.findById(dishId)
            .orElseThrow(() -> new IllegalArgumentException("Plato no encontrado con ID: " + dishId));

        if (branchId != null) {
            Optional<BranchDish> override = branchDishRepository.findByBranchIdAndDishId(branchId, dishId);
            if (override.isPresent() && override.get().getPriceOverride() != null) {
                return override.get().getPriceOverride();
            }
        }
        return dish.getSalePrice();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isDishAvailableInBranch(UUID dishId, UUID branchId) {
        Optional<Dish> dishOpt = dishRepository.findById(dishId);
        if (dishOpt.isEmpty()) {
            return false;
        }

        Dish dish = dishOpt.get();
        if (!dish.isActive()) {
            return false;
        }

        if (dish.getBranchId() != null && !dish.getBranchId().equals(branchId)) {
            return false;
        }

        if (branchId != null) {
            Optional<BranchDish> override = branchDishRepository.findByBranchIdAndDishId(branchId, dishId);
            if (override.isPresent()) {
                return override.get().isAvailable();
            }
        }

        return true;
    }

    @Override
    @Transactional(readOnly = true)
    public List<DishPriceDto> getActiveMenuForBranch(UUID tenantId, UUID branchId) {
        Objects.requireNonNull(tenantId, "tenantId cannot be null");
        Objects.requireNonNull(branchId, "branchId cannot be null");

        DailyMenuServiceImpl dailyMenuService = getDailyMenuService();
        if (dailyMenuService != null) {
            Optional<ShiftMenuAssignment> activeMenuAssignment =
                dailyMenuService.findActiveSpecificDailyMenuAssignment(tenantId, branchId);
            if (activeMenuAssignment.isPresent()) {
                Map<UUID, String> categoryMap = getCategoryMap(tenantId);
                return activeMenuAssignment.get().getItems().stream()
                    .map(smi -> {
                        Dish dish = smi.getDish();
                        BigDecimal effectivePrice = smi.getEffectivePrice();
                        boolean hasOverride = effectivePrice.compareTo(dish.getSalePrice()) != 0;
                        boolean isAvailable = dish.isActive() && !smi.isSoldOut();
                        return new DishPriceDto(
                            dish.getId(),
                            dish.getCode(),
                            dish.getName(),
                            dish.getDescription(),
                            dish.getCategoryId(),
                            categoryMap.getOrDefault(dish.getCategoryId(), ""),
                            dish.getSalePrice(),
                            effectivePrice,
                            hasOverride,
                            isAvailable,
                            CatalogMapper.toModifierGroupDtos(dish.getModifierGroups()),
                            dish.getImageUrl(),
                            dish.getBranchId(),
                            dish.getInventoryStrategy(),
                            dish.getItemType(),
                            dish.isActive(),
                            dish.getSortOrder()
                        );
                    })
                    .toList();
            }
        }
        return getCatalogDishesForBranch(tenantId, branchId, false);
    }

    @Transactional(readOnly = true)
    public List<DishPriceDto> getCatalogDishesForBranch(UUID tenantId, UUID branchId, boolean includeInactive) {
        Objects.requireNonNull(tenantId, "tenantId cannot be null");
        Objects.requireNonNull(branchId, "branchId cannot be null");

        if (!includeInactive && catalogCacheSupport != null) {
            return catalogCacheSupport.getOrLoadCatalogDishes(
                tenantId,
                branchId,
                () -> computeCatalogDishesForBranch(tenantId, branchId, false)
            );
        }
        return computeCatalogDishesForBranch(tenantId, branchId, includeInactive);
    }

    private List<DishPriceDto> computeCatalogDishesForBranch(UUID tenantId, UUID branchId, boolean includeInactive) {
        List<Dish> dishes = includeInactive
            ? dishRepository.findAllDishesForBranch(tenantId, branchId)
            : dishRepository.findActiveDishesForBranch(tenantId, branchId);
        if (dishes.isEmpty()) {
            return List.of();
        }

        Map<UUID, String> categoryMap = getCategoryMap(tenantId);

        Map<UUID, BranchDish> overrideMap = branchDishRepository.findByTenantIdAndBranchId(tenantId, branchId)
            .stream()
            .collect(Collectors.toMap(BranchDish::getDishId, b -> b, (a, b) -> a));

        return dishes.stream()
            .map(dish -> {
                BranchDish override = overrideMap.get(dish.getId());
                boolean hasOverride = override != null && override.getPriceOverride() != null;
                BigDecimal effectivePrice = hasOverride ? override.getPriceOverride() : dish.getSalePrice();
                boolean isAvailable = dish.isActive() && (override == null || override.isAvailable());
                String categoryName = categoryMap.getOrDefault(dish.getCategoryId(), "");

                return new DishPriceDto(
                    dish.getId(),
                    dish.getCode(),
                    dish.getName(),
                    dish.getDescription(),
                    dish.getCategoryId(),
                    categoryName,
                    dish.getSalePrice(),
                    effectivePrice,
                    hasOverride,
                    isAvailable,
                    CatalogMapper.toModifierGroupDtos(dish.getModifierGroups()),
                    dish.getImageUrl(),
                    dish.getBranchId(),
                    dish.getInventoryStrategy(),
                    dish.getItemType(),
                    dish.isActive(),
                    dish.getSortOrder()
                );
            })
            .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<DishDto> findDishById(UUID dishId) {
        if (dishId == null) {
            return Optional.empty();
        }
        UUID tenantId = TenantContextHolder.getTenantId();
        if (tenantId == null) {
            return dishRepository.findById(dishId)
                .map(d -> {
                    Category category = categoryRepository.findById(d.getCategoryId()).orElse(null);
                    return toDishDto(d, category != null ? category.getName() : "");
                });
        }
        return dishRepository.findByIdAndTenantId(dishId, tenantId)
            .map(d -> {
                Category category = categoryRepository.findByIdAndTenantId(d.getCategoryId(), tenantId).orElse(null);
                return toDishDto(d, category != null ? category.getName() : "");
            });
    }

    @Override
    @Transactional(readOnly = true)
    public List<IngredientDto> getAllIngredients(UUID tenantId) {
        return ingredientRepository.findByTenantIdOrderByNameAsc(tenantId)
            .stream()
            .map(this::toIngredientDto)
            .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<IngredientDto> findIngredientById(UUID ingredientId) {
        return ingredientRepository.findById(ingredientId)
            .map(this::toIngredientDto);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<IngredientDto> findIngredientByInventoryItemId(UUID tenantId, UUID inventoryItemId) {
        if (tenantId == null || inventoryItemId == null) {
            return Optional.empty();
        }
        return ingredientRepository.findByTenantIdAndInventoryItemId(tenantId, inventoryItemId)
            .map(this::toIngredientDto);
    }

    // -------------------------------------------------------------------------
    // Helper Methods & Mappings
    // -------------------------------------------------------------------------

    private void validateDishCodeUniqueness(UUID tenantId, UUID branchId, String code, UUID excludeDishId) {
        boolean exists;
        if (branchId == null) {
            exists = dishRepository.existsByTenantIdAndBranchIdIsNullAndCode(tenantId, code);
        } else {
            exists = dishRepository.existsByTenantIdAndBranchIdAndCode(tenantId, branchId, code);
        }

        if (exists) {
            if (excludeDishId != null) {
                Dish existing = dishRepository.findByIdAndTenantId(excludeDishId, tenantId).orElse(null);
                if (existing != null && existing.getCode().equalsIgnoreCase(code)) {
                    return;
                }
            }
            throw new ResourceConflictException("Ya existe un plato con el código '" + code + "' en el mismo ámbito");
        }
    }

    private DishRecipeDto buildDishRecipeDto(Dish dish) {
        List<DishRecipe> recipes = dishRecipeRepository.findByDishId(dish.getId());
        if (recipes.isEmpty()) {
            return new DishRecipeDto(dish.getId(), dish.getName(), List.of());
        }

        Set<UUID> ingredientIds = recipes.stream().map(DishRecipe::getIngredientId).collect(Collectors.toSet());
        Map<UUID, Ingredient> ingredientMap = ingredientRepository.findByTenantIdAndIdIn(dish.getTenantId(), ingredientIds)
            .stream()
            .collect(Collectors.toMap(Ingredient::getId, i -> i, (a, b) -> a));

        List<RecipeIngredientDto> items = recipes.stream()
            .map(r -> {
                Ingredient ing = ingredientMap.get(r.getIngredientId());
                String ingName = ing != null ? ing.getName() : "Desconocido";
                String uom = ing != null ? ing.getUnitOfMeasure() : "UNIT";
                return new RecipeIngredientDto(r.getIngredientId(), ingName, uom, r.getQuantity());
            })
            .toList();

        return new DishRecipeDto(dish.getId(), dish.getName(), items);
    }

    Map<UUID, String> getCategoryMap(UUID tenantId) {
        return categoryRepository.findByTenantIdOrderBySortOrderAscNameAsc(tenantId)
            .stream()
            .collect(Collectors.toMap(Category::getId, Category::getName, (a, b) -> a));
    }

    CategoryDto toCategoryDto(Category category) {
        return new CategoryDto(
            category.getId(),
            category.getTenantId(),
            category.getName(),
            category.getIcon(),
            category.getSortOrder(),
            category.getCodePrefix(),
            category.getCreatedAt(),
            category.isActive()
        );
    }

    IngredientDto toIngredientDto(Ingredient ingredient) {
        return toIngredientDto(ingredient, null);
    }

    private IngredientDto toIngredientDto(Ingredient ingredient, InventoryItemSnapshot snapshot) {
        return new IngredientDto(
            ingredient.getId(),
            ingredient.getTenantId(),
            ingredient.getName(),
            ingredient.getUnitOfMeasure(),
            ingredient.getMinStockAlert(),
            ingredient.getInventoryItemId(),
            ingredient.getInventoryItemId() != null,
            ingredient.getCreatedAt(),
            snapshot != null ? snapshot.code() : null,
            snapshot != null ? snapshot.currentStock() : null,
            snapshot != null ? snapshot.minStock() : null,
            snapshot != null ? snapshot.baseUnitCost() : null,
            snapshot != null ? snapshot.lowStock() : null,
            ingredient.isActive()
        );
    }

    private List<IngredientDto> toEnrichedIngredientDtos(UUID tenantId, List<Ingredient> ingredients) {
        if (ingredients.isEmpty()) {
            return List.of();
        }
        InventoryBridgePort bridgePort = inventoryBridgePortProvider != null
            ? inventoryBridgePortProvider.getIfAvailable()
            : null;
        Map<UUID, InventoryItemSnapshot> snapshots = Map.of();
        if (bridgePort != null) {
            List<UUID> itemIds = ingredients.stream()
                .map(Ingredient::getInventoryItemId)
                .filter(java.util.Objects::nonNull)
                .distinct()
                .toList();
            if (!itemIds.isEmpty()) {
                snapshots = bridgePort.getInventorySnapshots(tenantId, itemIds);
            }
        }
        Map<UUID, InventoryItemSnapshot> finalSnapshots = snapshots;
        return ingredients.stream()
            .map(ing -> toIngredientDto(ing, ing.getInventoryItemId() != null ? finalSnapshots.get(ing.getInventoryItemId()) : null))
            .toList();
    }

    DishDto toDishDto(Dish dish, String categoryName) {
        return new DishDto(
            dish.getId(),
            dish.getTenantId(),
            dish.getBranchId(),
            dish.getClonedFromId(),
            dish.getCategoryId(),
            categoryName,
            dish.getCode(),
            dish.getName(),
            dish.getDescription(),
            dish.getSalePrice(),
            dish.isActive(),
            dish.getCreatedAt(),
            dish.getVersion(),
            dish.getInventoryStrategy(),
            dish.getAllowNegativeStockOverride(),
            dish.getImageUrl(),
            dish.getItemType(),
            dish.getSortOrder()
        );
    }

    // -------------------------------------------------------------------------
    // Combos
    // -------------------------------------------------------------------------

    @Override
    @Transactional(readOnly = true)
    public List<ComboDto> getActiveCombosForBranch(UUID tenantId, UUID branchId) {
        if (tenantId != null && branchId != null && catalogCacheSupport != null) {
            return catalogCacheSupport.getOrLoadActiveCombos(
                tenantId,
                branchId,
                () -> computeActiveCombosForBranch(tenantId, branchId)
            );
        }
        return computeActiveCombosForBranch(tenantId, branchId);
    }

    private List<ComboDto> computeActiveCombosForBranch(UUID tenantId, UUID branchId) {
        List<Combo> combos = comboRepository.findActiveCombosForBranch(tenantId, branchId);
        if (combos.isEmpty()) {
            return List.of();
        }
        List<UUID> comboIds = combos.stream().map(Combo::getId).toList();
        comboRepository.findWithModifierGroupsByIdIn(comboIds);

        Map<UUID, String> dishNames = getDishNameMap(tenantId);
        Map<UUID, String> categoryNames = getCategoryMap(tenantId);

        return combos.stream()
            .map(c -> CatalogMapper.toComboDto(c, dishNames, categoryNames))
            .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ComboDto> findComboById(UUID comboId) {
        return comboRepository.findById(comboId)
            .map(c -> {
                comboRepository.findWithModifierGroupsByIdIn(List.of(c.getId()));
                Map<UUID, String> dishNames = getDishNameMap(c.getTenantId());
                Map<UUID, String> categoryNames = getCategoryMap(c.getTenantId());
                return CatalogMapper.toComboDto(c, dishNames, categoryNames);
            });
    }

    @Transactional(readOnly = true)
    public List<ComboDto> getCombos(UUID branchId) {
        return getCombos(branchId, false);
    }

    @Transactional(readOnly = true)
    public List<ComboDto> getCombos(UUID branchId, boolean includeInactive) {
        if (!includeInactive) {
            return getActiveCombosForBranch(currentTenantId(), branchId);
        }
        UUID tenantId = currentTenantId();
        List<Combo> combos = comboRepository.findAllNonDeletedForBranch(tenantId, branchId);
        if (combos.isEmpty()) {
            return List.of();
        }
        List<UUID> comboIds = combos.stream().map(Combo::getId).toList();
        comboRepository.findWithModifierGroupsByIdIn(comboIds);
        Map<UUID, String> dishNames = getDishNameMap(tenantId);
        Map<UUID, String> categoryNames = getCategoryMap(tenantId);
        return combos.stream()
            .map(c -> CatalogMapper.toComboDto(c, dishNames, categoryNames))
            .toList();
    }

    public ComboDto createCombo(CreateComboRequest request) {
        UUID tenantId = currentTenantId();
        if (comboRepository.findByTenantIdAndCode(tenantId, request.code()).isPresent()) {
            throw new ResourceConflictException("Ya existe un combo con el código: " + request.code());
        }

        if (!categoryRepository.existsByIdAndTenantId(request.categoryId(), tenantId)) {
            throw new EntityNotFoundException("Categoría", request.categoryId());
        }

        Combo combo = new Combo(
            tenantId,
            request.branchId(),
            request.categoryId(),
            request.code(),
            request.name(),
            request.description(),
            request.basePrice()
        );
        combo.setSortOrder(request.resolvedSortOrder());

        if (request.items() != null) {
            populateComboItems(combo, tenantId, request.items());
        }
        populateComboModifierGroups(combo, tenantId, request.modifierGroupIds());

        Combo saved = comboRepository.saveAndFlush(combo);
        DailyMenuServiceImpl dailyMenuService = getDailyMenuService();
        if (dailyMenuService != null && saved.isActive()) {
            dailyMenuService.onComboCreatedOrActivated(saved);
        }
        invalidateCatalogCache(tenantId, saved.getBranchId());

        return CatalogMapper.toComboDto(saved, getDishNameMap(tenantId), getCategoryMap(tenantId));
    }

    public ComboDto updateCombo(UUID comboId, CreateComboRequest request) {
        UUID tenantId = currentTenantId();
        Combo combo = comboRepository.findByIdAndTenantId(comboId, tenantId)
            .filter(c -> !c.isDeleted())
            .orElseThrow(() -> new EntityNotFoundException("Combo no encontrado con ID: " + comboId));

        if (!combo.getCode().equals(request.code())) {
            comboRepository.findByTenantIdAndCode(tenantId, request.code())
                .filter(existing -> !existing.getId().equals(comboId))
                .ifPresent(existing -> {
                    throw new ResourceConflictException("Ya existe un combo con el código: " + request.code());
                });
        }

        if (!categoryRepository.existsByIdAndTenantId(request.categoryId(), tenantId)) {
            throw new EntityNotFoundException("Categoría", request.categoryId());
        }

        combo.setBranchId(request.branchId());
        combo.setCategoryId(request.categoryId());
        combo.setCode(request.code());
        combo.setName(request.name());
        combo.setDescription(request.description());
        combo.setBasePrice(request.basePrice());
        if (request.sortOrder() != null && request.sortOrder() >= 0) {
            combo.setSortOrder(request.sortOrder());
        }
        combo.getItems().clear();
        combo.getModifierGroups().clear();
        comboRepository.flush();

        if (request.items() != null) {
            populateComboItems(combo, tenantId, request.items());
        }
        populateComboModifierGroups(combo, tenantId, request.modifierGroupIds());

        Combo saved = comboRepository.saveAndFlush(combo);
        DailyMenuServiceImpl dailyMenuService = getDailyMenuService();
        if (dailyMenuService != null && saved.isActive()) {
            dailyMenuService.onComboCreatedOrActivated(saved);
        }
        invalidateCatalogCache(tenantId, saved.getBranchId());

        return CatalogMapper.toComboDto(saved, getDishNameMap(tenantId), getCategoryMap(tenantId));
    }

    public void deleteCombo(UUID comboId) {
        UUID tenantId = currentTenantId();
        Combo combo = comboRepository.findByIdAndTenantId(comboId, tenantId)
            .filter(c -> !c.isDeleted())
            .orElseThrow(() -> new EntityNotFoundException("Combo no encontrado con ID: " + comboId));
        combo.markDeleted(TenantContextHolder.getUserId());
        Combo saved = comboRepository.save(combo);
        DailyMenuServiceImpl dailyMenuService = getDailyMenuService();
        if (dailyMenuService != null) {
            dailyMenuService.onComboDeactivated(saved);
        }
        invalidateCatalogCache(tenantId, saved.getBranchId());
    }

    private void populateComboItems(Combo combo, UUID tenantId, List<CreateComboItemRequest> items) {
        for (CreateComboItemRequest itemReq : items) {
            String selectionSource = itemReq.resolvedSelectionSource();
            if (!VALID_COMBO_SELECTION_SOURCES.contains(selectionSource)) {
                throw new ValidationException("selectionSource inválido para '" + itemReq.name() + "': " + selectionSource);
            }
            if ("MENU_COURSE".equals(selectionSource) && itemReq.courseType() == null) {
                throw new ValidationException(
                    "El componente '" + itemReq.name() + "' de tipo Menú del Día requiere especificar un tipo de tiempo (courseType)."
                );
            }
            if ("CATEGORY".equals(selectionSource)) {
                if (itemReq.categoryId() == null) {
                    throw new ValidationException(
                        "El componente '" + itemReq.name() + "' de tipo Categoría requiere especificar categoryId."
                    );
                }
                if (!categoryRepository.existsByIdAndTenantId(itemReq.categoryId(), tenantId)) {
                    throw new EntityNotFoundException("Categoría", itemReq.categoryId());
                }
            }

            int minSelections = itemReq.resolvedMinSelections();
            int maxSelections = itemReq.resolvedMaxSelections();
            if (minSelections < 0) {
                throw new ValidationException("minSelections no puede ser negativo para '" + itemReq.name() + "'.");
            }
            if (maxSelections < minSelections) {
                throw new ValidationException(
                    "maxSelections (" + maxSelections + ") no puede ser menor que minSelections (" +
                    minSelections + ") para '" + itemReq.name() + "'."
                );
            }

            String selectionMode = itemReq.selectionMode();
            if (selectionMode == null || selectionMode.isBlank()) {
                selectionMode = "FIXED".equals(selectionSource) ? "FIXED" : "CHOICE";
            }

            ComboItem item = new ComboItem(
                itemReq.name(),
                selectionMode,
                itemReq.resolvedIsRequired(),
                itemReq.defaultDishId(),
                itemReq.quantity(),
                itemReq.sortOrder()
            );
            item.setSelectionSource(selectionSource);
            item.setCourseType(itemReq.courseType());
            item.setCategoryId(itemReq.categoryId());
            item.setMinSelections(minSelections);
            item.setMaxSelections(maxSelections);

            if (itemReq.options() != null) {
                for (CreateComboItemOptionRequest optReq : itemReq.options()) {
                    item.addOption(new ComboItemOption(
                        optReq.dishId(),
                        optReq.priceAdjustment(),
                        optReq.isDefault()
                    ));
                }
            }
            combo.addItem(item);
        }
    }

    private void populateComboModifierGroups(Combo combo, UUID tenantId, List<UUID> modifierGroupIds) {
        if (modifierGroupIds == null || modifierGroupIds.isEmpty()) {
            return;
        }
        int sortOrder = 0;
        Set<UUID> seen = new HashSet<>();
        for (UUID groupId : modifierGroupIds) {
            if (groupId == null || !seen.add(groupId)) {
                continue;
            }
            ModifierGroup group = modifierGroupRepository.findByIdAndTenantId(groupId, tenantId)
                .orElseThrow(() -> new EntityNotFoundException("Grupo de modificadores", groupId));
            combo.addModifierGroup(group, sortOrder++);
        }
    }

    Map<UUID, String> getDishNameMap(UUID tenantId) {
        return dishRepository.findByTenantId(tenantId).stream()
            .collect(Collectors.toMap(Dish::getId, Dish::getName, (a, b) -> a));
    }

    private DailyMenuServiceImpl getDailyMenuService() {
        return dailyMenuServiceProvider != null ? dailyMenuServiceProvider.getIfAvailable() : null;
    }

    // -------------------------------------------------------------------------
    // Modifier Groups (TASK-210)
    // -------------------------------------------------------------------------

    @Override
    @Transactional(readOnly = true)
    public List<ModifierGroupDto> getModifierGroups(UUID tenantId) {
        if (tenantId != null && catalogCacheSupport != null) {
            return catalogCacheSupport.getOrLoadModifierGroups(
                tenantId,
                () -> computeModifierGroups(tenantId)
            );
        }
        return computeModifierGroups(tenantId);
    }

    private List<ModifierGroupDto> computeModifierGroups(UUID tenantId) {
        return modifierGroupRepository.findAllWithModifiersByTenantId(tenantId)
            .stream()
            .map(CatalogMapper::toModifierGroupDto)
            .toList();
    }

    @Override
    public ModifierGroupDto createModifierGroup(UUID tenantId, CreateModifierGroupRequest request) {
        ModifierGroup group = new ModifierGroup(
            tenantId,
            request.name(),
            request.minSelectable(),
            request.maxSelectable(),
            request.isRequired()
        );

        if (request.modifiers() != null) {
            int order = 0;
            for (CreateModifierRequest modReq : request.modifiers()) {
                UUID resolvedIngredientId = resolveModifierIngredientId(tenantId, modReq);
                Modifier mod = new Modifier(
                    tenantId,
                    modReq.name(),
                    modReq.additionalPrice(),
                    resolvedIngredientId,
                    modReq.quantityConsumed(),
                    modReq.sortOrder() != null ? modReq.sortOrder() : order++
                );
                group.addModifier(mod);
            }
        }

        ModifierGroup saved = modifierGroupRepository.save(group);
        invalidateCatalogCache(tenantId, null);
        return CatalogMapper.toModifierGroupDto(saved);
    }

    public ModifierGroupDto updateModifierGroup(UUID tenantId, UUID groupId, CreateModifierGroupRequest request) {
        ModifierGroup group = modifierGroupRepository.findByIdAndTenantId(groupId, tenantId)
            .filter(mg -> !mg.isDeleted())
            .orElseThrow(() -> new EntityNotFoundException("Grupo de modificadores no encontrado con ID: " + groupId));

        group.setName(request.name());
        group.setMinSelectable(request.minSelectable());
        group.setMaxSelectable(request.maxSelectable());
        group.setRequired(request.isRequired());
        group.getModifiers().clear();
        modifierGroupRepository.flush();

        if (request.modifiers() != null) {
            int order = 0;
            for (CreateModifierRequest modReq : request.modifiers()) {
                UUID resolvedIngredientId = resolveModifierIngredientId(tenantId, modReq);
                Modifier mod = new Modifier(
                    tenantId,
                    modReq.name(),
                    modReq.additionalPrice(),
                    resolvedIngredientId,
                    modReq.quantityConsumed(),
                    modReq.sortOrder() != null ? modReq.sortOrder() : order++
                );
                group.addModifier(mod);
            }
        }

        ModifierGroup saved = modifierGroupRepository.saveAndFlush(group);
        invalidateCatalogCache(tenantId, null);
        return CatalogMapper.toModifierGroupDto(saved);
    }

    private UUID resolveModifierIngredientId(UUID tenantId, CreateModifierRequest modReq) {
        if (modReq.ingredientId() != null) {
            return modReq.ingredientId();
        }
        UUID invItemId = modReq.inventoryItemId();
        if (invItemId == null) {
            return null;
        }
        Optional<Ingredient> existingLinked = ingredientRepository.findByTenantIdAndInventoryItemId(tenantId, invItemId);
        if (existingLinked.isPresent()) {
            return existingLinked.get().getId();
        }
        InventoryBridgePort bridgePort = inventoryBridgePortProvider != null
            ? inventoryBridgePortProvider.getIfAvailable()
            : null;
        if (bridgePort == null) {
            return null;
        }
        Optional<InventoryItemSnapshot> snapshotOpt = bridgePort.findInventoryItemById(tenantId, invItemId);
        if (snapshotOpt.isEmpty()) {
            return null;
        }
        InventoryItemSnapshot snap = snapshotOpt.get();
        String baseName = snap.name() != null && !snap.name().isBlank() ? snap.name().trim() : modReq.name().trim();
        Optional<Ingredient> byName = ingredientRepository.findByTenantIdAndNameIgnoreCase(tenantId, baseName);
        if (byName.isPresent()) {
            Ingredient ing = byName.get();
            if (ing.getInventoryItemId() == null) {
                ing.setInventoryItemId(invItemId);
                ing = ingredientRepository.save(ing);
            }
            return ing.getId();
        }
        String unit = snap.unit() != null && !snap.unit().isBlank()
            ? snap.unit().trim().toUpperCase(Locale.ROOT)
            : "UND";
        Ingredient created = new Ingredient(
            tenantId,
            baseName,
            unit,
            snap.minStock() != null ? snap.minStock() : BigDecimal.ZERO
        );
        created.setInventoryItemId(invItemId);
        return ingredientRepository.save(created).getId();
    }

    public void deleteModifierGroup(UUID tenantId, UUID groupId) {
        ModifierGroup group = modifierGroupRepository.findByIdAndTenantId(groupId, tenantId)
            .filter(mg -> !mg.isDeleted())
            .orElseThrow(() -> new EntityNotFoundException("Grupo de modificadores no encontrado con ID: " + groupId));
        dishRepository.findByTenantId(tenantId)
            .forEach(d -> d.getModifierGroups().removeIf(mg -> mg.getId().equals(groupId)));
        comboRepository.findByTenantId(tenantId)
            .forEach(c -> c.getModifierGroups().removeIf(cmg -> cmg.getModifierGroup().getId().equals(groupId)));
        group.markDeleted(TenantContextHolder.getUserId());
        modifierGroupRepository.saveAndFlush(group);
        invalidateCatalogCache(tenantId, null);
    }

    @Override
    public void assignModifierGroupsToDish(UUID tenantId, UUID dishId, List<UUID> groupIds) {
        Dish dish = dishRepository.findByIdAndTenantId(dishId, tenantId)
            .filter(d -> !d.isDeleted())
            .orElseThrow(() -> new NoSuchElementException("Plato no encontrado con ID: " + dishId));

        dish.getModifierGroups().clear();
        if (groupIds != null && !groupIds.isEmpty()) {
            List<ModifierGroup> groups = modifierGroupRepository.findAllById(groupIds).stream()
                .filter(g -> tenantId.equals(g.getTenantId()))
                .toList();
            dish.getModifierGroups().addAll(groups);
        }
        dishRepository.saveAndFlush(dish);
        invalidateCatalogCache(tenantId, dish.getBranchId());
    }

    @Override
    @Transactional(readOnly = true)
    public List<ModifierGroupDto> getModifierGroupsForDish(UUID dishId) {
        return dishRepository.findById(dishId)
            .map(dish -> CatalogMapper.toModifierGroupDtos(dish.getModifierGroups()))
            .orElse(List.of());
    }

    // -------------------------------------------------------------------------
    // Demo Catalog Seeding (ADR-0009 / TASK-334)
    // -------------------------------------------------------------------------

    @org.springframework.context.event.EventListener
    public void onTenantOnboarded(com.restaurant.app.modules.company.api.TenantOnboardedEvent event) {
        ensureDefaultGeneralCategory(event.tenantId());
        seedDemoCatalog(event.tenantId(), event.branchId(), event.businessTemplate());
    }

    public void ensureDefaultGeneralCategory(UUID tenantId) {
        if (tenantId == null || categoryRepository.existsByTenantIdAndNameIgnoreCase(tenantId, "General")) {
            return;
        }
        String prefix = "GEN";
        int attempt = 0;
        while (categoryRepository.existsByTenantIdAndCodePrefixIgnoreCase(tenantId, prefix) && attempt < 10) {
            prefix = "GN" + attempt;
            attempt++;
        }
        if (categoryRepository.existsByTenantIdAndCodePrefixIgnoreCase(tenantId, prefix)) {
            prefix = "G" + UUID.randomUUID().toString().substring(0, 4).toUpperCase(Locale.ROOT);
        }
        categoryRepository.save(new Category(tenantId, "General", "🍽️", 0, prefix));
    }

    @Override
    @Transactional
    public void seedDemoCatalog(UUID tenantId, UUID branchId, String businessTemplate) {
        ensureDefaultGeneralCategory(tenantId);
        if (tenantId == null || businessTemplate == null || businessTemplate.isBlank()) {
            return;
        }

        String template = businessTemplate.trim().toUpperCase();
        if ("EMPTY".equals(template)) {
            return;
        }

        switch (template) {
            case "FAST_FOOD" -> seedFastFoodDemo(tenantId, branchId);
            case "TRADITIONAL" -> seedTraditionalDemo(tenantId, branchId);
            case "CAFE", "BAR", "CAFE_BAR" -> seedCafeBarDemo(tenantId, branchId);
            case "GYM_STANDARD" -> seedGymStandardDemo(tenantId);
            default -> {
                // Unknown template or custom -> no demo dishes
            }
        }
        invalidateCatalogCache(tenantId, null);
    }

    private Ingredient saveDemoIngredient(UUID tenantId, String name, String unitOfMeasure, BigDecimal minStockAlert) {
        Ingredient saved = ingredientRepository.save(new Ingredient(tenantId, name, unitOfMeasure, minStockAlert));
        InventoryBridgePort bridgePort = inventoryBridgePortProvider != null
            ? inventoryBridgePortProvider.getIfAvailable()
            : null;
        if (bridgePort != null) {
            Optional<InventoryItemRef> refOpt = bridgePort.createOrLinkCatalogItem(
                new CreateInventoryBridgeItemCommand(
                    tenantId,
                    null,
                    saved.getId(),
                    null,
                    saved.getName(),
                    saved.getUnitOfMeasure(),
                    saved.getMinStockAlert()
                )
            );
            if (refOpt.isPresent()) {
                saved.setInventoryItemId(refOpt.get().id());
                saved = ingredientRepository.save(saved);
            }
        }
        return saved;
    }

    private void seedFastFoodDemo(UUID tenantId, UUID branchId) {
        Category catFastFood = categoryRepository.save(new Category(tenantId, "Comidas Rápidas", "hamburger", 1));
        Category catDrinks = categoryRepository.save(new Category(tenantId, "Bebidas", "cup-soda", 2));

        Ingredient ingBread = saveDemoIngredient(tenantId, "Pan de Hamburguesa", "UNIT", new BigDecimal("10"));
        Ingredient ingBeef = saveDemoIngredient(tenantId, "Carne de Res Molida", "GRAM", new BigDecimal("1000"));
        Ingredient ingDough = saveDemoIngredient(tenantId, "Masa de Pizza", "UNIT", new BigDecimal("10"));
        Ingredient ingCheese = saveDemoIngredient(tenantId, "Queso Mozzarella", "GRAM", new BigDecimal("500"));
        Ingredient ingSoda = saveDemoIngredient(tenantId, "Refresco 500ml", "UNIT", new BigDecimal("12"));

        Dish burger = dishRepository.save(new Dish(
            tenantId,
            null,
            null,
            catFastFood.getId(),
            "FF-001",
            "Hamburguesa Clásica",
            "Hamburguesa artesanal a la parrilla con queso y vegetales frescos",
            new BigDecimal("35.00"),
            true
        ));
        dishRecipeRepository.save(new DishRecipe(burger.getId(), ingBread.getId(), new BigDecimal("1.0000")));
        dishRecipeRepository.save(new DishRecipe(burger.getId(), ingBeef.getId(), new BigDecimal("150.0000")));

        Dish pizza = dishRepository.save(new Dish(
            tenantId,
            null,
            null,
            catFastFood.getId(),
            "FF-002",
            "Pizza Personal",
            "Pizza artesanal personal con salsa pomodoro y mozzarella fundida",
            new BigDecimal("40.00"),
            true
        ));
        dishRecipeRepository.save(new DishRecipe(pizza.getId(), ingDough.getId(), new BigDecimal("1.0000")));
        dishRecipeRepository.save(new DishRecipe(pizza.getId(), ingCheese.getId(), new BigDecimal("120.0000")));

        Dish soda = dishRepository.save(new Dish(
            tenantId,
            null,
            null,
            catDrinks.getId(),
            "FF-003",
            "Refresco 500ml",
            "Bebida gaseosa fría de 500ml",
            new BigDecimal("10.00"),
            true
        ));
        dishRecipeRepository.save(new DishRecipe(soda.getId(), ingSoda.getId(), new BigDecimal("1.0000")));

        seedSampleDailyMenu(
            tenantId,
            branchId,
            "Menú Express de Ejemplo",
            "Menú sugerido de ejemplo para servicio rápido con platos de la plantilla.",
            List.of(burger, pizza, soda)
        );
    }

    private void seedTraditionalDemo(UUID tenantId, UUID branchId) {
        Category catStarters = categoryRepository.save(new Category(tenantId, "Entradas y Sopas", "soup", 1));
        Category catMains = categoryRepository.save(new Category(tenantId, "Platos Fuertes", "utensils", 2));
        Category catDesserts = categoryRepository.save(new Category(tenantId, "Postres", "cake", 3));

        Ingredient ingPeanut = saveDemoIngredient(tenantId, "Maní Molido", "GRAM", new BigDecimal("500"));
        Ingredient ingSteak = saveDemoIngredient(tenantId, "Corte Bife Chorizo", "GRAM", new BigDecimal("1500"));
        Ingredient ingDessert = saveDemoIngredient(tenantId, "Porción Postre Casero", "UNIT", new BigDecimal("5"));

        Dish soup = dishRepository.save(new Dish(
            tenantId,
            null,
            null,
            catStarters.getId(),
            "TR-001",
            "Sopa de Maní",
            "Sopa tradicional boliviana de maní con papas fritas hilo y perejil",
            new BigDecimal("20.00"),
            true
        ));
        dishRecipeRepository.save(new DishRecipe(soup.getId(), ingPeanut.getId(), new BigDecimal("80.0000")));

        Dish steak = dishRepository.save(new Dish(
            tenantId,
            null,
            null,
            catMains.getId(),
            "TR-002",
            "Bife Chorizo a la Carta",
            "Corte selecto de res a la parrilla con guarnición de arroz con queso y ensalada",
            new BigDecimal("65.00"),
            true
        ));
        dishRecipeRepository.save(new DishRecipe(steak.getId(), ingSteak.getId(), new BigDecimal("300.0000")));

        Dish dessert = dishRepository.save(new Dish(
            tenantId,
            null,
            null,
            catDesserts.getId(),
            "TR-003",
            "Postre de la Casa",
            "Postre tradicional elaborado diariamente en cocina",
            new BigDecimal("25.00"),
            true
        ));
        dishRecipeRepository.save(new DishRecipe(dessert.getId(), ingDessert.getId(), new BigDecimal("1.0000")));

        seedSampleDailyMenu(
            tenantId,
            branchId,
            "Menú Ejecutivo de Ejemplo",
            "Menú de almuerzo de ejemplo con entrada, plato fuerte y postre.",
            List.of(soup, steak, dessert)
        );
    }

    private void seedCafeBarDemo(UUID tenantId, UUID branchId) {
        Category catCoffee = categoryRepository.save(new Category(tenantId, "Cafetería", "coffee", 1));
        Category catSnacks = categoryRepository.save(new Category(tenantId, "Snacks y Sándwiches", "sandwich", 2));
        Category catDrinks = categoryRepository.save(new Category(tenantId, "Bebidas Artesanales", "glass-water", 3));

        Ingredient ingCoffee = saveDemoIngredient(tenantId, "Café en Grano Especial", "GRAM", new BigDecimal("500"));
        Ingredient ingBread = saveDemoIngredient(tenantId, "Pan Ciabatta", "UNIT", new BigDecimal("10"));
        Ingredient ingJuice = saveDemoIngredient(tenantId, "Jugo Natural", "ML", new BigDecimal("2000"));

        Dish espresso = dishRepository.save(new Dish(
            tenantId,
            null,
            null,
            catCoffee.getId(),
            "CF-001",
            "Café Especial Espresso",
            "Café de altura boliviano recién molido",
            new BigDecimal("18.00"),
            true
        ));
        dishRecipeRepository.save(new DishRecipe(espresso.getId(), ingCoffee.getId(), new BigDecimal("18.0000")));

        Dish sandwich = dishRepository.save(new Dish(
            tenantId,
            null,
            null,
            catSnacks.getId(),
            "CF-002",
            "Sándwich Gourmet",
            "Sándwich en pan ciabatta tostado con jamón serrano y queso",
            new BigDecimal("28.00"),
            true
        ));
        dishRecipeRepository.save(new DishRecipe(sandwich.getId(), ingBread.getId(), new BigDecimal("1.0000")));

        Dish drink = dishRepository.save(new Dish(
            tenantId,
            null,
            null,
            catDrinks.getId(),
            "CF-003",
            "Jugo / Bebida Artesanal",
            "Bebida refrescante de fruta natural de estación",
            new BigDecimal("15.00"),
            true
        ));
        dishRecipeRepository.save(new DishRecipe(drink.getId(), ingJuice.getId(), new BigDecimal("350.0000")));

        seedSampleDailyMenu(
            tenantId,
            branchId,
            "Carta Cafetería de Ejemplo",
            "Selección sugerida de cafés, sándwiches y bebidas artesanales.",
            List.of(espresso, sandwich, drink)
        );
    }

    private void seedGymStandardDemo(UUID tenantId) {
        Category catMemberships = categoryRepository.save(new Category(tenantId, "Membresías", "fitness", 1, "MEM"));
        Category catBar = categoryRepository.save(new Category(tenantId, "Barra y Suplementos", "store", 2, "SUP"));

        Dish monthly = new Dish(
            tenantId,
            null,
            null,
            catMemberships.getId(),
            "MEM-001",
            "Mensualidad Full",
            "Acceso ilimitado por 30 días en todas las áreas",
            new BigDecimal("250.00"),
            true
        );
        monthly.setItemType(com.restaurant.app.modules.catalog.api.CatalogItemType.SERVICE);
        monthly.setInventoryStrategy(com.restaurant.app.modules.catalog.api.InventoryStrategy.COMMERCIAL_NO_INVENTORY);
        dishRepository.save(monthly);

        Dish dayPass = new Dish(
            tenantId,
            null,
            null,
            catMemberships.getId(),
            "MEM-002",
            "Pase Diario / Clase Suelta",
            "Ingreso válido por 1 sesión",
            new BigDecimal("35.00"),
            true
        );
        dayPass.setItemType(com.restaurant.app.modules.catalog.api.CatalogItemType.SERVICE);
        dayPass.setInventoryStrategy(com.restaurant.app.modules.catalog.api.InventoryStrategy.COMMERCIAL_NO_INVENTORY);
        dishRepository.save(dayPass);

        Dish water = new Dish(
            tenantId,
            null,
            null,
            catBar.getId(),
            "SUP-001",
            "Agua Mineral 500ml",
            "Hidratación fría en recepción",
            new BigDecimal("6.00"),
            true
        );
        water.setItemType(com.restaurant.app.modules.catalog.api.CatalogItemType.PHYSICAL_PRODUCT);
        water.setInventoryStrategy(com.restaurant.app.modules.catalog.api.InventoryStrategy.COMMERCIAL_NO_INVENTORY);
        dishRepository.save(water);
    }

    private void seedSampleDailyMenu(
        UUID tenantId,
        UUID branchId,
        String menuName,
        String description,
        List<Dish> dishes
    ) {
        DailyMenuServiceImpl dailyMenuService = getDailyMenuService();
        if (dailyMenuService == null || dishes == null || dishes.isEmpty()) {
            return;
        }
        List<CreateDailyMenuItemRequest> menuItems = new ArrayList<>();
        for (int i = 0; i < dishes.size(); i++) {
            Dish dish = dishes.get(i);
            menuItems.add(new CreateDailyMenuItemRequest(
                dish.getId(),
                CourseType.GENERAL,
                25,
                null,
                false,
                i + 1,
                true,
                false
            ));
        }
        dailyMenuService.createMenu(
            tenantId,
            new CreateDailyMenuRequest(
                branchId,
                menuName,
                description,
                null,
                PriceMode.INDIVIDUAL_ITEMS,
                null,
                true,
                menuItems
            )
        );
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, BigDecimal> getCatalogBaseCosts(UUID tenantId, UUID branchId) {
        if (tenantId == null) {
            return Collections.emptyMap();
        }
        if (catalogCacheSupport != null) {
            return catalogCacheSupport.getOrLoadBaseCosts(
                tenantId,
                branchId,
                () -> computeCatalogBaseCosts(tenantId, branchId)
            );
        }
        return computeCatalogBaseCosts(tenantId, branchId);
    }

    private Map<UUID, BigDecimal> computeCatalogBaseCosts(UUID tenantId, UUID branchId) {
        InventoryBridgePort bridgePort = inventoryBridgePortProvider != null
            ? inventoryBridgePortProvider.getIfAvailable()
            : null;

        List<Dish> dishes = dishRepository.findByTenantId(tenantId);
        if (dishes.isEmpty()) {
            return Collections.emptyMap();
        }

        Map<UUID, List<DishRecipe>> recipesByDish = new HashMap<>();
        Set<UUID> allIngredientIds = new HashSet<>();

        for (Dish dish : dishes) {
            List<DishRecipe> recipes = dishRecipeRepository.findByDishId(dish.getId());
            if (recipes != null && !recipes.isEmpty()) {
                recipesByDish.put(dish.getId(), recipes);
                for (DishRecipe dr : recipes) {
                    allIngredientIds.add(dr.getIngredientId());
                }
            }
        }

        Map<UUID, UUID> ingredientToInventoryItem = new HashMap<>();
        Set<UUID> inventoryItemIds = new HashSet<>();
        if (!allIngredientIds.isEmpty()) {
            List<Ingredient> ingredients = ingredientRepository.findAllById(allIngredientIds);
            for (Ingredient ing : ingredients) {
                if (ing.getInventoryItemId() != null) {
                    ingredientToInventoryItem.put(ing.getId(), ing.getInventoryItemId());
                    inventoryItemIds.add(ing.getInventoryItemId());
                }
            }
        }

        Map<UUID, BigDecimal> baseUnitCosts = (bridgePort != null && !inventoryItemIds.isEmpty())
            ? bridgePort.getBaseUnitCosts(tenantId, branchId, inventoryItemIds)
            : Collections.emptyMap();

        Map<UUID, BigDecimal> result = new LinkedHashMap<>();
        for (Dish dish : dishes) {
            List<DishRecipe> recipes = recipesByDish.get(dish.getId());
            if (recipes != null && !recipes.isEmpty()) {
                BigDecimal dishCost = BigDecimal.ZERO;
                for (DishRecipe dr : recipes) {
                    UUID invId = ingredientToInventoryItem.get(dr.getIngredientId());
                    BigDecimal unitCost = invId != null ? baseUnitCosts.getOrDefault(invId, BigDecimal.ZERO) : BigDecimal.ZERO;
                    if (unitCost != null && unitCost.compareTo(BigDecimal.ZERO) > 0) {
                        BigDecimal ingCost = dr.getQuantity().multiply(unitCost);
                        dishCost = dishCost.add(ingCost);
                    }
                }
                result.put(dish.getId(), dishCost.setScale(2, RoundingMode.HALF_UP));
            } else {
                result.put(dish.getId(), BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
            }
        }

        return result;
    }

    @Override
    @Transactional
    public void deactivateSellableIfActive(UUID tenantId, UUID sellableId) {
        if (tenantId == null || sellableId == null) {
            return;
        }
        Optional<Dish> dishOpt = dishRepository.findByIdAndTenantId(sellableId, tenantId);
        if (dishOpt.isPresent()) {
            Dish dish = dishOpt.get();
            if (!dish.isDeleted() && dish.isActive()) {
                dish.setActive(false);
                dishRepository.save(dish);
                invalidateCatalogCache(tenantId, dish.getBranchId());
            }
            return;
        }
        Optional<Combo> comboOpt = comboRepository.findByIdAndTenantId(sellableId, tenantId);
        if (comboOpt.isPresent()) {
            Combo combo = comboOpt.get();
            if (!combo.isDeleted() && combo.isActive()) {
                combo.setActive(false);
                comboRepository.save(combo);
                invalidateCatalogCache(tenantId, null);
            }
        }
    }
}
