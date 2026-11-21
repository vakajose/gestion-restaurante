package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.common.exception.InsufficientStockException;
import com.restaurant.app.core.common.exception.ResourceConflictException;
import com.restaurant.app.core.config.api.TenantConfigService;
import com.restaurant.app.core.inventory.api.CatalogConsumptionPolicy;
import com.restaurant.app.core.inventory.api.CatalogItemRef;
import com.restaurant.app.core.inventory.api.ConsumptionLine;
import com.restaurant.app.core.inventory.api.ConsumptionResolverPort;
import com.restaurant.app.core.inventory.api.SellableConsumptionSpec;
import com.restaurant.app.modules.configuration.api.ConfigurationPublicApi;
import com.restaurant.app.modules.configuration.api.SystemParameter;
import com.restaurant.app.modules.inventory.api.InitialStockRequest;
import com.restaurant.app.modules.inventory.api.InventoryPublicApi;
import com.restaurant.app.modules.inventory.api.KardexMovementDto;
import com.restaurant.app.modules.inventory.api.StockAdjustmentRequest;
import com.restaurant.app.modules.inventory.api.StockBalanceDto;
import com.restaurant.app.modules.inventory.api.TenantInventoryMetricsDto;
import com.restaurant.app.modules.pos.api.ModifierItemSummary;
import com.restaurant.app.modules.pos.api.OrderItemSummary;
import com.restaurant.app.modules.pos.api.OrderPaidEvent;
import com.restaurant.app.modules.pos.api.OrderCancelledEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional
class KardexService implements InventoryPublicApi {

    private static final Logger log = LoggerFactory.getLogger(KardexService.class);

    private final BranchStockRepository branchStockRepository;
    private final KardexMovementRepository kardexMovementRepository;
    private final ObjectProvider<ConsumptionResolverPort> consumptionResolverProvider;
    private final TenantConfigService tenantConfigService;
    private final ManualIsolatedStrategy manualIsolatedStrategy;
    private final AutomaticPermissiveStrategy automaticPermissiveStrategy;
    private final AutomaticStrictStrategy automaticStrictStrategy;
    private final InventoryStrategyFactory inventoryStrategyFactory;
    private final ConfigurationPublicApi configurationPublicApi;
    private final PreparedDishBufferRepository preparedDishBufferRepository;
    private final ObjectProvider<InventoryItemRepository> inventoryItemRepositoryProvider;

    @Autowired
    KardexService(
        BranchStockRepository branchStockRepository,
        KardexMovementRepository kardexMovementRepository,
        ObjectProvider<ConsumptionResolverPort> consumptionResolverProvider,
        TenantConfigService tenantConfigService,
        ManualIsolatedStrategy manualIsolatedStrategy,
        AutomaticPermissiveStrategy automaticPermissiveStrategy,
        AutomaticStrictStrategy automaticStrictStrategy,
        InventoryStrategyFactory inventoryStrategyFactory,
        ConfigurationPublicApi configurationPublicApi,
        PreparedDishBufferRepository preparedDishBufferRepository,
        ObjectProvider<InventoryItemRepository> inventoryItemRepositoryProvider
    ) {
        this.branchStockRepository = branchStockRepository;
        this.kardexMovementRepository = kardexMovementRepository;
        this.consumptionResolverProvider = consumptionResolverProvider;
        this.tenantConfigService = tenantConfigService;
        this.manualIsolatedStrategy = manualIsolatedStrategy;
        this.automaticPermissiveStrategy = automaticPermissiveStrategy;
        this.automaticStrictStrategy = automaticStrictStrategy;
        this.inventoryStrategyFactory = inventoryStrategyFactory;
        this.configurationPublicApi = configurationPublicApi;
        this.preparedDishBufferRepository = preparedDishBufferRepository;
        this.inventoryItemRepositoryProvider = inventoryItemRepositoryProvider;
    }

    public void processOrderDeduction(OrderPaidEvent event) {
        if (event == null || event.items() == null || event.items().isEmpty()) {
            return;
        }

        UUID tenantId = event.tenantId();
        UUID branchId = event.branchId();

        // Si el tenant tiene configurado MANUAL_ISOLATED, omitir deducción automática de almacén
        String modeStr = tenantConfigService.getString(tenantId, "INVENTORY_DEDUCTION_MODE", "AUTOMATIC_PERMISSIVE");
        if ("MANUAL_ISOLATED".equalsIgnoreCase(modeStr)) {
            log.info("Deducción de inventario omitida para ticket {} debido a modo MANUAL_ISOLATED", event.ticketNumber());
            return;
        }

        boolean globalAllowNegative = "AUTOMATIC_PERMISSIVE".equalsIgnoreCase(modeStr);
        try {
            if (configurationPublicApi != null) {
                globalAllowNegative = configurationPublicApi.getBoolean(
                    SystemParameter.INVENTORY_ALLOW_NEGATIVE_STOCK,
                    branchId,
                    tenantId
                );
            }
        } catch (Exception ignored) {
            // Se mantiene el default derivado de modeStr
        }

        ConsumptionResolverPort resolver = getConsumptionResolver();
        log.info("Procesando deducción polimórfica para ticket {} ({} ítems)...", event.ticketNumber(), event.items().size());
        for (OrderItemSummary orderItem : event.items()) {
            Optional<SellableConsumptionSpec> specOpt = (resolver != null && orderItem.dishId() != null)
                ? resolver.resolveSellableConsumption(tenantId, orderItem.dishId())
                : Optional.empty();
            CatalogConsumptionPolicy policy = specOpt.map(SellableConsumptionSpec::policy)
                .orElse(CatalogConsumptionPolicy.BOM_RECIPE);

            boolean allowNegative = specOpt.flatMap(s -> Optional.ofNullable(s.allowNegativeStockOverride()))
                .orElse(globalAllowNegative);

            InventoryDeductionStrategy deductionStrategy = inventoryStrategyFactory.getStrategy(policy);
            deductionStrategy.deduct(tenantId, branchId, event.orderId(), orderItem, allowNegative);

            // Deducción atómica de modificadores / extras con insumo asociado (SALE_CONSUMPTION)
            if (orderItem.modifiers() != null && !orderItem.modifiers().isEmpty()) {
                BigDecimal orderQty = BigDecimal.valueOf(orderItem.quantity());
                for (ModifierItemSummary mod : orderItem.modifiers()) {
                    if (mod.ingredientId() != null && mod.quantityConsumed() != null && mod.quantityConsumed().compareTo(BigDecimal.ZERO) > 0) {
                        BigDecimal neededQty = mod.quantityConsumed().multiply(orderQty);
                        deductModifierStock(tenantId, branchId, event.orderId(), mod.ingredientId(), mod.name(), neededQty, allowNegative);
                    }
                }
            }
        }
    }

    private void deductModifierStock(
        UUID tenantId,
        UUID branchId,
        UUID orderId,
        UUID ingredientId,
        String modifierName,
        BigDecimal neededQty,
        boolean allowNegative
    ) {
        BranchStock stock = branchStockRepository.findByTenantIdAndBranchIdAndIngredientId(tenantId, branchId, ingredientId)
            .orElse(null);

        BigDecimal currentQty = stock != null ? stock.getCurrentQuantity() : BigDecimal.ZERO;

        if (currentQty.compareTo(neededQty) < 0) {
            if (!allowNegative) {
                throw new InsufficientStockException(
                    "Stock insuficiente para el extra '" + modifierName +
                    "'. Requerido: " + neededQty + ", disponible: " + currentQty
                );
            }
            log.warn("STOCK_DEFICIT_WARNING: Insumo de modificador '{}' ({}) con déficit post-venta. Saldo previo: {}, requerido: {}",
                modifierName, ingredientId, currentQty, neededQty);
        }

        BigDecimal unitCost = stock != null ? stock.getAverageUnitCost() : BigDecimal.ZERO;
        BigDecimal newQuantity = currentQty.subtract(neededQty);

        if (stock != null) {
            stock.setCurrentQuantity(newQuantity);
            branchStockRepository.save(stock);
        } else {
            stock = new BranchStock(tenantId, branchId, ingredientId, null, newQuantity, unitCost);
            ensureLinkedInventoryItemId(stock, ingredientId);
            branchStockRepository.save(stock);
        }

        BigDecimal totalCost = unitCost.multiply(neededQty).setScale(2, RoundingMode.HALF_UP);
        KardexMovement movement = new KardexMovement(
            tenantId,
            branchId,
            ingredientId,
            null,
            "SALE_CONSUMPTION",
            neededQty,
            unitCost,
            totalCost,
            newQuantity,
            orderId,
            Instant.now(),
            null
        );
        movement.setInventoryItemId(stock.getInventoryItemId());
        kardexMovementRepository.save(movement);
        syncInventoryItemDelta(tenantId, stock.getInventoryItemId(), neededQty.negate(), null);
    }

    public void processOrderCancellation(OrderCancelledEvent event) {
        if (event == null || event.items() == null || event.items().isEmpty()) {
            return;
        }

        UUID tenantId = event.tenantId();
        UUID branchId = event.branchId();
        UUID orderId = event.orderId();
        boolean wasPrepared = event.wasPrepared();
        String wastePolicy = event.wastePolicyApplied() != null ? event.wastePolicyApplied() : "ALLOW_AUTO_BUFFER_REUSE";
        String cancellationPolicy = event.cancellationPolicy() != null && !event.cancellationPolicy().isBlank()
            ? event.cancellationPolicy().trim().toUpperCase(java.util.Locale.ROOT)
            : "KITCHEN_PREP_CHECK";
        String stockDisposition = event.stockDisposition() != null && !event.stockDisposition().isBlank()
            ? event.stockDisposition().trim().toUpperCase(java.util.Locale.ROOT)
            : (wasPrepared ? "WASTE" : "RESTOCK");

        log.info("Procesando cancelación de ticket {} en Kardex (policy={}, disposition={}, wasPrepared={}, wastePolicy={})...",
            event.ticketNumber(), cancellationPolicy, stockDisposition, wasPrepared, wastePolicy);

        ConsumptionResolverPort resolver = getConsumptionResolver();

        if ("NO_PHYSICAL_IMPACT".equals(cancellationPolicy)) {
            log.debug("Cancelación sin impacto físico de inventario para ticket {}.", event.ticketNumber());
            return;
        }

        if ("RESTOCK_OR_DAMAGE".equals(cancellationPolicy)) {
            boolean restock = "RESTOCK".equals(stockDisposition);
            processStockDispositionForItems(
                tenantId,
                branchId,
                orderId,
                event.items(),
                resolver,
                restock ? "RETURN_IN" : "WASTE_OUT",
                restock
            );
            return;
        }

        // Política por defecto (Restaurante): KITCHEN_PREP_CHECK
        if (!wasPrepared) {
            processStockDispositionForItems(
                tenantId,
                branchId,
                orderId,
                event.items(),
                resolver,
                "CANCELLATION_REVERSAL",
                true
            );
        } else if ("STRICT_WASTE".equalsIgnoreCase(wastePolicy)) {
            processStockDispositionForItems(
                tenantId,
                branchId,
                orderId,
                event.items(),
                resolver,
                "WASTE_ADJUSTMENT",
                false
            );
        } else {
            // Buffer de vitrina: Guardar en prepared_dish_buffer para despacho sin nuevo descuento
            for (OrderItemSummary orderItem : event.items()) {
                List<UUID> targetDishes = resolveTargetDishes(orderItem);
                for (UUID targetDishId : targetDishes) {
                    PreparedDishBuffer bufferItem = new PreparedDishBuffer(
                        tenantId,
                        branchId,
                        orderId,
                        targetDishId,
                        orderItem.quantity(),
                        Instant.now().plus(java.time.Duration.ofHours(8)),
                        false
                    );
                    preparedDishBufferRepository.save(bufferItem);
                }
            }
        }
    }

    private void processStockDispositionForItems(
        UUID tenantId,
        UUID branchId,
        UUID orderId,
        List<OrderItemSummary> items,
        ConsumptionResolverPort resolver,
        String movementType,
        boolean addBackToStock
    ) {
        for (OrderItemSummary orderItem : items) {
            Optional<SellableConsumptionSpec> specOpt = (resolver != null && orderItem.dishId() != null)
                ? resolver.resolveSellableConsumption(tenantId, orderItem.dishId())
                : Optional.empty();
            CatalogConsumptionPolicy policy = specOpt.map(SellableConsumptionSpec::policy)
                .orElse(CatalogConsumptionPolicy.BOM_RECIPE);

            if (policy == CatalogConsumptionPolicy.NO_INVENTORY) {
                continue;
            }

            BigDecimal orderQty = BigDecimal.valueOf(orderItem.quantity());

            if (policy == CatalogConsumptionPolicy.BOM_RECIPE && resolver != null) {
                List<UUID> targetSellables = resolveTargetDishes(orderItem);
                for (UUID targetSellableId : targetSellables) {
                    Optional<SellableConsumptionSpec> targetSpec = resolver.resolveSellableConsumption(tenantId, targetSellableId);
                    if (targetSpec.isPresent()) {
                        for (ConsumptionLine line : targetSpec.get().lines()) {
                            BigDecimal neededQty = line.quantityPerUnit().multiply(orderQty);
                            applyCancellationMovement(tenantId, branchId, orderId, line.ingredientId(), null, neededQty, movementType, addBackToStock);
                        }
                    }
                }
            } else if (policy == CatalogConsumptionPolicy.DIRECT_UNIT && orderItem.dishId() != null) {
                applyCancellationMovement(tenantId, branchId, orderId, null, orderItem.dishId(), orderQty, movementType, addBackToStock);
            }

            if (orderItem.modifiers() != null && !orderItem.modifiers().isEmpty()) {
                for (ModifierItemSummary mod : orderItem.modifiers()) {
                    if (mod.ingredientId() != null && mod.quantityConsumed() != null && mod.quantityConsumed().compareTo(BigDecimal.ZERO) > 0) {
                        BigDecimal neededQty = mod.quantityConsumed().multiply(orderQty);
                        applyCancellationMovement(tenantId, branchId, orderId, mod.ingredientId(), null, neededQty, movementType, addBackToStock);
                    }
                }
            }
        }
    }

    private void applyCancellationMovement(
        UUID tenantId,
        UUID branchId,
        UUID orderId,
        UUID ingredientId,
        UUID dishId,
        BigDecimal qty,
        String movementType,
        boolean addBackToStock
    ) {
        if (addBackToStock) {
            if (ingredientId != null) {
                restituteStock(tenantId, branchId, orderId, ingredientId, qty, movementType);
            } else if (dishId != null) {
                restituteDishStock(tenantId, branchId, orderId, dishId, qty, movementType);
            }
        } else {
            if (ingredientId != null) {
                recordWasteMovement(tenantId, branchId, orderId, ingredientId, qty, movementType);
            } else if (dishId != null) {
                recordDishWasteMovement(tenantId, branchId, orderId, dishId, qty, movementType);
            }
        }
    }

    private List<UUID> resolveTargetDishes(OrderItemSummary orderItem) {
        if (orderItem.componentDishIds() != null && !orderItem.componentDishIds().isEmpty()) {
            return orderItem.componentDishIds();
        }
        if (orderItem.dishId() != null) {
            return List.of(orderItem.dishId());
        }
        return List.of();
    }

    private void restituteStock(UUID tenantId, UUID branchId, UUID orderId, UUID ingredientId, BigDecimal qtyToRestitute, String movementType) {
        BranchStock stock = branchStockRepository.findByTenantIdAndBranchIdAndIngredientId(tenantId, branchId, ingredientId)
            .orElse(null);

        BigDecimal currentQty = stock != null ? stock.getCurrentQuantity() : BigDecimal.ZERO;
        BigDecimal unitCost = stock != null ? stock.getAverageUnitCost() : BigDecimal.ZERO;
        BigDecimal newQuantity = currentQty.add(qtyToRestitute);

        if (stock != null) {
            stock.setCurrentQuantity(newQuantity);
            branchStockRepository.save(stock);
        } else {
            stock = new BranchStock(tenantId, branchId, ingredientId, null, newQuantity, unitCost);
            ensureLinkedInventoryItemId(stock, ingredientId);
            branchStockRepository.save(stock);
        }

        BigDecimal totalCost = unitCost.multiply(qtyToRestitute).setScale(2, RoundingMode.HALF_UP);
        KardexMovement movement = new KardexMovement(
            tenantId,
            branchId,
            ingredientId,
            null,
            movementType,
            qtyToRestitute,
            unitCost,
            totalCost,
            newQuantity,
            orderId,
            Instant.now(),
            null
        );
        movement.setInventoryItemId(stock.getInventoryItemId());
        kardexMovementRepository.save(movement);
        syncInventoryItemDelta(tenantId, stock.getInventoryItemId(), qtyToRestitute, null);
    }

    private void restituteDishStock(UUID tenantId, UUID branchId, UUID orderId, UUID dishId, BigDecimal qtyToRestitute, String movementType) {
        BranchStock stock = branchStockRepository.findByTenantIdAndBranchIdAndDishId(tenantId, branchId, dishId)
            .orElse(null);
        BigDecimal currentQty = stock != null ? stock.getCurrentQuantity() : BigDecimal.ZERO;
        BigDecimal unitCost = stock != null ? stock.getAverageUnitCost() : BigDecimal.ZERO;
        BigDecimal newQuantity = currentQty.add(qtyToRestitute);

        if (stock != null) {
            stock.setCurrentQuantity(newQuantity);
            branchStockRepository.save(stock);
        } else {
            stock = new BranchStock(tenantId, branchId, null, dishId, newQuantity, unitCost);
            branchStockRepository.save(stock);
        }

        BigDecimal totalCost = unitCost.multiply(qtyToRestitute).setScale(2, RoundingMode.HALF_UP);
        KardexMovement movement = new KardexMovement(
            tenantId,
            branchId,
            null,
            dishId,
            movementType,
            qtyToRestitute,
            unitCost,
            totalCost,
            newQuantity,
            orderId,
            Instant.now(),
            null
        );
        kardexMovementRepository.save(movement);
    }

    private void recordWasteMovement(UUID tenantId, UUID branchId, UUID orderId, UUID ingredientId, BigDecimal wasteQty, String movementType) {
        BranchStock stock = branchStockRepository.findByTenantIdAndBranchIdAndIngredientId(tenantId, branchId, ingredientId)
            .orElse(null);

        BigDecimal currentQty = stock != null ? stock.getCurrentQuantity() : BigDecimal.ZERO;
        BigDecimal unitCost = stock != null ? stock.getAverageUnitCost() : BigDecimal.ZERO;
        BigDecimal totalCost = unitCost.multiply(wasteQty).setScale(2, RoundingMode.HALF_UP);

        KardexMovement movement = new KardexMovement(
            tenantId,
            branchId,
            ingredientId,
            null,
            movementType,
            wasteQty,
            unitCost,
            totalCost,
            currentQty,
            orderId,
            Instant.now(),
            null
        );
        if (stock != null) {
            movement.setInventoryItemId(stock.getInventoryItemId());
        }
        kardexMovementRepository.save(movement);
    }

    private void recordDishWasteMovement(UUID tenantId, UUID branchId, UUID orderId, UUID dishId, BigDecimal wasteQty, String movementType) {
        BranchStock stock = branchStockRepository.findByTenantIdAndBranchIdAndDishId(tenantId, branchId, dishId)
            .orElse(null);

        BigDecimal currentQty = stock != null ? stock.getCurrentQuantity() : BigDecimal.ZERO;
        BigDecimal unitCost = stock != null ? stock.getAverageUnitCost() : BigDecimal.ZERO;
        BigDecimal totalCost = unitCost.multiply(wasteQty).setScale(2, RoundingMode.HALF_UP);

        KardexMovement movement = new KardexMovement(
            tenantId,
            branchId,
            null,
            dishId,
            movementType,
            wasteQty,
            unitCost,
            totalCost,
            currentQty,
            orderId,
            Instant.now(),
            null
        );
        kardexMovementRepository.save(movement);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<BigDecimal> getAvailableStock(UUID tenantId, UUID branchId, UUID ingredientId) {
        return branchStockRepository.findByTenantIdAndBranchIdAndIngredientId(tenantId, branchId, ingredientId)
            .map(BranchStock::getCurrentQuantity);
    }

    @Override
    @Transactional(readOnly = true)
    public List<StockBalanceDto> getBranchStockSummary(UUID tenantId, UUID branchId) {
        ConsumptionResolverPort resolver = getConsumptionResolver();
        List<CatalogItemRef> catalogItems = resolver != null ? resolver.listCatalogItems(tenantId) : List.of();
        Map<UUID, CatalogItemRef> ingredientMap = catalogItems
            .stream()
            .collect(Collectors.toMap(CatalogItemRef::ingredientId, i -> i, (a, b) -> a));

        Map<UUID, BranchStock> stockMap = branchStockRepository.findByTenantIdAndBranchId(tenantId, branchId)
            .stream()
            .filter(s -> s.getIngredientId() != null)
            .collect(Collectors.toMap(BranchStock::getIngredientId, s -> s, (a, b) -> a));

        List<StockBalanceDto> summary = new ArrayList<>();
        for (CatalogItemRef ing : ingredientMap.values()) {
            BranchStock stock = stockMap.get(ing.ingredientId());
            BigDecimal qty = stock != null && stock.getCurrentQuantity() != null ? stock.getCurrentQuantity() : BigDecimal.ZERO;
            BigDecimal cost = stock != null && stock.getAverageUnitCost() != null ? stock.getAverageUnitCost() : BigDecimal.ZERO;
            BigDecimal totalVal = qty.multiply(cost).setScale(2, RoundingMode.HALF_UP);
            BigDecimal alert = ing.minStockAlert() != null ? ing.minStockAlert() : BigDecimal.ZERO;
            boolean isLow = qty.compareTo(alert) <= 0;

            summary.add(new StockBalanceDto(
                stock != null ? stock.getId() : null,
                ing.ingredientId(),
                ing.name(),
                ing.unitOfMeasure(),
                qty,
                cost,
                totalVal,
                alert,
                isLow,
                stock != null ? stock.getLastUpdated() : Instant.now()
            ));
        }

        return summary;
    }

    @Override
    public void registerInitialStock(UUID tenantId, UUID branchId, InitialStockRequest request) {
        if (kardexMovementRepository.existsByTenantIdAndBranchIdAndIngredientId(tenantId, branchId, request.ingredientId())) {
            throw new ResourceConflictException("El insumo ya cuenta con movimientos registrados en esta sucursal. Para modificar existencias utilice Recepción de Compras o Ajuste de Inventario.");
        }

        BranchStock stock = branchStockRepository.findByTenantIdAndBranchIdAndIngredientId(tenantId, branchId, request.ingredientId())
            .orElseGet(() -> new BranchStock(tenantId, branchId, request.ingredientId(), BigDecimal.ZERO, BigDecimal.ZERO));

        BigDecimal prevQty = stock.getCurrentQuantity() != null ? stock.getCurrentQuantity() : BigDecimal.ZERO;
        ensureLinkedInventoryItemId(stock, request.ingredientId());
        stock.setCurrentQuantity(request.quantity());
        stock.setAverageUnitCost(request.unitCost());
        BranchStock saved = branchStockRepository.save(stock);

        BigDecimal totalCost = request.quantity().multiply(request.unitCost()).setScale(2, RoundingMode.HALF_UP);

        KardexMovement movement = new KardexMovement(
            tenantId,
            branchId,
            request.ingredientId(),
            "INITIAL_STOCK",
            request.quantity(),
            request.unitCost(),
            totalCost,
            request.quantity(),
            saved.getId(),
            Instant.now(),
            null
        );
        movement.setInventoryItemId(saved.getInventoryItemId());
        kardexMovementRepository.save(movement);
        syncInventoryItemDelta(tenantId, saved.getInventoryItemId(), request.quantity().subtract(prevQty), request.unitCost());
    }

    @Override
    public StockBalanceDto adjustStock(UUID tenantId, UUID branchId, StockAdjustmentRequest request, UUID userId) {
        BranchStock stock = branchStockRepository.findByTenantIdAndBranchIdAndIngredientId(tenantId, branchId, request.ingredientId())
            .orElseGet(() -> new BranchStock(tenantId, branchId, request.ingredientId(), BigDecimal.ZERO, BigDecimal.ZERO));

        BigDecimal previousQty = stock.getCurrentQuantity() != null ? stock.getCurrentQuantity() : BigDecimal.ZERO;
        BigDecimal newQty = request.newQuantity();
        BigDecimal diff = newQty.subtract(previousQty);

        BigDecimal unitCost = request.unitCost() != null ? request.unitCost()
            : (stock.getAverageUnitCost() != null ? stock.getAverageUnitCost() : BigDecimal.ZERO);

        ensureLinkedInventoryItemId(stock, request.ingredientId());
        stock.setCurrentQuantity(newQty);
        stock.setAverageUnitCost(unitCost);
        BranchStock saved = branchStockRepository.save(stock);

        BigDecimal totalCost = diff.abs().multiply(unitCost).setScale(2, RoundingMode.HALF_UP);

        KardexMovement movement = new KardexMovement(
            tenantId,
            branchId,
            request.ingredientId(),
            "PHYSICAL_COUNT_ADJUSTMENT",
            diff,
            unitCost,
            totalCost,
            newQty,
            saved.getId(),
            Instant.now(),
            userId
        );
        movement.setInventoryItemId(saved.getInventoryItemId());
        kardexMovementRepository.save(movement);
        syncInventoryItemDelta(tenantId, saved.getInventoryItemId(), diff, unitCost);

        ConsumptionResolverPort resolver = getConsumptionResolver();
        CatalogItemRef ing = resolver != null
            ? resolver.findCatalogItemById(request.ingredientId()).orElse(null)
            : null;
        String name = ing != null ? ing.name() : "Insumo";
        String uom = ing != null ? ing.unitOfMeasure() : "UNIT";
        BigDecimal alert = ing != null && ing.minStockAlert() != null ? ing.minStockAlert() : BigDecimal.ZERO;

        return new StockBalanceDto(
            saved.getId(),
            saved.getIngredientId(),
            name,
            uom,
            newQty,
            unitCost,
            newQty.multiply(unitCost).setScale(2, RoundingMode.HALF_UP),
            alert,
            newQty.compareTo(alert) <= 0,
            saved.getLastUpdated()
        );
    }

    @Transactional(readOnly = true)
    public List<KardexMovementDto> getKardexMovements(UUID tenantId, UUID branchId, UUID ingredientId) {
        ConsumptionResolverPort resolver = getConsumptionResolver();
        Map<UUID, CatalogItemRef> ingredientMap = (resolver != null ? resolver.listCatalogItems(tenantId) : List.<CatalogItemRef>of())
            .stream()
            .collect(Collectors.toMap(CatalogItemRef::ingredientId, i -> i, (a, b) -> a));

        List<KardexMovement> movements = (ingredientId != null)
            ? kardexMovementRepository.findByTenantIdAndBranchIdAndIngredientIdOrderByMovementDateDesc(tenantId, branchId, ingredientId)
            : kardexMovementRepository.findByTenantIdAndBranchIdOrderByMovementDateDesc(tenantId, branchId);

        InventoryItemRepository itemRepo = inventoryItemRepositoryProvider != null
            ? inventoryItemRepositoryProvider.getIfAvailable()
            : null;
        Map<UUID, InventoryItem> itemMap = Map.of();
        if (itemRepo != null) {
            List<UUID> itemIds = movements.stream()
                .map(KardexMovement::getInventoryItemId)
                .filter(id -> id != null)
                .distinct()
                .toList();
            if (!itemIds.isEmpty()) {
                itemMap = itemRepo.findByTenantIdAndIdIn(tenantId, itemIds).stream()
                    .collect(Collectors.toMap(InventoryItem::getId, item -> item, (a, b) -> a));
            }
        }
        final Map<UUID, InventoryItem> resolvedItemMap = itemMap;

        return movements.stream()
            .map(m -> {
                CatalogItemRef ing = ingredientMap.get(m.getIngredientId());
                InventoryItem item = m.getInventoryItemId() != null ? resolvedItemMap.get(m.getInventoryItemId()) : null;
                String name = ing != null ? ing.name() : (item != null ? item.getName() : "Desconocido");
                String uom = ing != null ? ing.unitOfMeasure() : (item != null ? item.getUnit() : "UNIT");
                return new KardexMovementDto(
                    m.getId(),
                    m.getIngredientId(),
                    name,
                    uom,
                    m.getMovementType(),
                    m.getQuantity(),
                    m.getUnitCost(),
                    m.getTotalCost(),
                    m.getBalanceQuantity(),
                    m.getReferenceId(),
                    m.getMovementDate(),
                    m.getCreatedBy()
                );
            })
            .toList();
    }

    private ConsumptionResolverPort getConsumptionResolver() {
        return consumptionResolverProvider != null ? consumptionResolverProvider.getIfAvailable() : null;
    }

    private void ensureLinkedInventoryItemId(BranchStock stock, UUID ingredientId) {
        if (stock.getInventoryItemId() != null || ingredientId == null) {
            return;
        }
        ConsumptionResolverPort resolver = getConsumptionResolver();
        if (resolver != null) {
            resolver.findCatalogItemById(ingredientId)
                .map(CatalogItemRef::inventoryItemId)
                .ifPresent(stock::setInventoryItemId);
        }
    }

    private void syncInventoryItemDelta(UUID tenantId, UUID inventoryItemId, BigDecimal qtyDelta, BigDecimal updatedUnitCost) {
        if (inventoryItemId == null || inventoryItemRepositoryProvider == null) {
            return;
        }
        InventoryItemRepository itemRepo = inventoryItemRepositoryProvider.getIfAvailable();
        if (itemRepo == null) {
            return;
        }
        itemRepo.findByIdAndTenantId(inventoryItemId, tenantId).ifPresent(item -> {
            if (qtyDelta != null) {
                BigDecimal prev = item.getCurrentStock() != null ? item.getCurrentStock() : BigDecimal.ZERO;
                item.setCurrentStock(prev.add(qtyDelta).setScale(4, RoundingMode.HALF_UP));
            }
            if (updatedUnitCost != null) {
                item.setBaseUnitCost(updatedUnitCost.setScale(4, RoundingMode.HALF_UP));
            }
            itemRepo.save(item);
        });
    }

    @Override
    @Transactional(readOnly = true)
    public TenantInventoryMetricsDto getTenantInventoryMetrics(UUID tenantId) {
        List<Object[]> rows = branchStockRepository.aggregateTenantStockMetrics(tenantId);
        if (rows == null || rows.isEmpty()) {
            return new TenantInventoryMetricsDto(0L, 0L, BigDecimal.ZERO, BigDecimal.ZERO);
        }
        Object[] row = rows.getFirst();
        long recordsCount = row[0] instanceof Number n ? n.longValue() : 0L;
        long distinctIngredients = row[1] instanceof Number n ? n.longValue() : 0L;
        BigDecimal totalUnits = row[2] instanceof BigDecimal bd ? bd : new BigDecimal(row[2].toString());
        BigDecimal totalValue = row[3] instanceof BigDecimal bd ? bd : new BigDecimal(row[3].toString());
        return new TenantInventoryMetricsDto(
            recordsCount,
            distinctIngredients,
            totalUnits.setScale(4, RoundingMode.HALF_UP),
            totalValue.setScale(2, RoundingMode.HALF_UP)
        );
    }
}
