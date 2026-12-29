package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.common.exception.ResourceConflictException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.core.entitlements.api.QuotaResource;
import com.restaurant.app.core.entitlements.api.TenantEntitlementService;
import com.restaurant.app.core.inventory.api.CatalogBridgePort;
import com.restaurant.app.core.inventory.api.CreateDirectSellableInventoryCommand;
import com.restaurant.app.core.inventory.api.CreateInventoryBridgeItemCommand;
import com.restaurant.app.core.inventory.api.InventoryBridgePort;
import com.restaurant.app.core.inventory.api.InventoryCostChangedEvent;
import com.restaurant.app.core.inventory.api.InventoryItemRef;
import com.restaurant.app.core.inventory.api.InventoryItemSnapshot;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.company.api.BranchDto;
import com.restaurant.app.modules.company.api.BranchPublicApi;
import com.restaurant.app.modules.inventory.api.CreateInventoryItemRequest;
import com.restaurant.app.modules.inventory.api.InventoryItemDto;
import com.restaurant.app.modules.inventory.api.InventoryItemNature;
import com.restaurant.app.modules.inventory.api.InventoryItemType;
import com.restaurant.app.modules.inventory.api.InventoryLotStatus;
import com.restaurant.app.modules.inventory.api.RotationPolicy;
import com.restaurant.app.modules.inventory.api.UpdateInventoryItemRequest;
import jakarta.persistence.criteria.Predicate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional
class InventoryItemService implements InventoryBridgePort {

    private static final String AUTO_SKU_PREFIX = "INV-";
    private static final String DEFAULT_TIMEZONE = "America/La_Paz";

    private final InventoryItemRepository inventoryItemRepository;
    private final BranchStockRepository branchStockRepository;
    private final ObjectProvider<BranchPublicApi> branchPublicApiProvider;
    private final ObjectProvider<ApplicationEventPublisher> eventPublisherProvider;
    private final ObjectProvider<KardexMovementRepository> kardexMovementRepositoryProvider;
    private final ObjectProvider<CatalogBridgePort> catalogBridgePortProvider;
    private final ObjectProvider<InventoryCategoryRepository> categoryRepositoryProvider;
    private final ObjectProvider<InventoryCategoryService> categoryServiceProvider;
    private final ObjectProvider<InventoryItemPackagingRepository> packagingRepositoryProvider;
    private final ObjectProvider<InventoryLotRepository> lotRepositoryProvider;
    private final ObjectProvider<TenantEntitlementService> tenantEntitlementServiceProvider;
    private final ObjectProvider<StockLedgerEngine> stockLedgerEngineProvider;

    InventoryItemService(
        InventoryItemRepository inventoryItemRepository,
        BranchStockRepository branchStockRepository,
        ObjectProvider<BranchPublicApi> branchPublicApiProvider
    ) {
        this(
            inventoryItemRepository, branchStockRepository, branchPublicApiProvider,
            null, null, null, null, null, null, null, null, null
        );
    }

    InventoryItemService(
        InventoryItemRepository inventoryItemRepository,
        BranchStockRepository branchStockRepository,
        ObjectProvider<BranchPublicApi> branchPublicApiProvider,
        ObjectProvider<ApplicationEventPublisher> eventPublisherProvider
    ) {
        this(
            inventoryItemRepository, branchStockRepository, branchPublicApiProvider,
            eventPublisherProvider, null, null, null, null, null, null, null, null
        );
    }

    InventoryItemService(
        InventoryItemRepository inventoryItemRepository,
        BranchStockRepository branchStockRepository,
        ObjectProvider<BranchPublicApi> branchPublicApiProvider,
        ObjectProvider<ApplicationEventPublisher> eventPublisherProvider,
        ObjectProvider<KardexMovementRepository> kardexMovementRepositoryProvider,
        ObjectProvider<CatalogBridgePort> catalogBridgePortProvider,
        ObjectProvider<InventoryCategoryRepository> categoryRepositoryProvider,
        ObjectProvider<InventoryCategoryService> categoryServiceProvider,
        ObjectProvider<InventoryItemPackagingRepository> packagingRepositoryProvider,
        ObjectProvider<InventoryLotRepository> lotRepositoryProvider,
        ObjectProvider<TenantEntitlementService> tenantEntitlementServiceProvider
    ) {
        this(
            inventoryItemRepository, branchStockRepository, branchPublicApiProvider,
            eventPublisherProvider, kardexMovementRepositoryProvider, catalogBridgePortProvider,
            categoryRepositoryProvider, categoryServiceProvider, packagingRepositoryProvider,
            lotRepositoryProvider, tenantEntitlementServiceProvider, null
        );
    }

    @Autowired
    InventoryItemService(
        InventoryItemRepository inventoryItemRepository,
        BranchStockRepository branchStockRepository,
        ObjectProvider<BranchPublicApi> branchPublicApiProvider,
        ObjectProvider<ApplicationEventPublisher> eventPublisherProvider,
        ObjectProvider<KardexMovementRepository> kardexMovementRepositoryProvider,
        ObjectProvider<CatalogBridgePort> catalogBridgePortProvider,
        ObjectProvider<InventoryCategoryRepository> categoryRepositoryProvider,
        ObjectProvider<InventoryCategoryService> categoryServiceProvider,
        ObjectProvider<InventoryItemPackagingRepository> packagingRepositoryProvider,
        ObjectProvider<InventoryLotRepository> lotRepositoryProvider,
        ObjectProvider<TenantEntitlementService> tenantEntitlementServiceProvider,
        ObjectProvider<StockLedgerEngine> stockLedgerEngineProvider
    ) {
        this.inventoryItemRepository = inventoryItemRepository;
        this.branchStockRepository = branchStockRepository;
        this.branchPublicApiProvider = branchPublicApiProvider;
        this.eventPublisherProvider = eventPublisherProvider;
        this.kardexMovementRepositoryProvider = kardexMovementRepositoryProvider;
        this.catalogBridgePortProvider = catalogBridgePortProvider;
        this.categoryRepositoryProvider = categoryRepositoryProvider;
        this.categoryServiceProvider = categoryServiceProvider;
        this.packagingRepositoryProvider = packagingRepositoryProvider;
        this.lotRepositoryProvider = lotRepositoryProvider;
        this.tenantEntitlementServiceProvider = tenantEntitlementServiceProvider;
        this.stockLedgerEngineProvider = stockLedgerEngineProvider;
    }

    @Transactional(readOnly = true)
    public List<InventoryItemDto> searchItems(
        UUID tenantId,
        UUID branchId,
        String search,
        InventoryItemType itemType,
        Boolean activeOnly
    ) {
        return searchItems(tenantId, branchId, null, null, search, itemType, activeOnly);
    }

    @Transactional(readOnly = true)
    public List<InventoryItemDto> searchItems(
        UUID tenantId,
        UUID branchId,
        UUID categoryId,
        InventoryItemNature itemNature,
        String search,
        InventoryItemType itemType,
        Boolean activeOnly
    ) {
        InventoryCategoryService categoryService = categoryServiceProvider != null
            ? categoryServiceProvider.getIfAvailable()
            : null;
        Set<UUID> subtreeCategoryIds = (categoryId != null && categoryService != null)
            ? categoryService.resolveSubtreeCategoryIds(tenantId, categoryId)
            : (categoryId != null ? Set.of(categoryId) : Set.of());

        Specification<InventoryItem> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("tenantId"), tenantId));
            predicates.add(cb.isNull(root.get("deletedAt")));

            if (branchId != null) {
                predicates.add(cb.or(
                    cb.isNull(root.get("branchId")),
                    cb.equal(root.get("branchId"), branchId)
                ));
            }
            if (!subtreeCategoryIds.isEmpty()) {
                predicates.add(root.get("categoryId").in(subtreeCategoryIds));
            }
            if (itemNature != null) {
                predicates.add(cb.equal(root.get("itemNature"), itemNature));
            }
            if (itemType != null) {
                predicates.add(cb.equal(root.get("itemType"), itemType));
            }
            if (Boolean.TRUE.equals(activeOnly)) {
                predicates.add(cb.isTrue(root.get("isActive")));
            }
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                    cb.like(cb.lower(root.get("code")), pattern),
                    cb.like(cb.lower(root.get("name")), pattern),
                    cb.like(cb.lower(cb.coalesce(root.get("barcode"), "")), pattern)
                ));
            }

            return cb.and(predicates.toArray(Predicate[]::new));
        };

        List<InventoryItem> items = inventoryItemRepository.findAll(spec, Sort.by(Sort.Direction.ASC, "name"));
        Map<UUID, String> categoryNames = loadCategoryNames(tenantId);
        return items.stream()
            .map(i -> toDto(i, categoryNames))
            .toList();
    }

    @Transactional(readOnly = true)
    public InventoryItemDto getItemById(UUID tenantId, UUID id) {
        InventoryItem item = inventoryItemRepository.findByIdAndTenantId(id, tenantId)
            .filter(i -> !i.isDeleted())
            .orElseThrow(() -> new EntityNotFoundException("Ítem de inventario", id));
        return toDto(item);
    }

    public InventoryItemDto createItem(UUID tenantId, CreateInventoryItemRequest request) {
        if (request == null) {
            throw new ValidationException("Los datos del ítem de inventario son obligatorios");
        }
        TenantEntitlementService entitlementService = tenantEntitlementServiceProvider != null
            ? tenantEntitlementServiceProvider.getIfAvailable()
            : null;
        if (entitlementService != null) {
            long currentCount = inventoryItemRepository.countByTenantIdAndDeletedAtIsNull(tenantId);
            entitlementService.assertQuotaAvailable(tenantId, QuotaResource.INVENTORY_ITEMS, currentCount + 1);
        }

        validateBranchOwnershipIfPresent(tenantId, request.branchId());

        String code = (request.code() != null && !request.code().isBlank())
            ? normalizeCode(request.code())
            : generateNextSkuCode(tenantId);

        if (inventoryItemRepository.existsByTenantIdAndCodeIgnoreCase(tenantId, code)) {
            throw new ResourceConflictException("Ya existe un ítem de inventario con el código '" + code + "'");
        }

        String barcode = trimToNull(request.barcode(), 80);
        if (barcode != null) {
            assertBarcodeUnique(tenantId, barcode, null);
        }

        InventoryCategoryPathHelper.EffectiveCategoryPolicy policy = resolveCategoryPolicy(tenantId, request.categoryId());
        InventoryItemNature nature = resolveNature(request.itemNature(), request.itemType(), policy, request.categoryId());
        InventoryItemType itemType = resolveItemType(request.itemType(), nature);

        boolean trackLots = request.trackLots() != null ? request.trackLots() : (policy != null && policy.trackLots());
        boolean trackExpiration = trackLots
            && (request.trackExpiration() != null ? request.trackExpiration() : (policy != null && policy.trackExpiration()));
        RotationPolicy rotationPolicy = resolveRotationPolicy(trackLots, trackExpiration, request.rotationPolicy());
        Integer expiryAlertDays = request.expiryAlertDays() != null
            ? validateNonNegative(request.expiryAlertDays())
            : (trackExpiration && policy != null ? policy.expiryAlertDays() : null);

        BigDecimal initialStock = scaleStock(request.currentStock());
        BigDecimal baseUnitCost = scaleCost(request.baseUnitCost());
        StockLedgerEngine ledgerEngine = stockLedgerEngineProvider != null
            ? stockLedgerEngineProvider.getIfAvailable()
            : null;

        InventoryItem item = new InventoryItem(
            tenantId,
            request.branchId(),
            code,
            truncate(request.name().trim(), 150),
            truncate(request.unit().trim(), 30),
            itemType,
            baseUnitCost,
            ledgerEngine != null ? BigDecimal.ZERO : initialStock,
            scaleStock(request.minStock()),
            request.isActive() != null ? request.isActive() : true
        );
        item.setCategoryId(request.categoryId());
        item.setBarcode(barcode);
        item.setItemNature(nature);
        item.setTrackLots(trackLots);
        item.setTrackExpiration(trackExpiration);
        item.setRotationPolicy(rotationPolicy);
        item.setExpiryAlertDays(expiryAlertDays);

        InventoryItem saved = inventoryItemRepository.saveAndFlush(item);

        if (initialStock.compareTo(BigDecimal.ZERO) > 0) {
            if (ledgerEngine != null) {
                UUID effectiveBranchId = request.branchId() != null ? request.branchId() : TenantContextHolder.getBranchId();
                if (effectiveBranchId == null) {
                    throw new ValidationException("Debe especificar una sucursal (branchId) para registrar stock inicial");
                }
                ledgerEngine.recordInitialStock(
                    tenantId,
                    effectiveBranchId,
                    saved,
                    initialStock,
                    baseUnitCost,
                    null,
                    null,
                    TenantContextHolder.getUserId()
                );
            } else {
                recordInitialStockForNewItem(tenantId, request.branchId(), saved, initialStock, baseUnitCost);
            }
        }

        handleCatalogBridgeTarget(tenantId, request, saved);
        ApplicationEventPublisher publisher = eventPublisherProvider != null ? eventPublisherProvider.getIfAvailable() : null;
        if (publisher != null) {
            publisher.publishEvent(new InventoryCostChangedEvent(tenantId, saved.getBranchId()));
        }
        return toDto(saved);
    }

    private void recordInitialStockForNewItem(
        UUID tenantId,
        UUID requestedBranchId,
        InventoryItem saved,
        BigDecimal initialQty,
        BigDecimal unitCost
    ) {
        UUID effectiveBranchId = requestedBranchId != null ? requestedBranchId : TenantContextHolder.getBranchId();
        if (effectiveBranchId == null) {
            throw new ValidationException("Debe especificar una sucursal (branchId) para registrar stock inicial");
        }

        BranchStock stock = branchStockRepository
            .findByTenantIdAndBranchIdAndInventoryItemId(tenantId, effectiveBranchId, saved.getId())
            .orElseGet(() -> new BranchStock(tenantId, effectiveBranchId, null, null, BigDecimal.ZERO, unitCost));
        stock.setInventoryItemId(saved.getId());
        stock.setCurrentQuantity(initialQty);
        stock.setAverageUnitCost(unitCost);
        branchStockRepository.save(stock);

        UUID lotId = null;
        if (saved.isTrackLots()) {
            InventoryLotRepository lotRepo = lotRepositoryProvider != null ? lotRepositoryProvider.getIfAvailable() : null;
            if (lotRepo != null) {
                LocalDate branchToday = resolveBranchToday(effectiveBranchId);
                String autoCode = "AUTO-" + DateTimeFormatter.BASIC_ISO_DATE.format(branchToday);
                InventoryLot lot = new InventoryLot(
                    tenantId,
                    effectiveBranchId,
                    saved.getId(),
                    autoCode,
                    branchToday,
                    null,
                    unitCost,
                    initialQty,
                    initialQty,
                    InventoryLotStatus.ACTIVE,
                    null
                );
                lotId = lotRepo.save(lot).getId();
            }
        }

        KardexMovementRepository kardexRepo = kardexMovementRepositoryProvider != null
            ? kardexMovementRepositoryProvider.getIfAvailable()
            : null;
        if (kardexRepo != null) {
            KardexMovement movement = new KardexMovement(
                tenantId,
                effectiveBranchId,
                null,
                null,
                "INITIAL_STOCK",
                initialQty,
                unitCost,
                unitCost.multiply(initialQty).setScale(2, RoundingMode.HALF_UP),
                initialQty,
                null,
                Instant.now(),
                TenantContextHolder.getUserId()
            );
            movement.setInventoryItemId(saved.getId());
            movement.setLotId(lotId);
            kardexRepo.save(movement);
        }
    }

    private void handleCatalogBridgeTarget(
        UUID tenantId,
        CreateInventoryItemRequest request,
        InventoryItem saved
    ) {
        String target = request.catalogTarget() != null
            ? request.catalogTarget().trim().toUpperCase(Locale.ROOT)
            : "INVENTORY_ONLY";
        if ("INVENTORY_ONLY".equals(target) || target.isBlank()) {
            return;
        }
        CatalogBridgePort catalogBridge = catalogBridgePortProvider != null
            ? catalogBridgePortProvider.getIfAvailable()
            : null;
        if (catalogBridge == null) {
            return;
        }

        UUID effectiveBranchId = saved.getBranchId() != null
            ? saved.getBranchId()
            : TenantContextHolder.getBranchId();

        if ("RAW_MATERIAL".equals(target)) {
            catalogBridge.createOrLinkRawMaterialFromInventory(
                tenantId,
                saved.getId(),
                saved.getName(),
                saved.getUnit(),
                saved.getMinStock()
            );
            return;
        }

        if ("DIRECT_SELLABLE".equals(target)) {
            Optional<UUID> dishIdOpt = catalogBridge.createDirectSellableFromInventory(
                tenantId,
                saved.getBranchId(),
                saved.getId(),
                saved.getCode(),
                saved.getName(),
                request.catalogCategoryId(),
                request.catalogSalePrice()
            );
            if (dishIdOpt.isPresent() && effectiveBranchId != null) {
                upsertDirectSellableBranchStock(
                    tenantId,
                    effectiveBranchId,
                    dishIdOpt.get(),
                    saved.getId(),
                    saved.getCurrentStock(),
                    saved.getBaseUnitCost()
                );
            }
        }
    }

    private void upsertDirectSellableBranchStock(
        UUID tenantId,
        UUID branchId,
        UUID dishId,
        UUID inventoryItemId,
        BigDecimal initialQty,
        BigDecimal unitCost
    ) {
        BigDecimal safeQty = scaleStock(initialQty);
        BigDecimal safeCost = scaleCost(unitCost);
        Optional<BranchStock> byItem = branchStockRepository
            .findByTenantIdAndBranchIdAndInventoryItemId(tenantId, branchId, inventoryItemId);
        if (byItem.isPresent()) {
            BranchStock stock = byItem.get();
            if (stock.getDishId() == null) {
                stock.setDishId(dishId);
                branchStockRepository.save(stock);
            }
            return;
        }

        BranchStock stock = branchStockRepository
            .findByTenantIdAndBranchIdAndDishId(tenantId, branchId, dishId)
            .orElseGet(() -> new BranchStock(tenantId, branchId, null, dishId, BigDecimal.ZERO, safeCost));
        stock.setInventoryItemId(inventoryItemId);
        stock.setCurrentQuantity(safeQty);
        stock.setAverageUnitCost(safeCost);
        branchStockRepository.save(stock);

        if (safeQty.compareTo(BigDecimal.ZERO) > 0) {
            KardexMovementRepository kardexRepo = kardexMovementRepositoryProvider != null
                ? kardexMovementRepositoryProvider.getIfAvailable()
                : null;
            if (kardexRepo != null) {
                KardexMovement movement = new KardexMovement(
                    tenantId,
                    branchId,
                    null,
                    dishId,
                    "INITIAL_STOCK",
                    safeQty,
                    safeCost,
                    safeCost.multiply(safeQty).setScale(2, RoundingMode.HALF_UP),
                    safeQty,
                    null,
                    Instant.now(),
                    null
                );
                movement.setInventoryItemId(inventoryItemId);
                kardexRepo.save(movement);
            }
        }
    }

    public InventoryItemDto updateItem(UUID tenantId, UUID id, UpdateInventoryItemRequest request) {
        if (request == null) {
            throw new ValidationException("Los datos de actualización del ítem son obligatorios");
        }
        if (request.currentStock() != null) {
            throw new ValidationException(
                "No se permite editar el stock directamente en la ficha del artículo. " +
                "Utilice recepción de compras, bajas tipificadas o conteo físico."
            );
        }

        InventoryItem item = inventoryItemRepository.findByIdAndTenantId(id, tenantId)
            .filter(i -> !i.isDeleted())
            .orElseThrow(() -> new EntityNotFoundException("Ítem de inventario", id));

        String requestedUnit = truncate(request.unit().trim(), 30);
        if (!item.getUnit().equalsIgnoreCase(requestedUnit)) {
            KardexMovementRepository kardexRepo = kardexMovementRepositoryProvider != null
                ? kardexMovementRepositoryProvider.getIfAvailable()
                : null;
            if (kardexRepo != null && kardexRepo.existsByTenantIdAndInventoryItemId(tenantId, id)) {
                throw new BusinessRuleException(
                    "No se puede modificar la unidad base porque el artículo ya registra movimientos en Kardex."
                );
            }
        }

        if (request.branchId() != null) {
            validateBranchOwnershipIfPresent(tenantId, request.branchId());
            item.setBranchId(request.branchId());
        }

        if (request.code() != null && !request.code().isBlank()) {
            String newCode = normalizeCode(request.code());
            if (inventoryItemRepository.existsByTenantIdAndCodeIgnoreCaseAndIdNot(tenantId, newCode, id)) {
                throw new ResourceConflictException("Ya existe un ítem de inventario con el código '" + newCode + "'");
            }
            item.setCode(newCode);
        }

        if (request.barcode() != null) {
            String newBarcode = trimToNull(request.barcode(), 80);
            if (newBarcode != null) {
                assertBarcodeUnique(tenantId, newBarcode, id);
            }
            item.setBarcode(newBarcode);
        }

        if (request.categoryId() != null) {
            validateCategoryOwnership(tenantId, request.categoryId());
            item.setCategoryId(request.categoryId());
        }

        item.setName(truncate(request.name().trim(), 150));
        item.setUnit(requestedUnit);

        if (request.itemNature() != null) {
            item.setItemNature(request.itemNature());
            if (request.itemType() == null) {
                item.setItemType(resolveItemType(null, request.itemNature()));
            }
        }
        if (request.itemType() != null) {
            item.setItemType(request.itemType());
            if (request.itemNature() == null) {
                item.setItemNature(request.itemType() == InventoryItemType.FINISHED_GOOD
                    ? InventoryItemNature.MERCHANDISE
                    : InventoryItemNature.RAW_MATERIAL);
            }
        }

        boolean trackLots = request.trackLots() != null ? request.trackLots() : item.isTrackLots();
        boolean trackExpiration = trackLots
            && (request.trackExpiration() != null ? request.trackExpiration() : item.isTrackExpiration());
        RotationPolicy rotationPolicy = resolveRotationPolicy(
            trackLots,
            trackExpiration,
            request.rotationPolicy() != null ? request.rotationPolicy() : item.getRotationPolicy()
        );
        item.setTrackLots(trackLots);
        item.setTrackExpiration(trackExpiration);
        item.setRotationPolicy(rotationPolicy);
        if (request.expiryAlertDays() != null) {
            item.setExpiryAlertDays(validateNonNegative(request.expiryAlertDays()));
        }

        if (request.baseUnitCost() != null) {
            item.setBaseUnitCost(scaleCost(request.baseUnitCost()));
        }
        if (request.minStock() != null) {
            item.setMinStock(scaleStock(request.minStock()));
        }
        if (request.isActive() != null) {
            item.setActive(request.isActive());
        }

        InventoryItem saved = inventoryItemRepository.save(item);
        if (request.baseUnitCost() != null) {
            ApplicationEventPublisher publisher = eventPublisherProvider != null ? eventPublisherProvider.getIfAvailable() : null;
            if (publisher != null) {
                publisher.publishEvent(new InventoryCostChangedEvent(tenantId, saved.getBranchId()));
            }
        }
        return toDto(saved);
    }

    @Override
    public Optional<InventoryItemRef> createOrLinkCatalogItem(CreateInventoryBridgeItemCommand cmd) {
        if (cmd == null || cmd.tenantId() == null || cmd.name() == null || cmd.name().isBlank()
            || cmd.unit() == null || cmd.unit().isBlank()) {
            return Optional.empty();
        }

        UUID tenantId = cmd.tenantId();
        UUID branchId = cmd.branchId();
        UUID legacyIngredientId = cmd.legacyIngredientId();

        List<BranchStock> existingStocks = legacyIngredientId != null
            ? branchStockRepository.findByTenantIdAndIngredientId(tenantId, legacyIngredientId)
            : List.of();

        for (BranchStock bs : existingStocks) {
            if (bs.getInventoryItemId() != null) {
                Optional<InventoryItem> existingItemOpt = inventoryItemRepository
                    .findByIdAndTenantId(bs.getInventoryItemId(), tenantId);
                if (existingItemOpt.isPresent()) {
                    InventoryItem existingItem = existingItemOpt.get();
                    syncBranchStocksForIngredient(tenantId, branchId, legacyIngredientId, existingItem.getId(), existingStocks);
                    return Optional.of(toRef(existingItem));
                }
            }
        }

        String resolvedCode;
        if (cmd.suggestedCode() != null && !cmd.suggestedCode().isBlank()) {
            String candidate = normalizeCode(cmd.suggestedCode());
            resolvedCode = inventoryItemRepository.existsByTenantIdAndCodeIgnoreCase(tenantId, candidate)
                ? generateNextSkuCode(tenantId)
                : candidate;
        } else {
            resolvedCode = generateNextSkuCode(tenantId);
        }

        BigDecimal initialStock = BigDecimal.ZERO;
        BigDecimal initialCost = BigDecimal.ZERO;
        if (!existingStocks.isEmpty()) {
            for (BranchStock bs : existingStocks) {
                if (bs.getCurrentQuantity() != null) {
                    initialStock = initialStock.add(bs.getCurrentQuantity());
                }
                if (branchId != null && branchId.equals(bs.getBranchId())
                    && bs.getAverageUnitCost() != null
                    && bs.getAverageUnitCost().compareTo(BigDecimal.ZERO) > 0) {
                    initialCost = bs.getAverageUnitCost();
                }
            }
            if (initialCost.compareTo(BigDecimal.ZERO) == 0) {
                initialCost = existingStocks.stream()
                    .map(BranchStock::getAverageUnitCost)
                    .filter(cost -> cost != null && cost.compareTo(BigDecimal.ZERO) > 0)
                    .findFirst()
                    .orElse(BigDecimal.ZERO);
            }
        }

        InventoryItem newItem = new InventoryItem(
            tenantId,
            null,
            resolvedCode,
            truncate(cmd.name().trim(), 150),
            truncate(cmd.unit().trim(), 30),
            InventoryItemType.RAW,
            scaleCost(initialCost),
            scaleStock(initialStock),
            scaleStock(cmd.minStock()),
            true
        );

        InventoryItem saved = inventoryItemRepository.save(newItem);

        if (legacyIngredientId != null) {
            syncBranchStocksForIngredient(tenantId, branchId, legacyIngredientId, saved.getId(), existingStocks);
        }

        return Optional.of(toRef(saved));
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, InventoryItemSnapshot> getInventorySnapshots(UUID tenantId, Collection<UUID> inventoryItemIds) {
        if (tenantId == null || inventoryItemIds == null || inventoryItemIds.isEmpty()) {
            return Map.of();
        }
        return inventoryItemRepository.findByTenantIdAndIdIn(tenantId, inventoryItemIds)
            .stream()
            .collect(Collectors.toMap(
                InventoryItem::getId,
                this::toSnapshot,
                (a, b) -> a,
                LinkedHashMap::new
            ));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<InventoryItemSnapshot> findInventoryItemById(UUID tenantId, UUID inventoryItemId) {
        if (tenantId == null || inventoryItemId == null) {
            return Optional.empty();
        }
        return inventoryItemRepository.findByIdAndTenantId(inventoryItemId, tenantId)
            .map(this::toSnapshot);
    }

    @Override
    public Optional<InventoryItemRef> createDirectSellableInventory(CreateDirectSellableInventoryCommand cmd) {
        if (cmd == null || cmd.tenantId() == null || cmd.dishId() == null
            || cmd.name() == null || cmd.name().isBlank()) {
            return Optional.empty();
        }
        UUID tenantId = cmd.tenantId();
        UUID branchId = cmd.branchId() != null ? cmd.branchId() : TenantContextHolder.getBranchId();
        String unit = (cmd.unit() != null && !cmd.unit().isBlank())
            ? truncate(cmd.unit().trim().toUpperCase(Locale.ROOT), 30)
            : "UND";

        InventoryItem item = null;
        if (cmd.suggestedCode() != null && !cmd.suggestedCode().isBlank()) {
            item = inventoryItemRepository
                .findByTenantIdAndCodeIgnoreCase(tenantId, normalizeCode(cmd.suggestedCode()))
                .orElse(null);
        }

        BigDecimal initialStock = scaleStock(cmd.initialStock());
        BigDecimal minStock = scaleStock(cmd.minStock());
        BigDecimal baseUnitCost = scaleCost(cmd.baseUnitCost());

        if (item == null) {
            String resolvedCode = (cmd.suggestedCode() != null && !cmd.suggestedCode().isBlank())
                ? normalizeCode(cmd.suggestedCode())
                : generateNextSkuCode(tenantId);
            item = new InventoryItem(
                tenantId,
                branchId,
                resolvedCode,
                truncate(cmd.name().trim(), 150),
                unit,
                InventoryItemType.FINISHED_GOOD,
                baseUnitCost,
                initialStock,
                minStock,
                true
            );
            item = inventoryItemRepository.save(item);
        }

        if (branchId != null) {
            upsertDirectSellableBranchStock(
                tenantId,
                branchId,
                cmd.dishId(),
                item.getId(),
                item.getCurrentStock(),
                item.getBaseUnitCost()
            );
        }
        return Optional.of(toRef(item));
    }

    private InventoryItemSnapshot toSnapshot(InventoryItem item) {
        BigDecimal current = item.getCurrentStock() != null ? item.getCurrentStock() : BigDecimal.ZERO;
        BigDecimal min = item.getMinStock() != null ? item.getMinStock() : BigDecimal.ZERO;
        return new InventoryItemSnapshot(
            item.getId(),
            item.getCode(),
            item.getName(),
            item.getUnit(),
            current,
            min,
            item.getBaseUnitCost() != null ? item.getBaseUnitCost() : BigDecimal.ZERO,
            current.compareTo(min) <= 0,
            item.isActive(),
            item.getItemNature() != null ? item.getItemNature().name() : InventoryItemNature.RAW_MATERIAL.name(),
            item.isTrackLots(),
            item.isTrackExpiration(),
            item.getRotationPolicy() != null ? item.getRotationPolicy().name() : RotationPolicy.NONE.name()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<BigDecimal> getBaseUnitCost(UUID tenantId, UUID branchId, UUID inventoryItemId) {
        if (tenantId == null || inventoryItemId == null) {
            return Optional.empty();
        }

        Optional<InventoryItem> itemOpt = inventoryItemRepository.findByIdAndTenantId(inventoryItemId, tenantId);
        if (itemOpt.isPresent()) {
            BigDecimal baseCost = itemOpt.get().getBaseUnitCost();
            if (baseCost != null && baseCost.compareTo(BigDecimal.ZERO) > 0) {
                return Optional.of(baseCost);
            }
        }

        if (branchId != null) {
            Optional<BranchStock> bsOpt = branchStockRepository
                .findByTenantIdAndBranchIdAndInventoryItemId(tenantId, branchId, inventoryItemId);
            if (bsOpt.isPresent() && bsOpt.get().getAverageUnitCost() != null) {
                BigDecimal avgCost = bsOpt.get().getAverageUnitCost();
                if (avgCost.compareTo(BigDecimal.ZERO) > 0 || itemOpt.isEmpty()) {
                    return Optional.of(avgCost);
                }
            }
        }

        return itemOpt.map(item -> item.getBaseUnitCost() != null ? item.getBaseUnitCost() : BigDecimal.ZERO);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, BigDecimal> getBaseUnitCosts(UUID tenantId, UUID branchId, Collection<UUID> inventoryItemIds) {
        if (tenantId == null || inventoryItemIds == null || inventoryItemIds.isEmpty()) {
            return Map.of();
        }

        Map<UUID, InventoryItem> itemsById = inventoryItemRepository.findByTenantIdAndIdIn(tenantId, inventoryItemIds)
            .stream()
            .collect(Collectors.toMap(InventoryItem::getId, item -> item, (a, b) -> a));

        Map<UUID, BranchStock> stocksByItemId = branchId != null
            ? branchStockRepository.findByTenantIdAndBranchIdAndInventoryItemIdIn(tenantId, branchId, inventoryItemIds)
                .stream()
                .filter(bs -> bs.getInventoryItemId() != null)
                .collect(Collectors.toMap(BranchStock::getInventoryItemId, bs -> bs, (a, b) -> a))
            : Map.of();

        Map<UUID, BigDecimal> result = new LinkedHashMap<>();
        for (UUID itemId : inventoryItemIds) {
            if (itemId == null) {
                continue;
            }
            InventoryItem item = itemsById.get(itemId);
            BranchStock stock = stocksByItemId.get(itemId);

            if (item != null && item.getBaseUnitCost() != null && item.getBaseUnitCost().compareTo(BigDecimal.ZERO) > 0) {
                result.put(itemId, item.getBaseUnitCost());
            } else if (stock != null && stock.getAverageUnitCost() != null && stock.getAverageUnitCost().compareTo(BigDecimal.ZERO) > 0) {
                result.put(itemId, stock.getAverageUnitCost());
            } else if (item != null) {
                result.put(itemId, item.getBaseUnitCost() != null ? item.getBaseUnitCost() : BigDecimal.ZERO);
            } else if (stock != null) {
                result.put(itemId, stock.getAverageUnitCost() != null ? stock.getAverageUnitCost() : BigDecimal.ZERO);
            }
        }
        return result;
    }

    private void syncBranchStocksForIngredient(
        UUID tenantId,
        UUID branchId,
        UUID legacyIngredientId,
        UUID inventoryItemId,
        List<BranchStock> existingStocks
    ) {
        boolean branchAlreadyExists = false;
        for (BranchStock bs : existingStocks) {
            if (branchId != null && branchId.equals(bs.getBranchId())) {
                branchAlreadyExists = true;
            }
            if (!inventoryItemId.equals(bs.getInventoryItemId())) {
                bs.setInventoryItemId(inventoryItemId);
                branchStockRepository.save(bs);
            }
        }

        if (branchId != null && !branchAlreadyExists) {
            Optional<BranchStock> directStockOpt = branchStockRepository
                .findByTenantIdAndBranchIdAndIngredientId(tenantId, branchId, legacyIngredientId);
            BranchStock stock = directStockOpt.orElseGet(() ->
                new BranchStock(tenantId, branchId, legacyIngredientId, null, BigDecimal.ZERO, BigDecimal.ZERO)
            );
            stock.setInventoryItemId(inventoryItemId);
            branchStockRepository.save(stock);
        }
    }

    String generateNextSkuCode(UUID tenantId) {
        List<String> existingCodes = inventoryItemRepository
            .findCodesByTenantIdAndPrefixPattern(tenantId, AUTO_SKU_PREFIX + "%");

        int maxSeq = 0;
        for (String code : existingCodes) {
            if (code != null && code.length() > AUTO_SKU_PREFIX.length()) {
                String suffix = code.substring(AUTO_SKU_PREFIX.length());
                try {
                    int seq = Integer.parseInt(suffix);
                    if (seq > maxSeq) {
                        maxSeq = seq;
                    }
                } catch (NumberFormatException ignored) {
                    // Ignorar codigos con sufijo no numerico
                }
            }
        }

        int next = maxSeq + 1;
        String candidate = String.format(Locale.ROOT, "%s%04d", AUTO_SKU_PREFIX, next);
        while (inventoryItemRepository.existsByTenantIdAndCodeIgnoreCase(tenantId, candidate)) {
            next++;
            candidate = String.format(Locale.ROOT, "%s%04d", AUTO_SKU_PREFIX, next);
        }
        return candidate;
    }

    private void assertBarcodeUnique(UUID tenantId, String barcode, UUID excludeItemId) {
        boolean itemCollision = excludeItemId == null
            ? inventoryItemRepository.existsByTenantIdAndBarcodeIgnoreCaseAndDeletedAtIsNull(tenantId, barcode)
            : inventoryItemRepository.existsByTenantIdAndBarcodeIgnoreCaseAndDeletedAtIsNullAndIdNot(tenantId, barcode, excludeItemId);
        if (itemCollision) {
            throw new ResourceConflictException("Ya existe un artículo de inventario con el código de barras '" + barcode + "'");
        }
        InventoryItemPackagingRepository packRepo = packagingRepositoryProvider != null
            ? packagingRepositoryProvider.getIfAvailable()
            : null;
        if (packRepo != null && packRepo.existsByTenantIdAndBarcodeIgnoreCaseAndIsActiveTrue(tenantId, barcode)) {
            throw new ResourceConflictException("El código de barras '" + barcode + "' ya pertenece a una presentación activa");
        }
    }

    private void validateCategoryOwnership(UUID tenantId, UUID categoryId) {
        InventoryCategoryRepository catRepo = categoryRepositoryProvider != null
            ? categoryRepositoryProvider.getIfAvailable()
            : null;
        if (catRepo == null) {
            return;
        }
        catRepo.findByIdAndTenantId(categoryId, tenantId)
            .filter(c -> !c.isDeleted())
            .orElseThrow(() -> new EntityNotFoundException("Categoría de inventario", categoryId));
    }

    private InventoryCategoryPathHelper.EffectiveCategoryPolicy resolveCategoryPolicy(UUID tenantId, UUID categoryId) {
        if (categoryId == null) {
            return null;
        }
        InventoryCategoryService catService = categoryServiceProvider != null
            ? categoryServiceProvider.getIfAvailable()
            : null;
        if (catService != null) {
            return catService.resolveEffectivePolicy(tenantId, categoryId);
        }
        validateCategoryOwnership(tenantId, categoryId);
        return null;
    }

    private InventoryItemNature resolveNature(
        InventoryItemNature explicitNature,
        InventoryItemType explicitType,
        InventoryCategoryPathHelper.EffectiveCategoryPolicy policy,
        UUID categoryId
    ) {
        if (explicitNature != null) {
            return explicitNature;
        }
        if (explicitType == InventoryItemType.FINISHED_GOOD) {
            return InventoryItemNature.MERCHANDISE;
        }
        if (categoryId != null && policy != null && policy.itemNature() != null) {
            return policy.itemNature();
        }
        return InventoryItemNature.RAW_MATERIAL;
    }

    private InventoryItemType resolveItemType(InventoryItemType explicitType, InventoryItemNature nature) {
        if (explicitType != null) {
            return explicitType;
        }
        return nature == InventoryItemNature.MERCHANDISE
            ? InventoryItemType.FINISHED_GOOD
            : InventoryItemType.RAW;
    }

    private RotationPolicy resolveRotationPolicy(
        boolean trackLots,
        boolean trackExpiration,
        RotationPolicy requestedPolicy
    ) {
        if (!trackLots) {
            return RotationPolicy.NONE;
        }
        if (requestedPolicy != null && requestedPolicy != RotationPolicy.NONE) {
            return requestedPolicy;
        }
        return trackExpiration ? RotationPolicy.FEFO : RotationPolicy.FIFO;
    }

    private Integer validateNonNegative(Integer days) {
        if (days != null && days < 0) {
            throw new ValidationException("Los días de alerta de vencimiento no pueden ser negativos");
        }
        return days;
    }

    private LocalDate resolveBranchToday(UUID branchId) {
        BranchPublicApi branchApi = branchPublicApiProvider != null ? branchPublicApiProvider.getIfAvailable() : null;
        String tz = DEFAULT_TIMEZONE;
        if (branchApi != null && branchId != null) {
            try {
                String resolved = branchApi.getBranchTimezone(branchId);
                if (resolved != null && !resolved.isBlank()) {
                    tz = resolved;
                }
            } catch (Exception ignored) {
                tz = DEFAULT_TIMEZONE;
            }
        }
        return LocalDate.now(ZoneId.of(tz));
    }

    private void validateBranchOwnershipIfPresent(UUID tenantId, UUID branchId) {
        if (branchId == null) {
            return;
        }
        BranchPublicApi branchApi = branchPublicApiProvider != null ? branchPublicApiProvider.getIfAvailable() : null;
        if (branchApi == null) {
            return;
        }
        Optional<BranchDto> branchOpt = branchApi.findBranchById(branchId);
        if (branchOpt.isPresent() && !tenantId.equals(branchOpt.get().tenantId())) {
            throw new EntityNotFoundException("Sucursal", branchId);
        }
    }

    private Map<UUID, String> loadCategoryNames(UUID tenantId) {
        InventoryCategoryRepository catRepo = categoryRepositoryProvider != null
            ? categoryRepositoryProvider.getIfAvailable()
            : null;
        if (catRepo == null) {
            return Map.of();
        }
        return catRepo.findByTenantIdAndDeletedAtIsNullOrderBySortOrderAscNameAsc(tenantId).stream()
            .collect(Collectors.toMap(InventoryCategory::getId, InventoryCategory::getName, (a, b) -> a));
    }

    private String normalizeCode(String raw) {
        return truncate(raw.trim(), 50);
    }

    private String trimToNull(String raw, int maxLen) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return truncate(raw.trim(), maxLen);
    }

    private String truncate(String value, int maxLen) {
        return value.length() > maxLen ? value.substring(0, maxLen) : value;
    }

    private BigDecimal scaleCost(BigDecimal value) {
        return value != null ? value.setScale(4, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    private BigDecimal scaleStock(BigDecimal value) {
        return value != null ? value.setScale(4, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

    InventoryItemDto toDto(InventoryItem item) {
        String categoryName = null;
        if (item.getCategoryId() != null && categoryRepositoryProvider != null) {
            InventoryCategoryRepository catRepo = categoryRepositoryProvider.getIfAvailable();
            if (catRepo != null) {
                categoryName = catRepo.findByIdAndTenantId(item.getCategoryId(), item.getTenantId())
                    .map(InventoryCategory::getName)
                    .orElse(null);
            }
        }
        return toDtoWithCategoryName(item, categoryName);
    }

    private InventoryItemDto toDto(InventoryItem item, Map<UUID, String> categoryNames) {
        String categoryName = item.getCategoryId() != null ? categoryNames.get(item.getCategoryId()) : null;
        return toDtoWithCategoryName(item, categoryName);
    }

    private InventoryItemDto toDtoWithCategoryName(InventoryItem item, String categoryName) {
        return new InventoryItemDto(
            item.getId(),
            item.getTenantId(),
            item.getBranchId(),
            item.getCategoryId(),
            categoryName,
            item.getCode(),
            item.getBarcode(),
            item.getName(),
            item.getUnit(),
            item.getItemType(),
            item.getItemNature() != null ? item.getItemNature() : InventoryItemNature.RAW_MATERIAL,
            item.isTrackLots(),
            item.isTrackExpiration(),
            item.getRotationPolicy() != null ? item.getRotationPolicy() : RotationPolicy.NONE,
            item.getExpiryAlertDays(),
            item.getBaseUnitCost(),
            item.getCurrentStock(),
            item.getMinStock(),
            item.isActive(),
            item.getCreatedAt(),
            item.getUpdatedAt()
        );
    }

    private InventoryItemRef toRef(InventoryItem item) {
        return new InventoryItemRef(
            item.getId(),
            item.getCode(),
            item.getName(),
            item.getUnit(),
            item.getBaseUnitCost()
        );
    }
}
