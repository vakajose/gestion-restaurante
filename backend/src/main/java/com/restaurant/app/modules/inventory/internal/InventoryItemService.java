package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.common.exception.ResourceConflictException;
import com.restaurant.app.core.common.exception.ValidationException;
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
import com.restaurant.app.modules.inventory.api.InventoryItemType;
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
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional
class InventoryItemService implements InventoryBridgePort {

    private static final String AUTO_SKU_PREFIX = "INV-";

    private final InventoryItemRepository inventoryItemRepository;
    private final BranchStockRepository branchStockRepository;
    private final ObjectProvider<BranchPublicApi> branchPublicApiProvider;
    private final ObjectProvider<ApplicationEventPublisher> eventPublisherProvider;
    private final ObjectProvider<KardexMovementRepository> kardexMovementRepositoryProvider;
    private final ObjectProvider<CatalogBridgePort> catalogBridgePortProvider;

    InventoryItemService(
        InventoryItemRepository inventoryItemRepository,
        BranchStockRepository branchStockRepository,
        ObjectProvider<BranchPublicApi> branchPublicApiProvider
    ) {
        this(inventoryItemRepository, branchStockRepository, branchPublicApiProvider, null, null, null);
    }

    InventoryItemService(
        InventoryItemRepository inventoryItemRepository,
        BranchStockRepository branchStockRepository,
        ObjectProvider<BranchPublicApi> branchPublicApiProvider,
        ObjectProvider<ApplicationEventPublisher> eventPublisherProvider
    ) {
        this(inventoryItemRepository, branchStockRepository, branchPublicApiProvider, eventPublisherProvider, null, null);
    }

    @Autowired
    InventoryItemService(
        InventoryItemRepository inventoryItemRepository,
        BranchStockRepository branchStockRepository,
        ObjectProvider<BranchPublicApi> branchPublicApiProvider,
        ObjectProvider<ApplicationEventPublisher> eventPublisherProvider,
        ObjectProvider<KardexMovementRepository> kardexMovementRepositoryProvider,
        ObjectProvider<CatalogBridgePort> catalogBridgePortProvider
    ) {
        this.inventoryItemRepository = inventoryItemRepository;
        this.branchStockRepository = branchStockRepository;
        this.branchPublicApiProvider = branchPublicApiProvider;
        this.eventPublisherProvider = eventPublisherProvider;
        this.kardexMovementRepositoryProvider = kardexMovementRepositoryProvider;
        this.catalogBridgePortProvider = catalogBridgePortProvider;
    }

    @Transactional(readOnly = true)
    public List<InventoryItemDto> searchItems(
        UUID tenantId,
        UUID branchId,
        String search,
        InventoryItemType itemType,
        Boolean activeOnly
    ) {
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
                    cb.like(cb.lower(root.get("name")), pattern)
                ));
            }

            return cb.and(predicates.toArray(Predicate[]::new));
        };

        return inventoryItemRepository.findAll(spec, Sort.by(Sort.Direction.ASC, "name"))
            .stream()
            .map(this::toDto)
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
        validateBranchOwnershipIfPresent(tenantId, request.branchId());

        String code = (request.code() != null && !request.code().isBlank())
            ? normalizeCode(request.code())
            : generateNextSkuCode(tenantId);

        if (inventoryItemRepository.existsByTenantIdAndCodeIgnoreCase(tenantId, code)) {
            throw new ResourceConflictException("Ya existe un ítem de inventario con el código '" + code + "'");
        }

        InventoryItem item = new InventoryItem(
            tenantId,
            request.branchId(),
            code,
            truncate(request.name().trim(), 150),
            truncate(request.unit().trim(), 30),
            request.itemType() != null ? request.itemType() : InventoryItemType.RAW,
            scaleCost(request.baseUnitCost()),
            scaleStock(request.currentStock()),
            scaleStock(request.minStock()),
            request.isActive() != null ? request.isActive() : true
        );

        InventoryItem saved = inventoryItemRepository.save(item);
        handleCatalogBridgeTarget(tenantId, request, saved);
        ApplicationEventPublisher publisher = eventPublisherProvider != null ? eventPublisherProvider.getIfAvailable() : null;
        if (publisher != null) {
            publisher.publishEvent(new InventoryCostChangedEvent(tenantId, saved.getBranchId()));
        }
        return toDto(saved);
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
                com.restaurant.app.modules.inventory.internal.KardexMovement movement =
                    new com.restaurant.app.modules.inventory.internal.KardexMovement(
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
                        java.time.Instant.now(),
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

        InventoryItem item = inventoryItemRepository.findByIdAndTenantId(id, tenantId)
            .filter(i -> !i.isDeleted())
            .orElseThrow(() -> new EntityNotFoundException("Ítem de inventario", id));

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

        item.setName(truncate(request.name().trim(), 150));
        item.setUnit(truncate(request.unit().trim(), 30));

        if (request.itemType() != null) {
            item.setItemType(request.itemType());
        }
        if (request.baseUnitCost() != null) {
            item.setBaseUnitCost(scaleCost(request.baseUnitCost()));
        }
        if (request.currentStock() != null) {
            item.setCurrentStock(scaleStock(request.currentStock()));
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

        // 1. Si el ingrediente legado ya esta vinculado en algun branch_stock, recuperar el item existente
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

        // 2. Resolver codigo SKU unico (si sugerido esta vacio o repetido, generar INV-XXXX)
        String resolvedCode;
        if (cmd.suggestedCode() != null && !cmd.suggestedCode().isBlank()) {
            String candidate = normalizeCode(cmd.suggestedCode());
            resolvedCode = inventoryItemRepository.existsByTenantIdAndCodeIgnoreCase(tenantId, candidate)
                ? generateNextSkuCode(tenantId)
                : candidate;
        } else {
            resolvedCode = generateNextSkuCode(tenantId);
        }

        // 3. Hidratar stock/costo desde branch_stock si el insumo ya tenia existencias previas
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
            null, // Compartido entre sucursales del tenant igual que ingredients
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
            item.isActive()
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

    private String normalizeCode(String raw) {
        return truncate(raw.trim(), 50);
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
        return new InventoryItemDto(
            item.getId(),
            item.getTenantId(),
            item.getBranchId(),
            item.getCode(),
            item.getName(),
            item.getUnit(),
            item.getItemType(),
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
