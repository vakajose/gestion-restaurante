package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.core.entitlements.api.QuotaResource;
import com.restaurant.app.core.entitlements.api.TenantEntitlementService;
import com.restaurant.app.core.inventory.api.CatalogBridgePort;
import com.restaurant.app.modules.company.api.BranchDto;
import com.restaurant.app.modules.company.api.BranchPublicApi;
import com.restaurant.app.modules.inventory.api.BulkOnboardingCommitRequest;
import com.restaurant.app.modules.inventory.api.BulkOnboardingCommitResponse;
import com.restaurant.app.modules.inventory.api.BulkOnboardingRowRequest;
import com.restaurant.app.modules.inventory.api.BulkOnboardingRowValidationDto;
import com.restaurant.app.modules.inventory.api.BulkOnboardingValidateResponse;
import com.restaurant.app.modules.inventory.api.InventoryItemNature;
import com.restaurant.app.modules.inventory.api.InventoryItemType;
import com.restaurant.app.modules.inventory.api.RotationPolicy;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional
class BulkOnboardingService {

    private final InventoryCategoryRepository categoryRepository;
    private final InventoryCategorySeeder categorySeeder;
    private final InventoryItemRepository inventoryItemRepository;
    private final InventoryItemPackagingRepository packagingRepository;
    private final InventoryBatchLoadRepository batchLoadRepository;
    private final InventoryBatchLoadItemRepository batchLoadItemRepository;
    private final InventoryItemService inventoryItemService;
    private final StockLedgerEngine stockLedgerEngine;
    private final ObjectProvider<BranchPublicApi> branchPublicApiProvider;
    private final ObjectProvider<TenantEntitlementService> tenantEntitlementServiceProvider;
    private final ObjectProvider<CatalogBridgePort> catalogBridgePortProvider;

    BulkOnboardingService(
        InventoryCategoryRepository categoryRepository,
        InventoryCategorySeeder categorySeeder,
        InventoryItemRepository inventoryItemRepository,
        InventoryItemPackagingRepository packagingRepository,
        InventoryBatchLoadRepository batchLoadRepository,
        InventoryBatchLoadItemRepository batchLoadItemRepository,
        InventoryItemService inventoryItemService,
        StockLedgerEngine stockLedgerEngine,
        ObjectProvider<BranchPublicApi> branchPublicApiProvider,
        ObjectProvider<TenantEntitlementService> tenantEntitlementServiceProvider,
        ObjectProvider<CatalogBridgePort> catalogBridgePortProvider
    ) {
        this.categoryRepository = categoryRepository;
        this.categorySeeder = categorySeeder;
        this.inventoryItemRepository = inventoryItemRepository;
        this.packagingRepository = packagingRepository;
        this.batchLoadRepository = batchLoadRepository;
        this.batchLoadItemRepository = batchLoadItemRepository;
        this.inventoryItemService = inventoryItemService;
        this.stockLedgerEngine = stockLedgerEngine;
        this.branchPublicApiProvider = branchPublicApiProvider;
        this.tenantEntitlementServiceProvider = tenantEntitlementServiceProvider;
        this.catalogBridgePortProvider = catalogBridgePortProvider;
    }

    List<InventoryCategory> loadActiveCategoriesForTemplate(UUID tenantId) {
        categorySeeder.seedDefaultsIfEmpty(tenantId);
        return categoryRepository.findByTenantIdAndDeletedAtIsNullOrderBySortOrderAscNameAsc(tenantId)
            .stream()
            .filter(InventoryCategory::isActive)
            .toList();
    }

    BulkOnboardingValidateResponse validate(UUID tenantId, UUID branchId, List<BulkOnboardingRowRequest> rows) {
        if (tenantId == null) {
            throw new ValidationException("El contexto de empresa (tenant) es obligatorio");
        }
        if (branchId != null) {
            validateBranchOwnership(tenantId, branchId);
        }
        if (rows == null || rows.isEmpty()) {
            throw new ValidationException("Debe incluir al menos una fila para validar");
        }

        ValidationContext ctx = loadValidationContext(tenantId);
        List<BulkOnboardingRowValidationDto> rowResults = new ArrayList<>(rows.size());
        int validCount = 0;
        int invalidCount = 0;

        for (int idx = 0; idx < rows.size(); idx++) {
            BulkOnboardingRowRequest row = rows.get(idx);
            RowValidationResult result = validateSingleRow(row, idx + 1, ctx);
            if (result.dto().valid()) {
                validCount++;
            } else {
                invalidCount++;
            }
            rowResults.add(result.dto());
        }

        return new BulkOnboardingValidateResponse(
            rows.size(),
            validCount,
            invalidCount,
            invalidCount == 0 && validCount > 0,
            rowResults
        );
    }

    BulkOnboardingCommitResponse commit(
        UUID tenantId,
        UUID effectiveBranchId,
        UUID userId,
        BulkOnboardingCommitRequest request
    ) {
        if (tenantId == null) {
            throw new ValidationException("El contexto de empresa (tenant) es obligatorio");
        }
        if (effectiveBranchId == null) {
            throw new ValidationException("Debe especificar una sucursal (branchId) para confirmar la carga masiva");
        }
        validateBranchOwnership(tenantId, effectiveBranchId);
        if (request == null || request.clientBatchId() == null) {
            throw new ValidationException("El identificador idempotente clientBatchId es obligatorio");
        }
        if (request.rows() == null || request.rows().isEmpty()) {
            throw new ValidationException("Debe incluir al menos una fila para confirmar");
        }

        Optional<InventoryBatchLoad> existingBatchOpt = batchLoadRepository
            .findByTenantIdAndClientBatchId(tenantId, request.clientBatchId());
        if (existingBatchOpt.isPresent()) {
            return new BulkOnboardingCommitResponse(
                request.clientBatchId(),
                true,
                0,
                0,
                0,
                existingBatchOpt.get().getId(),
                List.of()
            );
        }

        ValidationContext ctx = loadValidationContext(tenantId);
        List<PreparedCommitRow> prepared = new ArrayList<>(request.rows().size());
        for (int idx = 0; idx < request.rows().size(); idx++) {
            BulkOnboardingRowRequest row = request.rows().get(idx);
            RowValidationResult res = validateSingleRow(row, idx + 1, ctx);
            if (!res.dto().valid()) {
                throw new ValidationException(
                    "Fila " + res.dto().rowNumber() + ": " + String.join("; ", res.dto().errors())
                );
            }
            prepared.add(new PreparedCommitRow(row, res));
        }

        TenantEntitlementService entitlementService = tenantEntitlementServiceProvider != null
            ? tenantEntitlementServiceProvider.getIfAvailable()
            : null;
        if (entitlementService != null) {
            long currentCount = inventoryItemRepository.countByTenantIdAndDeletedAtIsNull(tenantId);
            entitlementService.assertQuotaAvailable(
                tenantId,
                QuotaResource.INVENTORY_ITEMS,
                currentCount + prepared.size()
            );
        }

        List<UUID> createdItemIds = new ArrayList<>(prepared.size());
        int createdPackagingsCount = 0;
        List<PreparedInitialStockLine> initialStockLines = new ArrayList<>();

        for (PreparedCommitRow prep : prepared) {
            BulkOnboardingRowRequest row = prep.row();
            RowValidationResult val = prep.validation();

            String code = (row.code() != null && !row.code().isBlank())
                ? truncate(row.code().trim(), 50)
                : inventoryItemService.generateNextSkuCode(tenantId);
            String barcode = trimToNull(row.barcode(), 80);

            InventoryItemNature nature = val.dto().resolvedItemNature();
            InventoryItemType itemType = nature == InventoryItemNature.MERCHANDISE
                ? InventoryItemType.FINISHED_GOOD
                : InventoryItemType.RAW;

            boolean trackLots = val.trackLots();
            boolean trackExpiration = val.trackExpiration();
            RotationPolicy rotationPolicy = !trackLots
                ? RotationPolicy.NONE
                : (trackExpiration ? RotationPolicy.FEFO : RotationPolicy.FIFO);
            BigDecimal minStock = row.minStock() != null
                ? row.minStock().setScale(4, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;
            BigDecimal unitCost = row.unitCost() != null
                ? row.unitCost().setScale(4, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

            InventoryItem item = new InventoryItem(
                tenantId,
                null,
                code,
                truncate(row.name().trim(), 150),
                truncate(row.unit().trim(), 30),
                itemType,
                unitCost,
                BigDecimal.ZERO,
                minStock,
                true
            );
            item.setCategoryId(val.dto().resolvedCategoryId());
            item.setBarcode(barcode);
            item.setItemNature(nature);
            item.setTrackLots(trackLots);
            item.setTrackExpiration(trackExpiration);
            item.setRotationPolicy(rotationPolicy);
            item.setExpiryAlertDays(val.expiryAlertDays());

            InventoryItem savedItem = inventoryItemRepository.saveAndFlush(item);
            createdItemIds.add(savedItem.getId());

            if (Boolean.TRUE.equals(row.publishToCatalog())) {
                CatalogBridgePort catalogBridge = catalogBridgePortProvider != null
                    ? catalogBridgePortProvider.getIfAvailable()
                    : null;
                if (catalogBridge != null) {
                    UUID resolvedCatId = catalogBridge
                        .resolveCategoryIdByHint(tenantId, row.catalogCategory())
                        .orElse(null);
                    catalogBridge.createDirectSellableFromInventory(
                        tenantId,
                        null,
                        savedItem.getId(),
                        savedItem.getCode(),
                        savedItem.getName(),
                        resolvedCatId,
                        row.catalogSalePrice()
                    );
                }
            }

            if (row.packagingName() != null && !row.packagingName().isBlank()) {
                InventoryItemPackaging pkg = new InventoryItemPackaging(
                    tenantId,
                    savedItem.getId(),
                    truncate(row.packagingName().trim(), 80),
                    row.packagingFactor().setScale(4, RoundingMode.HALF_UP),
                    trimToNull(row.packagingBarcode(), 80),
                    true,
                    true
                );
                packagingRepository.save(pkg);
                createdPackagingsCount++;
            }

            BigDecimal initialStock = row.initialStock() != null
                ? row.initialStock().setScale(4, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;
            if (initialStock.compareTo(BigDecimal.ZERO) > 0) {
                initialStockLines.add(new PreparedInitialStockLine(
                    savedItem,
                    initialStock,
                    unitCost,
                    trimToNull(row.lotCode(), 80),
                    row.expirationDate()
                ));
            }
        }

        InventoryBatchLoad header = new InventoryBatchLoad(
            tenantId,
            effectiveBranchId,
            "BULK_ONBOARDING",
            "BULK-" + request.clientBatchId().toString().substring(0, 8).toUpperCase(Locale.ROOT),
            null,
            "Alta masiva de " + createdItemIds.size() + " artículos",
            BigDecimal.ZERO,
            initialStockLines.size(),
            userId
        );
        header.setClientBatchId(request.clientBatchId());
        InventoryBatchLoad savedHeader = batchLoadRepository.save(header);

        if (!initialStockLines.isEmpty()) {
            List<StockLedgerEngine.InboundCommand> commands = new ArrayList<>(initialStockLines.size());
            for (PreparedInitialStockLine line : initialStockLines) {
                commands.add(new StockLedgerEngine.InboundCommand(
                    line.item().getId(),
                    line.initialQty(),
                    line.unitCost(),
                    line.unitCost().multiply(line.initialQty()),
                    line.lotCode(),
                    line.expirationDate(),
                    "INITIAL_STOCK",
                    null,
                    "Alta masiva inicial"
                ));
            }

            List<StockLedgerEngine.InboundResult> results = stockLedgerEngine.processInboundBatch(
                tenantId,
                effectiveBranchId,
                commands,
                savedHeader.getId(),
                userId
            );

            BigDecimal totalAmount = BigDecimal.ZERO;
            for (int i = 0; i < initialStockLines.size(); i++) {
                PreparedInitialStockLine line = initialStockLines.get(i);
                StockLedgerEngine.InboundResult res = results.get(i);

                InventoryBatchLoadItem batchItem = new InventoryBatchLoadItem(
                    savedHeader.getId(),
                    line.item().getId(),
                    line.item().getCode(),
                    line.item().getName(),
                    line.initialQty(),
                    res.totalCost(),
                    res.unitCost(),
                    res.kardexMovementId()
                );
                batchItem.setEnteredQuantity(line.initialQty());
                batchItem.setPackagingFactor(BigDecimal.ONE);
                batchItem.setLotId(res.lotId());
                batchItem.setLotCode(res.lotCode());
                batchItem.setExpirationDate(res.expirationDate());
                batchLoadItemRepository.save(batchItem);
                totalAmount = totalAmount.add(res.totalCost());
            }
            savedHeader.setTotalAmount(totalAmount.setScale(2, RoundingMode.HALF_UP));
            savedHeader = batchLoadRepository.save(savedHeader);
        }

        return new BulkOnboardingCommitResponse(
            request.clientBatchId(),
            false,
            createdItemIds.size(),
            createdPackagingsCount,
            initialStockLines.size(),
            savedHeader.getId(),
            createdItemIds
        );
    }

    /**
     * Precarga en exactamente 3 consultas SQL todo el catálogo de categorías, artículos y presentaciones del tenant
     * para validar N filas en memoria sin consultas N+1.
     */
    private ValidationContext loadValidationContext(UUID tenantId) {
        // Query 1: categorías activas (siembra raíces 10/20/30 solo si el tenant aún no tiene categorías)
        List<InventoryCategory> categories = categoryRepository
            .findByTenantIdAndDeletedAtIsNullOrderBySortOrderAscNameAsc(tenantId);
        if (categories.isEmpty()) {
            categorySeeder.seedDefaultsIfEmpty(tenantId);
            categories = categoryRepository
                .findByTenantIdAndDeletedAtIsNullOrderBySortOrderAscNameAsc(tenantId);
        }
        Map<String, InventoryCategory> categoriesByCode = new HashMap<>();
        Map<UUID, InventoryCategory> categoriesById = new LinkedHashMap<>();
        for (InventoryCategory cat : categories) {
            categoriesById.put(cat.getId(), cat);
            if (cat.isActive()) {
                categoriesByCode.put(cat.getCode().trim().toUpperCase(Locale.ROOT), cat);
            }
        }
        Map<UUID, InventoryCategoryPathHelper.EffectiveCategoryPolicy> policyByCatId = new HashMap<>();
        for (InventoryCategory cat : categories) {
            List<InventoryCategory> chain = buildChain(cat, categoriesById);
            policyByCatId.put(cat.getId(), InventoryCategoryPathHelper.resolveEffectivePolicies(chain, 30));
        }

        // Query 2: códigos y barcodes de ítems existentes
        List<InventoryItem> existingItems = inventoryItemRepository.findByTenantIdAndDeletedAtIsNull(tenantId);
        Set<String> existingCodes = new HashSet<>();
        Set<String> existingBarcodes = new HashSet<>();
        for (InventoryItem item : existingItems) {
            if (item.getCode() != null) {
                existingCodes.add(item.getCode().trim().toUpperCase(Locale.ROOT));
            }
            if (item.getBarcode() != null && !item.getBarcode().isBlank()) {
                existingBarcodes.add(item.getBarcode().trim().toUpperCase(Locale.ROOT));
            }
        }

        // Query 3: barcodes de presentaciones activas existentes
        List<InventoryItemPackaging> existingPackagings = packagingRepository.findByTenantIdAndIsActiveTrue(tenantId);
        for (InventoryItemPackaging pkg : existingPackagings) {
            if (pkg.getBarcode() != null && !pkg.getBarcode().isBlank()) {
                existingBarcodes.add(pkg.getBarcode().trim().toUpperCase(Locale.ROOT));
            }
        }

        return new ValidationContext(
            categoriesByCode,
            policyByCatId,
            existingCodes,
            existingBarcodes,
            new HashSet<>(),
            new HashSet<>()
        );
    }

    private RowValidationResult validateSingleRow(BulkOnboardingRowRequest row, int fallbackRowNum, ValidationContext ctx) {
        int rowNumber = row != null && row.rowNumber() > 0 ? row.rowNumber() : fallbackRowNum;
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        if (row == null) {
            errors.add("Fila vacía o nula");
            return new RowValidationResult(
                new BulkOnboardingRowValidationDto(rowNumber, null, null, false, null, null, errors, warnings),
                false, false, null
            );
        }

        String code = trimToNull(row.code(), 50);
        String name = trimToNull(row.name(), 150);
        String unit = trimToNull(row.unit(), 30);

        if (name == null) {
            errors.add("El nombre del artículo es obligatorio");
        }
        if (unit == null) {
            errors.add("La unidad base es obligatoria");
        }

        if (code != null) {
            String upperCode = code.toUpperCase(Locale.ROOT);
            if (ctx.existingCodes().contains(upperCode)) {
                errors.add("El SKU '" + code + "' ya existe en el catálogo de inventario");
            } else if (!ctx.seenBatchCodes().add(upperCode)) {
                errors.add("El SKU '" + code + "' está duplicado dentro del mismo lote");
            }
        }

        String barcode = trimToNull(row.barcode(), 80);
        if (barcode != null) {
            String upperBarcode = barcode.toUpperCase(Locale.ROOT);
            if (ctx.existingBarcodes().contains(upperBarcode)) {
                errors.add("El código de barras '" + barcode + "' ya existe en el sistema");
            } else if (!ctx.seenBatchBarcodes().add(upperBarcode)) {
                errors.add("El código de barras '" + barcode + "' está duplicado dentro del lote");
            }
        }

        InventoryItemNature resolvedNature = null;
        if (row.itemNature() != null && !row.itemNature().isBlank()) {
            try {
                resolvedNature = InventoryItemNature.valueOf(row.itemNature().trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ex) {
                errors.add("Naturaleza inválida '" + row.itemNature() + "'");
            }
        }

        InventoryCategory resolvedCategory = null;
        if (row.categoryCode() != null && !row.categoryCode().isBlank()) {
            resolvedCategory = ctx.categoriesByCode().get(row.categoryCode().trim().toUpperCase(Locale.ROOT));
            if (resolvedCategory == null) {
                errors.add("La categoría '" + row.categoryCode() + "' no existe o está inactiva");
            }
        } else {
            String defaultCatCode = switch (resolvedNature != null ? resolvedNature : InventoryItemNature.RAW_MATERIAL) {
                case MERCHANDISE -> "10";
                case PACKAGING, OPERATIONAL_SUPPLY -> "30";
                case RAW_MATERIAL -> "20";
            };
            resolvedCategory = ctx.categoriesByCode().get(defaultCatCode);
            if (resolvedCategory == null) {
                resolvedCategory = ctx.categoriesByCode().get("20");
            }
        }

        InventoryCategoryPathHelper.EffectiveCategoryPolicy catPolicy = resolvedCategory != null
            ? ctx.policyByCatId().get(resolvedCategory.getId())
            : null;
        if (resolvedNature == null) {
            resolvedNature = catPolicy != null && catPolicy.itemNature() != null
                ? catPolicy.itemNature()
                : InventoryItemNature.RAW_MATERIAL;
        }

        boolean trackLots = row.trackLots() != null ? row.trackLots() : (catPolicy != null && catPolicy.trackLots());
        boolean trackExpiration = trackLots
            && (row.trackExpiration() != null ? row.trackExpiration() : (catPolicy != null && catPolicy.trackExpiration()));
        Integer expiryAlertDays = row.expiryAlertDays() != null
            ? row.expiryAlertDays()
            : (trackExpiration && catPolicy != null ? catPolicy.expiryAlertDays() : null);

        if (expiryAlertDays != null && expiryAlertDays < 0) {
            errors.add("Los días de alerta de vencimiento no pueden ser negativos");
        }
        if (row.minStock() != null && row.minStock().compareTo(BigDecimal.ZERO) < 0) {
            errors.add("El stock mínimo no puede ser negativo");
        }
        if (row.initialStock() != null && row.initialStock().compareTo(BigDecimal.ZERO) < 0) {
            errors.add("El stock inicial no puede ser negativo");
        }
        if (row.unitCost() != null && row.unitCost().compareTo(BigDecimal.ZERO) < 0) {
            errors.add("El costo unitario no puede ser negativo");
        }
        if (Boolean.TRUE.equals(row.publishToCatalog())
            && (row.catalogSalePrice() == null || row.catalogSalePrice().compareTo(BigDecimal.ZERO) <= 0)) {
            errors.add("El precio de venta para publicar en Catálogo debe ser mayor a 0");
        }

        boolean hasInitialStock = row.initialStock() != null && row.initialStock().compareTo(BigDecimal.ZERO) > 0;
        if (hasInitialStock && trackExpiration && row.expirationDate() == null) {
            errors.add("Los artículos con control de vencimiento y stock inicial > 0 requieren fecha de vencimiento");
        }
        if (hasInitialStock && trackLots && (row.lotCode() == null || row.lotCode().isBlank())) {
            warnings.add("Se generará código de lote automático AUTO-YYYYMMDD");
        }

        String pkgName = trimToNull(row.packagingName(), 80);
        if (pkgName != null) {
            if (row.packagingFactor() == null || row.packagingFactor().compareTo(BigDecimal.ZERO) <= 0) {
                errors.add("La presentación '" + pkgName + "' requiere un factor mayor a 0");
            }
            String pkgBarcode = trimToNull(row.packagingBarcode(), 80);
            if (pkgBarcode != null) {
                String upperPkgBarcode = pkgBarcode.toUpperCase(Locale.ROOT);
                if (ctx.existingBarcodes().contains(upperPkgBarcode)) {
                    errors.add("El código de barras de presentación '" + pkgBarcode + "' ya existe en el sistema");
                } else if (!ctx.seenBatchBarcodes().add(upperPkgBarcode)) {
                    errors.add("El código de barras de presentación '" + pkgBarcode + "' está duplicado dentro del lote");
                }
            }
        }

        boolean valid = errors.isEmpty();
        return new RowValidationResult(
            new BulkOnboardingRowValidationDto(
                rowNumber,
                code,
                name,
                valid,
                resolvedCategory != null ? resolvedCategory.getId() : null,
                resolvedNature,
                errors,
                warnings
            ),
            trackLots,
            trackExpiration,
            expiryAlertDays
        );
    }

    private List<InventoryCategory> buildChain(InventoryCategory leaf, Map<UUID, InventoryCategory> byId) {
        List<InventoryCategory> chain = new ArrayList<>();
        Set<UUID> visited = new HashSet<>();
        InventoryCategory curr = leaf;
        while (curr != null && visited.add(curr.getId())) {
            chain.add(curr);
            curr = curr.getParentId() != null ? byId.get(curr.getParentId()) : null;
        }
        java.util.Collections.reverse(chain);
        return chain;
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

    private String trimToNull(String raw, int maxLen) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return truncate(raw.trim(), maxLen);
    }

    private String truncate(String val, int maxLen) {
        return val.length() > maxLen ? val.substring(0, maxLen) : val;
    }

    private record ValidationContext(
        Map<String, InventoryCategory> categoriesByCode,
        Map<UUID, InventoryCategoryPathHelper.EffectiveCategoryPolicy> policyByCatId,
        Set<String> existingCodes,
        Set<String> existingBarcodes,
        Set<String> seenBatchCodes,
        Set<String> seenBatchBarcodes
    ) {
    }

    private record RowValidationResult(
        BulkOnboardingRowValidationDto dto,
        boolean trackLots,
        boolean trackExpiration,
        Integer expiryAlertDays
    ) {
    }

    private record PreparedCommitRow(
        BulkOnboardingRowRequest row,
        RowValidationResult validation
    ) {
    }

    private record PreparedInitialStockLine(
        InventoryItem item,
        BigDecimal initialQty,
        BigDecimal unitCost,
        String lotCode,
        java.time.LocalDate expirationDate
    ) {
    }
}
