package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.common.exception.ResourceConflictException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.modules.company.api.BranchDto;
import com.restaurant.app.modules.company.api.BranchPublicApi;
import com.restaurant.app.modules.inventory.api.CountApplyRequest;
import com.restaurant.app.modules.inventory.api.CountPreviewLineRequest;
import com.restaurant.app.modules.inventory.api.CountPreviewRequest;
import com.restaurant.app.modules.inventory.api.InventoryCountLineDto;
import com.restaurant.app.modules.inventory.api.InventoryCountSessionDto;
import com.restaurant.app.modules.inventory.api.InventoryCountStatus;
import com.restaurant.app.modules.inventory.internal.orderstock.application.OrderStockService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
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
class InventoryCountService {

    private final InventoryCountSessionRepository sessionRepository;
    private final InventoryCountLineRepository lineRepository;
    private final InventoryItemRepository inventoryItemRepository;
    private final BranchStockRepository branchStockRepository;
    private final InventoryLotRepository inventoryLotRepository;
    private final InventoryCategoryRepository categoryRepository;
    private final InventoryCategoryService categoryService;
    private final StockLedgerEngine stockLedgerEngine;
    private final ObjectProvider<BranchPublicApi> branchPublicApiProvider;
    private final OrderStockService orderStockService;

    InventoryCountService(
        InventoryCountSessionRepository sessionRepository,
        InventoryCountLineRepository lineRepository,
        InventoryItemRepository inventoryItemRepository,
        BranchStockRepository branchStockRepository,
        InventoryLotRepository inventoryLotRepository,
        InventoryCategoryRepository categoryRepository,
        InventoryCategoryService categoryService,
        StockLedgerEngine stockLedgerEngine,
        ObjectProvider<BranchPublicApi> branchPublicApiProvider,
        OrderStockService orderStockService
    ) {
        this.sessionRepository = sessionRepository;
        this.lineRepository = lineRepository;
        this.inventoryItemRepository = inventoryItemRepository;
        this.branchStockRepository = branchStockRepository;
        this.inventoryLotRepository = inventoryLotRepository;
        this.categoryRepository = categoryRepository;
        this.categoryService = categoryService;
        this.stockLedgerEngine = stockLedgerEngine;
        this.branchPublicApiProvider = branchPublicApiProvider;
        this.orderStockService = orderStockService;
    }

    InventoryCountSessionDto preview(
        UUID tenantId,
        UUID branchId,
        UUID userId,
        CountPreviewRequest request
    ) {
        if (tenantId == null) {
            throw new ValidationException("El contexto de empresa (tenant) es obligatorio");
        }
        if (branchId == null) {
            throw new ValidationException("Debe especificar una sucursal (branchId) para el conteo físico");
        }
        validateBranchOwnership(tenantId, branchId);
        if (request == null || request.lines() == null || request.lines().isEmpty()) {
            throw new ValidationException("El conteo físico debe incluir al menos una línea");
        }

        Set<UUID> allowedSubtreeIds = request.categoryId() != null
            ? categoryService.resolveSubtreeCategoryIds(tenantId, request.categoryId())
            : Set.of();

        Set<UUID> itemIds = new HashSet<>();
        Set<String> dedupKeys = new HashSet<>();
        for (CountPreviewLineRequest line : request.lines()) {
            if (line == null || line.inventoryItemId() == null || line.countedQuantity() == null) {
                throw new ValidationException("Cada línea de conteo requiere artículo y cantidad contada");
            }
            if (line.countedQuantity().compareTo(BigDecimal.ZERO) < 0) {
                throw new ValidationException("La cantidad contada no puede ser negativa");
            }
            String key = line.inventoryItemId() + ":" + (line.lotId() != null ? line.lotId() : "NONE");
            if (!dedupKeys.add(key)) {
                throw new ValidationException("Existen líneas duplicadas para el mismo artículo/lote en el conteo");
            }
            itemIds.add(line.inventoryItemId());
        }

        // Batch queries (cero N+1)
        Map<UUID, InventoryItem> itemsById = inventoryItemRepository.findByTenantIdAndIdIn(tenantId, itemIds).stream()
            .filter(i -> !i.isDeleted())
            .collect(Collectors.toMap(InventoryItem::getId, i -> i, (a, b) -> a));

        UUID warehouseId = request.warehouseId() != null
            ? request.warehouseId()
            : stockLedgerEngine.salesPointOf(tenantId, branchId);
        Map<UUID, BranchStock> stocksByItemId = branchStockRepository
            .findByTenantIdAndBranchIdAndWarehouseIdAndInventoryItemIdIn(tenantId, branchId, warehouseId, itemIds).stream()
            .filter(bs -> bs.getInventoryItemId() != null)
            .collect(Collectors.toMap(BranchStock::getInventoryItemId, bs -> bs, (a, b) -> a));

        boolean anyLotSpecified = request.lines().stream().anyMatch(l -> l.lotId() != null);
        Map<UUID, InventoryLot> lotsById = anyLotSpecified
            ? inventoryLotRepository.findByTenantIdAndBranchIdAndInventoryItemIdIn(tenantId, branchId, itemIds).stream()
                .filter(l -> warehouseId.equals(l.getWarehouseId()))
                .collect(Collectors.toMap(InventoryLot::getId, l -> l, (a, b) -> a))
            : Map.of();

        ValuationMethod valuationMethod = stockLedgerEngine.resolveValuationMethod(tenantId);
        LocalDate branchToday = stockLedgerEngine.resolveBranchToday(branchId);
        String sessionCode = generateSessionCode(tenantId, branchId, branchToday);

        InventoryCountSession session = new InventoryCountSession(
            tenantId,
            branchId,
            warehouseId,
            sessionCode,
            request.categoryId(),
            InventoryCountStatus.DRAFT,
            trimToNull(request.notes(), 500),
            request.lines().size(),
            BigDecimal.ZERO,
            userId
        );
        InventoryCountSession savedSession = sessionRepository.save(session);

        List<InventoryCountLine> savedLines = new ArrayList<>(request.lines().size());
        BigDecimal totalVarianceValue = BigDecimal.ZERO;

        for (CountPreviewLineRequest reqLine : request.lines()) {
            InventoryItem item = itemsById.get(reqLine.inventoryItemId());
            if (item == null) {
                throw new EntityNotFoundException("Ítem de inventario", reqLine.inventoryItemId());
            }
            if (item.getBranchId() != null && !item.getBranchId().equals(branchId)) {
                throw new EntityNotFoundException("Ítem de inventario", reqLine.inventoryItemId());
            }
            if (!allowedSubtreeIds.isEmpty()
                && (item.getCategoryId() == null || !allowedSubtreeIds.contains(item.getCategoryId()))) {
                throw new ValidationException(
                    "El artículo '" + item.getCode() + "' no pertenece a la categoría seleccionada"
                );
            }

            InventoryLot lot = null;
            if (reqLine.lotId() != null) {
                lot = lotsById.get(reqLine.lotId());
                if (lot == null || !item.getId().equals(lot.getInventoryItemId())) {
                    throw new EntityNotFoundException("Lote de inventario", reqLine.lotId());
                }
            }

            BranchStock bs = stocksByItemId.get(item.getId());
            BigDecimal systemQty = lot != null
                ? lot.getCurrentQuantity()
                : (bs != null && bs.getCurrentQuantity() != null ? bs.getCurrentQuantity() : BigDecimal.ZERO);
            BigDecimal countedQty = reqLine.countedQuantity().setScale(4, RoundingMode.HALF_UP);
            BigDecimal varianceQty = countedQty.subtract(systemQty).setScale(4, RoundingMode.HALF_UP);

            BigDecimal unitCostSnapshot;
            if (lot != null && valuationMethod == ValuationMethod.LOT_ACTUAL_COST) {
                unitCostSnapshot = lot.getUnitCost() != null ? lot.getUnitCost() : BigDecimal.ZERO;
            } else if (bs != null && bs.getAverageUnitCost() != null && bs.getAverageUnitCost().compareTo(BigDecimal.ZERO) > 0) {
                unitCostSnapshot = bs.getAverageUnitCost();
            } else {
                unitCostSnapshot = item.getBaseUnitCost() != null ? item.getBaseUnitCost() : BigDecimal.ZERO;
            }
            unitCostSnapshot = unitCostSnapshot.setScale(4, RoundingMode.HALF_UP);

            BigDecimal varianceValue = varianceQty.multiply(unitCostSnapshot).setScale(2, RoundingMode.HALF_UP);
            totalVarianceValue = totalVarianceValue.add(varianceValue);

            InventoryCountLine line = new InventoryCountLine(
                savedSession.getId(),
                item.getId(),
                lot != null ? lot.getId() : null,
                systemQty.setScale(4, RoundingMode.HALF_UP),
                countedQty,
                varianceQty,
                unitCostSnapshot,
                varianceValue,
                trimToNull(reqLine.notes(), 255)
            );
            savedLines.add(lineRepository.save(line));
        }

        savedSession.setTotalVarianceValue(totalVarianceValue.setScale(2, RoundingMode.HALF_UP));
        savedSession = sessionRepository.save(savedSession);

        return toDto(savedSession, savedLines, itemsById, lotsById);
    }

    InventoryCountSessionDto apply(
        UUID tenantId,
        UUID fallbackBranchId,
        UUID userId,
        CountApplyRequest request
    ) {
        if (request == null) {
            throw new ValidationException("Los datos de aplicación de conteo son obligatorios");
        }

        UUID sessionId = request.sessionId();
        if (sessionId == null) {
            if (request.lines() == null || request.lines().isEmpty()) {
                throw new ValidationException("Debe indicar sessionId o líneas de conteo");
            }
            UUID effectiveBranchId = request.branchId() != null ? request.branchId() : fallbackBranchId;
            InventoryCountSessionDto draft = preview(
                tenantId,
                effectiveBranchId,
                userId,
                new CountPreviewRequest(
                    effectiveBranchId, request.categoryId(), null, request.notes(), request.lines())
            );
            sessionId = draft.id();
        }

        UUID resolvedSessionId = sessionId;
        InventoryCountSession session = sessionRepository.findByIdAndTenantId(resolvedSessionId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Sesión de conteo físico", resolvedSessionId));

        if (session.getStatus() != InventoryCountStatus.DRAFT) {
            throw new ResourceConflictException(
                "La sesión de conteo '" + session.getSessionCode() + "' ya fue procesada (estado: " + session.getStatus() + ")"
            );
        }

        List<InventoryCountLine> lines = lineRepository.findBySessionIdOrderByIdAsc(session.getId());
        Set<UUID> countedItemIds = lines.stream().map(InventoryCountLine::getInventoryItemId).collect(Collectors.toSet());
        stockLedgerEngine.lockForOrder(tenantId, session.getBranchId(), countedItemIds);
        orderStockService.requireCountUpToDate(tenantId, session.getBranchId(), countedItemIds, session.getCreatedAt());

        List<StockLedgerEngine.CountAdjustmentCommand> commands = new ArrayList<>();
        for (InventoryCountLine line : lines) {
            if (line.getVarianceQuantity() != null && line.getVarianceQuantity().compareTo(BigDecimal.ZERO) != 0) {
                commands.add(new StockLedgerEngine.CountAdjustmentCommand(
                    line.getId(),
                    line.getInventoryItemId(),
                    line.getLotId(),
                    line.getVarianceQuantity(),
                    line.getUnitCostSnapshot(),
                    line.getNotes() != null ? line.getNotes() : "Conteo físico " + session.getSessionCode()
                ));
            }
        }

        Map<UUID, UUID> movementIdsByLineId = stockLedgerEngine.applyPhysicalCountAdjustments(
            tenantId,
            session.getBranchId(),
            session.getWarehouseId(),
            commands,
            session.getId(),
            userId
        );

        for (InventoryCountLine line : lines) {
            UUID movId = movementIdsByLineId.get(line.getId());
            if (movId != null) {
                line.setKardexMovementId(movId);
                lineRepository.save(line);
            }
        }

        session.setStatus(InventoryCountStatus.APPLIED);
        session.setAppliedBy(userId);
        session.setAppliedAt(Instant.now());
        InventoryCountSession savedSession = sessionRepository.saveAndFlush(session);

        return toDtoLoaded(tenantId, savedSession, lines);
    }

    @Transactional(readOnly = true)
    Page<InventoryCountSessionDto> listSessions(UUID tenantId, UUID branchId, int page, int size) {
        if (branchId == null) {
            throw new ValidationException("Debe especificar una sucursal (branchId)");
        }
        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));
        Pageable pageable = PageRequest.of(safePage, safeSize);

        Page<InventoryCountSession> pageResult = sessionRepository
            .findByTenantIdAndBranchIdOrderByCreatedAtDesc(tenantId, branchId, pageable);

        return pageResult.map(session -> toDtoLoaded(tenantId, session, List.of()));
    }

    @Transactional(readOnly = true)
    InventoryCountSessionDto getSessionById(UUID tenantId, UUID sessionId) {
        UUID resolvedSessionId = sessionId;
        InventoryCountSession session = sessionRepository.findByIdAndTenantId(resolvedSessionId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Sesión de conteo físico", resolvedSessionId));
        List<InventoryCountLine> lines = lineRepository.findBySessionIdOrderByIdAsc(session.getId());
        return toDtoLoaded(tenantId, session, lines);
    }

    private InventoryCountSessionDto toDtoLoaded(
        UUID tenantId,
        InventoryCountSession session,
        List<InventoryCountLine> lines
    ) {
        Set<UUID> itemIds = lines.stream().map(InventoryCountLine::getInventoryItemId).collect(Collectors.toSet());
        Map<UUID, InventoryItem> itemsById = itemIds.isEmpty()
            ? Map.of()
            : inventoryItemRepository.findByTenantIdAndIdIn(tenantId, itemIds).stream()
                .collect(Collectors.toMap(InventoryItem::getId, i -> i, (a, b) -> a));

        Set<UUID> lotIds = lines.stream()
            .map(InventoryCountLine::getLotId)
            .filter(id -> id != null)
            .collect(Collectors.toSet());
        Map<UUID, InventoryLot> lotsById = lotIds.isEmpty()
            ? Map.of()
            : inventoryLotRepository.findAllById(lotIds).stream()
                .collect(Collectors.toMap(InventoryLot::getId, l -> l, (a, b) -> a));

        return toDto(session, lines, itemsById, lotsById);
    }

    private InventoryCountSessionDto toDto(
        InventoryCountSession session,
        List<InventoryCountLine> lines,
        Map<UUID, InventoryItem> itemsById,
        Map<UUID, InventoryLot> lotsById
    ) {
        String categoryName = null;
        if (session.getCategoryId() != null) {
            categoryName = categoryRepository.findByIdAndTenantId(session.getCategoryId(), session.getTenantId())
                .map(InventoryCategory::getName)
                .orElse(null);
        }

        List<InventoryCountLineDto> lineDtos = lines.stream()
            .map(l -> {
                InventoryItem item = itemsById.get(l.getInventoryItemId());
                InventoryLot lot = l.getLotId() != null ? lotsById.get(l.getLotId()) : null;
                return new InventoryCountLineDto(
                    l.getId(),
                    l.getInventoryItemId(),
                    item != null ? item.getCode() : "",
                    item != null ? item.getName() : "Artículo",
                    item != null ? item.getUnit() : "UND",
                    l.getLotId(),
                    lot != null ? lot.getLotCode() : null,
                    l.getSystemQuantity(),
                    l.getCountedQuantity(),
                    l.getVarianceQuantity(),
                    l.getUnitCostSnapshot(),
                    l.getVarianceValue(),
                    l.getKardexMovementId(),
                    l.getNotes()
                );
            })
            .toList();

        return new InventoryCountSessionDto(
            session.getId(),
            session.getTenantId(),
            session.getBranchId(),
            session.getSessionCode(),
            session.getCategoryId(),
            categoryName,
            session.getStatus(),
            session.getNotes(),
            session.getTotalItemsCounted(),
            session.getTotalVarianceValue(),
            session.getCreatedBy(),
            session.getAppliedBy(),
            session.getCreatedAt(),
            session.getAppliedAt(),
            lineDtos,
            session.getWarehouseId()
        );
    }

    private String generateSessionCode(UUID tenantId, UUID branchId, LocalDate branchToday) {
        String datePart = DateTimeFormatter.BASIC_ISO_DATE.format(branchToday);
        long seq = sessionRepository.countByTenantIdAndBranchId(tenantId, branchId) + 1;
        String candidate = String.format(Locale.ROOT, "CNT-%s-%03d", datePart, seq);
        while (sessionRepository.existsByTenantIdAndBranchIdAndSessionCode(tenantId, branchId, candidate)) {
            seq++;
            candidate = String.format(Locale.ROOT, "CNT-%s-%03d", datePart, seq);
        }
        return candidate;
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

    private String trimToNull(String val, int maxLen) {
        if (val == null || val.isBlank()) {
            return null;
        }
        String trimmed = val.trim();
        return trimmed.length() > maxLen ? trimmed.substring(0, maxLen) : trimmed;
    }
}
