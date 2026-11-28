package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.core.inventory.api.CatalogBridgePort;
import com.restaurant.app.core.inventory.api.CatalogItemRef;
import com.restaurant.app.core.inventory.api.ConsumptionResolverPort;
import com.restaurant.app.core.inventory.api.InventoryCostChangedEvent;
import com.restaurant.app.modules.company.api.BranchDto;
import com.restaurant.app.modules.company.api.BranchPublicApi;
import com.restaurant.app.modules.inventory.api.BatchLoadItemRequest;
import com.restaurant.app.modules.inventory.api.CreateInventoryBatchLoadRequest;
import com.restaurant.app.modules.inventory.api.InventoryBatchLoadDto;
import com.restaurant.app.modules.inventory.api.InventoryBatchLoadItemDto;
import jakarta.persistence.criteria.Predicate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional
class InventoryBatchLoadService {

    private final InventoryItemRepository inventoryItemRepository;
    private final InventoryBatchLoadRepository batchLoadRepository;
    private final InventoryBatchLoadItemRepository batchLoadItemRepository;
    private final BranchStockRepository branchStockRepository;
    private final KardexMovementRepository kardexMovementRepository;
    private final ObjectProvider<ConsumptionResolverPort> consumptionResolverProvider;
    private final ObjectProvider<BranchPublicApi> branchPublicApiProvider;
    private final ObjectProvider<ApplicationEventPublisher> eventPublisherProvider;
    private final ObjectProvider<CatalogBridgePort> catalogBridgePortProvider;

    InventoryBatchLoadService(
        InventoryItemRepository inventoryItemRepository,
        InventoryBatchLoadRepository batchLoadRepository,
        InventoryBatchLoadItemRepository batchLoadItemRepository,
        BranchStockRepository branchStockRepository,
        KardexMovementRepository kardexMovementRepository,
        ObjectProvider<ConsumptionResolverPort> consumptionResolverProvider,
        ObjectProvider<BranchPublicApi> branchPublicApiProvider
    ) {
        this(
            inventoryItemRepository,
            batchLoadRepository,
            batchLoadItemRepository,
            branchStockRepository,
            kardexMovementRepository,
            consumptionResolverProvider,
            branchPublicApiProvider,
            null,
            null
        );
    }

    InventoryBatchLoadService(
        InventoryItemRepository inventoryItemRepository,
        InventoryBatchLoadRepository batchLoadRepository,
        InventoryBatchLoadItemRepository batchLoadItemRepository,
        BranchStockRepository branchStockRepository,
        KardexMovementRepository kardexMovementRepository,
        ObjectProvider<ConsumptionResolverPort> consumptionResolverProvider,
        ObjectProvider<BranchPublicApi> branchPublicApiProvider,
        ObjectProvider<ApplicationEventPublisher> eventPublisherProvider
    ) {
        this(
            inventoryItemRepository,
            batchLoadRepository,
            batchLoadItemRepository,
            branchStockRepository,
            kardexMovementRepository,
            consumptionResolverProvider,
            branchPublicApiProvider,
            eventPublisherProvider,
            null
        );
    }

    @Autowired
    InventoryBatchLoadService(
        InventoryItemRepository inventoryItemRepository,
        InventoryBatchLoadRepository batchLoadRepository,
        InventoryBatchLoadItemRepository batchLoadItemRepository,
        BranchStockRepository branchStockRepository,
        KardexMovementRepository kardexMovementRepository,
        ObjectProvider<ConsumptionResolverPort> consumptionResolverProvider,
        ObjectProvider<BranchPublicApi> branchPublicApiProvider,
        ObjectProvider<ApplicationEventPublisher> eventPublisherProvider,
        ObjectProvider<CatalogBridgePort> catalogBridgePortProvider
    ) {
        this.inventoryItemRepository = inventoryItemRepository;
        this.batchLoadRepository = batchLoadRepository;
        this.batchLoadItemRepository = batchLoadItemRepository;
        this.branchStockRepository = branchStockRepository;
        this.kardexMovementRepository = kardexMovementRepository;
        this.consumptionResolverProvider = consumptionResolverProvider;
        this.branchPublicApiProvider = branchPublicApiProvider;
        this.eventPublisherProvider = eventPublisherProvider;
        this.catalogBridgePortProvider = catalogBridgePortProvider;
    }

    public InventoryBatchLoadDto createBatchLoad(
        UUID tenantId,
        UUID branchId,
        UUID userId,
        CreateInventoryBatchLoadRequest request
    ) {
        if (tenantId == null) {
            throw new ValidationException("El contexto de empresa (tenant) es obligatorio");
        }
        if (branchId == null) {
            throw new ValidationException("Debe especificar una sucursal (branchId) para la carga en lote");
        }
        validateBranchOwnership(tenantId, branchId);

        if (request == null || request.items() == null || request.items().isEmpty()) {
            throw new ValidationException("La carga en lote debe incluir al menos un ítem");
        }
        if (request.documentType() == null || request.documentType().isBlank()) {
            throw new ValidationException("El tipo de documento es obligatorio");
        }

        InventoryBatchLoad header = new InventoryBatchLoad(
            tenantId,
            branchId,
            truncate(request.documentType().trim().toUpperCase(Locale.ROOT), 30),
            trimToNull(request.documentNumber(), 80),
            trimToNull(request.supplierName(), 150),
            request.notes() != null && !request.notes().isBlank() ? request.notes().trim() : null,
            BigDecimal.ZERO,
            request.items().size(),
            userId
        );
        InventoryBatchLoad savedHeader = batchLoadRepository.save(header);

        BigDecimal totalAmount = BigDecimal.ZERO;
        List<InventoryBatchLoadItem> savedItems = new ArrayList<>();

        for (BatchLoadItemRequest line : request.items()) {
            InventoryItem item = resolveAndValidateItem(tenantId, branchId, line);
            BigDecimal qty = line.quantity().setScale(4, RoundingMode.HALF_UP);
            if (qty.compareTo(BigDecimal.ZERO) <= 0) {
                throw new ValidationException("La cantidad para '" + item.getCode() + "' debe ser mayor a 0");
            }

            ResolvedLineCosts costs = resolveCosts(item.getCode(), qty, line.totalCost(), line.unitCost());

            BigDecimal prevStock = item.getCurrentStock() != null ? item.getCurrentStock() : BigDecimal.ZERO;
            BigDecimal prevCost = item.getBaseUnitCost() != null ? item.getBaseUnitCost() : BigDecimal.ZERO;
            BigDecimal newStock = prevStock.add(qty).setScale(4, RoundingMode.HALF_UP);

            BigDecimal newBaseUnitCost;
            if (prevStock.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal previousValue = prevStock.multiply(prevCost);
                newBaseUnitCost = previousValue.add(costs.exactLineValue())
                    .divide(newStock, 4, RoundingMode.HALF_UP);
            } else {
                newBaseUnitCost = costs.unitCost();
            }

            item.setCurrentStock(newStock);
            item.setBaseUnitCost(newBaseUnitCost);
            inventoryItemRepository.save(item);

            String catalogTarget = line.catalogTarget() != null
                ? line.catalogTarget().trim().toUpperCase(Locale.ROOT)
                : "INVENTORY_ONLY";
            CatalogBridgePort catalogBridge = catalogBridgePortProvider != null
                ? catalogBridgePortProvider.getIfAvailable()
                : null;
            if (catalogBridge != null && "RAW_MATERIAL".equals(catalogTarget)) {
                catalogBridge.createOrLinkRawMaterialFromInventory(
                    tenantId,
                    item.getId(),
                    item.getName(),
                    item.getUnit(),
                    item.getMinStock()
                );
            }

            UUID linkedIngredientId = syncBranchStockIfLinked(
                tenantId,
                branchId,
                item,
                qty,
                costs.unitCost(),
                costs.exactLineValue()
            );

            UUID directDishId = null;
            if (catalogBridge != null && "DIRECT_SELLABLE".equals(catalogTarget)) {
                directDishId = catalogBridge.createDirectSellableFromInventory(
                    tenantId,
                    branchId,
                    item.getId(),
                    item.getCode(),
                    item.getName(),
                    line.catalogCategoryId(),
                    line.catalogSalePrice()
                ).orElse(null);
                if (directDishId != null) {
                    syncDirectSellableBranchStock(
                        tenantId,
                        branchId,
                        directDishId,
                        item.getId(),
                        qty,
                        costs.unitCost(),
                        costs.exactLineValue()
                    );
                }
            }

            KardexMovement movement = new KardexMovement(
                tenantId,
                branchId,
                linkedIngredientId,
                directDishId,
                "PURCHASE_IN",
                qty,
                costs.unitCost(),
                costs.totalCost(),
                newStock,
                savedHeader.getId(),
                Instant.now(),
                userId
            );
            movement.setInventoryItemId(item.getId());
            KardexMovement savedMovement = kardexMovementRepository.save(movement);

            InventoryBatchLoadItem batchItem = new InventoryBatchLoadItem(
                savedHeader.getId(),
                item.getId(),
                item.getCode(),
                item.getName(),
                qty,
                costs.totalCost(),
                costs.unitCost(),
                savedMovement.getId()
            );
            savedItems.add(batchLoadItemRepository.save(batchItem));
            totalAmount = totalAmount.add(costs.totalCost());
        }

        savedHeader.setTotalAmount(totalAmount.setScale(2, RoundingMode.HALF_UP));
        savedHeader = batchLoadRepository.save(savedHeader);

        ApplicationEventPublisher publisher = eventPublisherProvider != null ? eventPublisherProvider.getIfAvailable() : null;
        if (publisher != null) {
            publisher.publishEvent(new InventoryCostChangedEvent(tenantId, branchId));
        }

        return toDto(savedHeader, savedItems);
    }

    @Transactional(readOnly = true)
    public Page<InventoryBatchLoadDto> getBatchLoads(
        UUID tenantId,
        UUID branchId,
        String documentType,
        String search,
        int page,
        int size
    ) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));
        Pageable pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));

        Specification<InventoryBatchLoad> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("tenantId"), tenantId));
            if (branchId != null) {
                predicates.add(cb.equal(root.get("branchId"), branchId));
            }
            if (documentType != null && !documentType.isBlank()) {
                predicates.add(cb.equal(cb.upper(root.get("documentType")), documentType.trim().toUpperCase(Locale.ROOT)));
            }
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                    cb.like(cb.lower(cb.coalesce(root.get("documentNumber"), "")), pattern),
                    cb.like(cb.lower(cb.coalesce(root.get("supplierName"), "")), pattern)
                ));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };

        Page<InventoryBatchLoad> pageResult = batchLoadRepository.findAll(spec, pageable);
        List<UUID> batchIds = pageResult.getContent().stream().map(InventoryBatchLoad::getId).toList();

        Map<UUID, List<InventoryBatchLoadItem>> itemsByBatchId = batchIds.isEmpty()
            ? Map.of()
            : batchLoadItemRepository.findByBatchLoadIdIn(batchIds)
                .stream()
                .collect(Collectors.groupingBy(InventoryBatchLoadItem::getBatchLoadId));

        return pageResult.map(header -> toDto(header, itemsByBatchId.getOrDefault(header.getId(), List.of())));
    }

    @Transactional(readOnly = true)
    public InventoryBatchLoadDto getBatchLoadById(UUID tenantId, UUID id) {
        InventoryBatchLoad header = batchLoadRepository.findByIdAndTenantId(id, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Carga en lote", id));
        List<InventoryBatchLoadItem> items = batchLoadItemRepository.findByBatchLoadIdOrderByItemCodeAsc(id);
        return toDto(header, items);
    }

    private InventoryItem resolveAndValidateItem(UUID tenantId, UUID branchId, BatchLoadItemRequest line) {
        if (line == null) {
            throw new ValidationException("Línea de carga en lote inválida");
        }
        InventoryItem item;
        if (line.inventoryItemId() != null) {
            item = inventoryItemRepository.findByIdAndTenantId(line.inventoryItemId(), tenantId)
                .orElseThrow(() -> new EntityNotFoundException("Ítem de inventario", line.inventoryItemId()));
        } else if (line.itemCode() != null && !line.itemCode().isBlank()) {
            String code = line.itemCode().trim();
            item = inventoryItemRepository.findByTenantIdAndCodeIgnoreCase(tenantId, code)
                .orElseThrow(() -> new EntityNotFoundException("Ítem de inventario", "código", code));
        } else {
            throw new ValidationException("Cada línea debe especificar itemCode o inventoryItemId");
        }

        if (item.getBranchId() != null && !item.getBranchId().equals(branchId)) {
            throw new EntityNotFoundException(
                "Ítem de inventario '" + item.getCode() + "' no pertenece a la sucursal seleccionada"
            );
        }
        if (!item.isActive()) {
            throw new BusinessRuleException("El ítem de inventario '" + item.getCode() + "' está inactivo");
        }
        return item;
    }

    private ResolvedLineCosts resolveCosts(
        String itemCode,
        BigDecimal qty,
        BigDecimal rawTotalCost,
        BigDecimal rawUnitCost
    ) {
        if (rawTotalCost == null && rawUnitCost == null) {
            throw new ValidationException("La línea para '" + itemCode + "' debe indicar totalCost o unitCost");
        }
        if (rawTotalCost != null && rawTotalCost.compareTo(BigDecimal.ZERO) < 0) {
            throw new ValidationException("El costo total para '" + itemCode + "' no puede ser negativo");
        }
        if (rawUnitCost != null && rawUnitCost.compareTo(BigDecimal.ZERO) < 0) {
            throw new ValidationException("El costo unitario para '" + itemCode + "' no puede ser negativo");
        }

        if (rawTotalCost != null && (rawUnitCost == null
            || (rawUnitCost.compareTo(BigDecimal.ZERO) == 0 && rawTotalCost.compareTo(BigDecimal.ZERO) > 0))) {
            BigDecimal total = rawTotalCost.setScale(2, RoundingMode.HALF_UP);
            BigDecimal unit = rawTotalCost.divide(qty, 4, RoundingMode.HALF_UP);
            return new ResolvedLineCosts(unit, total, rawTotalCost);
        }

        if (rawUnitCost != null && (rawTotalCost == null
            || (rawTotalCost.compareTo(BigDecimal.ZERO) == 0 && rawUnitCost.compareTo(BigDecimal.ZERO) > 0))) {
            BigDecimal unit = rawUnitCost.setScale(4, RoundingMode.HALF_UP);
            BigDecimal exactLineValue = unit.multiply(qty);
            BigDecimal total = exactLineValue.setScale(2, RoundingMode.HALF_UP);
            return new ResolvedLineCosts(unit, total, exactLineValue);
        }

        BigDecimal total = rawTotalCost.setScale(2, RoundingMode.HALF_UP);
        BigDecimal unit = rawUnitCost.setScale(4, RoundingMode.HALF_UP);
        return new ResolvedLineCosts(unit, total, rawTotalCost);
    }

    private UUID syncBranchStockIfLinked(
        UUID tenantId,
        UUID branchId,
        InventoryItem item,
        BigDecimal qty,
        BigDecimal resolvedUnitCost,
        BigDecimal exactLineValue
    ) {
        ConsumptionResolverPort resolver = consumptionResolverProvider != null
            ? consumptionResolverProvider.getIfAvailable()
            : null;
        Optional<CatalogItemRef> linkedIngOpt = resolver != null
            ? resolver.findCatalogItemByInventoryItemId(tenantId, item.getId())
            : Optional.empty();
        UUID linkedIngredientId = linkedIngOpt.map(CatalogItemRef::ingredientId).orElse(null);

        Optional<BranchStock> stockOpt = branchStockRepository
            .findByTenantIdAndBranchIdAndInventoryItemId(tenantId, branchId, item.getId());

        if (stockOpt.isEmpty() && linkedIngredientId != null) {
            stockOpt = branchStockRepository
                .findByTenantIdAndBranchIdAndIngredientId(tenantId, branchId, linkedIngredientId);
        }

        if (stockOpt.isPresent()) {
            BranchStock stock = stockOpt.get();
            if (stock.getInventoryItemId() == null) {
                stock.setInventoryItemId(item.getId());
            }
            if (linkedIngredientId == null && stock.getIngredientId() != null) {
                linkedIngredientId = stock.getIngredientId();
            }

            BigDecimal prevQty = stock.getCurrentQuantity() != null ? stock.getCurrentQuantity() : BigDecimal.ZERO;
            BigDecimal prevCost = stock.getAverageUnitCost() != null ? stock.getAverageUnitCost() : BigDecimal.ZERO;
            BigDecimal newQty = prevQty.add(qty).setScale(4, RoundingMode.HALF_UP);

            BigDecimal newAvgCost = prevQty.compareTo(BigDecimal.ZERO) > 0
                ? prevQty.multiply(prevCost).add(exactLineValue).divide(newQty, 4, RoundingMode.HALF_UP)
                : resolvedUnitCost;

            stock.setCurrentQuantity(newQty);
            stock.setAverageUnitCost(newAvgCost);
            branchStockRepository.save(stock);
        } else if (linkedIngredientId != null) {
            BranchStock created = new BranchStock(tenantId, branchId, linkedIngredientId, null, qty, resolvedUnitCost);
            created.setInventoryItemId(item.getId());
            branchStockRepository.save(created);
        }

        return linkedIngredientId;
    }

    private void syncDirectSellableBranchStock(
        UUID tenantId,
        UUID branchId,
        UUID dishId,
        UUID inventoryItemId,
        BigDecimal qty,
        BigDecimal resolvedUnitCost,
        BigDecimal exactLineValue
    ) {
        Optional<BranchStock> stockOpt = branchStockRepository
            .findByTenantIdAndBranchIdAndDishId(tenantId, branchId, dishId);
        if (stockOpt.isPresent()) {
            BranchStock stock = stockOpt.get();
            stock.setInventoryItemId(inventoryItemId);
            BigDecimal prevQty = stock.getCurrentQuantity() != null ? stock.getCurrentQuantity() : BigDecimal.ZERO;
            BigDecimal prevCost = stock.getAverageUnitCost() != null ? stock.getAverageUnitCost() : BigDecimal.ZERO;
            BigDecimal newQty = prevQty.add(qty).setScale(4, RoundingMode.HALF_UP);
            BigDecimal newAvgCost = prevQty.compareTo(BigDecimal.ZERO) > 0
                ? prevQty.multiply(prevCost).add(exactLineValue).divide(newQty, 4, RoundingMode.HALF_UP)
                : resolvedUnitCost;
            stock.setCurrentQuantity(newQty);
            stock.setAverageUnitCost(newAvgCost);
            branchStockRepository.save(stock);
        } else {
            BranchStock created = new BranchStock(tenantId, branchId, null, dishId, qty, resolvedUnitCost);
            created.setInventoryItemId(inventoryItemId);
            branchStockRepository.save(created);
        }
    }

    private void validateBranchOwnership(UUID tenantId, UUID branchId) {
        BranchPublicApi branchApi = branchPublicApiProvider != null ? branchPublicApiProvider.getIfAvailable() : null;
        if (branchApi == null) {
            return;
        }
        Optional<BranchDto> branchOpt = branchApi.findBranchById(branchId);
        if (branchOpt.isPresent() && !tenantId.equals(branchOpt.get().tenantId())) {
            throw new EntityNotFoundException("Sucursal", branchId);
        }
    }

    private String truncate(String value, int maxLen) {
        return value.length() > maxLen ? value.substring(0, maxLen) : value;
    }

    private String trimToNull(String value, int maxLen) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        return truncate(trimmed, maxLen);
    }

    private InventoryBatchLoadDto toDto(InventoryBatchLoad header, List<InventoryBatchLoadItem> items) {
        List<InventoryBatchLoadItemDto> itemDtos = items.stream()
            .map(i -> new InventoryBatchLoadItemDto(
                i.getId(),
                i.getInventoryItemId(),
                i.getItemCode(),
                i.getItemName(),
                i.getQuantity(),
                i.getTotalCost(),
                i.getUnitCost(),
                i.getKardexMovementId()
            ))
            .toList();

        return new InventoryBatchLoadDto(
            header.getId(),
            header.getTenantId(),
            header.getBranchId(),
            header.getDocumentType(),
            header.getDocumentNumber(),
            header.getSupplierName(),
            header.getNotes(),
            header.getTotalAmount(),
            header.getItemCount(),
            header.getLoadedBy(),
            header.getCreatedAt(),
            itemDtos
        );
    }

    private record ResolvedLineCosts(
        BigDecimal unitCost,
        BigDecimal totalCost,
        BigDecimal exactLineValue
    ) {
    }
}
