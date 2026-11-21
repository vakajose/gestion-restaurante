package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.common.exception.InsufficientStockException;
import com.restaurant.app.core.inventory.api.CatalogConsumptionPolicy;
import com.restaurant.app.core.inventory.api.ConsumptionLine;
import com.restaurant.app.core.inventory.api.ConsumptionResolverPort;
import com.restaurant.app.core.inventory.api.SellableConsumptionSpec;
import com.restaurant.app.modules.pos.api.OrderItemSummary;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
class RecipeBomStrictStrategy implements InventoryDeductionStrategy {

    private static final Logger log = LoggerFactory.getLogger(RecipeBomStrictStrategy.class);

    private final ObjectProvider<ConsumptionResolverPort> consumptionResolverProvider;
    private final BranchStockRepository branchStockRepository;
    private final KardexMovementRepository kardexMovementRepository;
    private final ObjectProvider<InventoryItemRepository> inventoryItemRepositoryProvider;

    @Autowired
    RecipeBomStrictStrategy(
        ObjectProvider<ConsumptionResolverPort> consumptionResolverProvider,
        BranchStockRepository branchStockRepository,
        KardexMovementRepository kardexMovementRepository,
        ObjectProvider<InventoryItemRepository> inventoryItemRepositoryProvider
    ) {
        this.consumptionResolverProvider = consumptionResolverProvider;
        this.branchStockRepository = branchStockRepository;
        this.kardexMovementRepository = kardexMovementRepository;
        this.inventoryItemRepositoryProvider = inventoryItemRepositoryProvider;
    }

    @Override
    public boolean supports(CatalogConsumptionPolicy policy) {
        return policy == CatalogConsumptionPolicy.BOM_RECIPE;
    }

    @Override
    public void deduct(UUID tenantId, UUID branchId, UUID orderId, OrderItemSummary item, boolean allowNegative) {
        ConsumptionResolverPort resolver = consumptionResolverProvider != null
            ? consumptionResolverProvider.getIfAvailable()
            : null;
        if (resolver == null) {
            log.debug("ConsumptionResolverPort no disponible; omitiendo deducción BOM para orden {}.", orderId);
            return;
        }

        List<UUID> targetSellables = new ArrayList<>();
        if (item.componentDishIds() != null && !item.componentDishIds().isEmpty()) {
            targetSellables.addAll(item.componentDishIds());
        } else if (item.dishId() != null) {
            targetSellables.add(item.dishId());
        }

        BigDecimal orderQty = BigDecimal.valueOf(item.quantity());

        for (UUID targetSellableId : targetSellables) {
            Optional<SellableConsumptionSpec> specOpt = resolver.resolveSellableConsumption(tenantId, targetSellableId);
            if (specOpt.isEmpty() || specOpt.get().lines().isEmpty()) {
                log.warn("Ítem vendible {} marcado como BOM_RECIPE pero sin líneas de consumo definidas.", targetSellableId);
                continue;
            }

            for (ConsumptionLine line : specOpt.get().lines()) {
                BigDecimal neededQty = line.quantityPerUnit().multiply(orderQty);
                deductLineStock(
                    tenantId,
                    branchId,
                    orderId,
                    line.ingredientId(),
                    line.inventoryItemId(),
                    line.itemName(),
                    neededQty,
                    allowNegative
                );
            }
        }
    }

    private void deductLineStock(
        UUID tenantId,
        UUID branchId,
        UUID orderId,
        UUID ingredientId,
        UUID inventoryItemId,
        String itemName,
        BigDecimal neededQty,
        boolean allowNegative
    ) {
        BranchStock stock = null;
        if (inventoryItemId != null) {
            stock = branchStockRepository.findByTenantIdAndBranchIdAndInventoryItemId(tenantId, branchId, inventoryItemId)
                .orElse(null);
        }
        if (stock == null && ingredientId != null) {
            stock = branchStockRepository.findByTenantIdAndBranchIdAndIngredientId(tenantId, branchId, ingredientId)
                .orElse(null);
        }

        BigDecimal currentQty = stock != null ? stock.getCurrentQuantity() : BigDecimal.ZERO;

        if (currentQty.compareTo(neededQty) < 0) {
            if (!allowNegative) {
                throw new InsufficientStockException(
                    "Stock insuficiente para el insumo '" + itemName +
                    "'. Requerido: " + neededQty + ", disponible: " + currentQty
                );
            }
            log.warn("STOCK_DEFICIT_WARNING: Insumo '{}' ({}) con déficit post-venta. Saldo previo: {}, requerido: {}",
                itemName, ingredientId != null ? ingredientId : inventoryItemId, currentQty, neededQty);
        }

        BigDecimal unitCost = stock != null ? stock.getAverageUnitCost() : BigDecimal.ZERO;
        BigDecimal newQuantity = currentQty.subtract(neededQty);

        if (stock != null) {
            if (stock.getInventoryItemId() == null && inventoryItemId != null) {
                stock.setInventoryItemId(inventoryItemId);
            }
            stock.setCurrentQuantity(newQuantity);
            branchStockRepository.save(stock);
        } else {
            stock = new BranchStock(tenantId, branchId, ingredientId, null, newQuantity, unitCost);
            stock.setInventoryItemId(inventoryItemId);
            branchStockRepository.save(stock);
        }

        BigDecimal totalCost = unitCost.multiply(neededQty).setScale(2, RoundingMode.HALF_UP);
        KardexMovement movement = new KardexMovement(
            tenantId,
            branchId,
            ingredientId,
            null,
            "SALE_OUT",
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

        if (stock.getInventoryItemId() != null && inventoryItemRepositoryProvider != null) {
            InventoryItemRepository itemRepo = inventoryItemRepositoryProvider.getIfAvailable();
            if (itemRepo != null) {
                itemRepo.findByIdAndTenantId(stock.getInventoryItemId(), tenantId).ifPresent(item -> {
                    BigDecimal prev = item.getCurrentStock() != null ? item.getCurrentStock() : BigDecimal.ZERO;
                    item.setCurrentStock(prev.subtract(neededQty).setScale(4, RoundingMode.HALF_UP));
                    itemRepo.save(item);
                });
            }
        }
    }
}
