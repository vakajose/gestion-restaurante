package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.modules.company.api.BranchDto;
import com.restaurant.app.modules.company.api.BranchPublicApi;
import com.restaurant.app.modules.inventory.api.MovementReason;
import com.restaurant.app.modules.inventory.api.StockAdjustmentResponseDto;
import com.restaurant.app.modules.inventory.api.StockAdjustmentTypedRequest;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Service
@Transactional
class InventoryAdjustmentService {

    private final InventoryItemRepository inventoryItemRepository;
    private final StockLedgerEngine stockLedgerEngine;
    private final ObjectProvider<BranchPublicApi> branchPublicApiProvider;

    InventoryAdjustmentService(
        InventoryItemRepository inventoryItemRepository,
        StockLedgerEngine stockLedgerEngine,
        ObjectProvider<BranchPublicApi> branchPublicApiProvider
    ) {
        this.inventoryItemRepository = inventoryItemRepository;
        this.stockLedgerEngine = stockLedgerEngine;
        this.branchPublicApiProvider = branchPublicApiProvider;
    }

    StockAdjustmentResponseDto executeTypedAdjustment(
        UUID tenantId,
        UUID branchId,
        UUID userId,
        StockAdjustmentTypedRequest request
    ) {
        if (tenantId == null) {
            throw new ValidationException("El contexto de empresa (tenant) es obligatorio");
        }
        if (branchId == null) {
            throw new ValidationException("Debe especificar una sucursal (branchId) para el ajuste");
        }
        validateBranchOwnership(tenantId, branchId);
        if (request == null || request.inventoryItemId() == null || request.reason() == null || request.quantity() == null) {
            throw new ValidationException("Artículo, motivo y cantidad son obligatorios");
        }

        BigDecimal qty = request.quantity().setScale(4, RoundingMode.HALF_UP);
        if (qty.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ValidationException("La cantidad del ajuste debe ser mayor a 0");
        }

        InventoryItem item = inventoryItemRepository.findByIdAndTenantId(request.inventoryItemId(), tenantId)
            .filter(i -> !i.isDeleted())
            .orElseThrow(() -> new EntityNotFoundException("Ítem de inventario", request.inventoryItemId()));
        if (item.getBranchId() != null && !item.getBranchId().equals(branchId)) {
            throw new EntityNotFoundException("Ítem de inventario", request.inventoryItemId());
        }
        if (!item.isActive()) {
            throw new BusinessRuleException("El artículo '" + item.getCode() + "' está inactivo");
        }

        MovementReason reason = request.reason();
        boolean isInbound = reason == MovementReason.FOUND_SURPLUS || reason == MovementReason.SUPPLIER_BONUS;

        if (isInbound) {
            BigDecimal unitCost = reason == MovementReason.SUPPLIER_BONUS
                ? (request.unitCost() != null ? request.unitCost().setScale(4, RoundingMode.HALF_UP) : BigDecimal.ZERO)
                : (request.unitCost() != null ? request.unitCost().setScale(4, RoundingMode.HALF_UP) : null);

            String lotCode = request.lotCode() != null && !request.lotCode().isBlank()
                ? request.lotCode().trim().toUpperCase(Locale.ROOT)
                : null;

            List<StockLedgerEngine.InboundResult> resList = stockLedgerEngine.processInboundBatch(
                tenantId,
                branchId,
                request.warehouseId(),
                List.of(new StockLedgerEngine.InboundCommand(
                    item.getId(),
                    qty,
                    unitCost,
                    unitCost != null ? unitCost.multiply(qty) : null,
                    lotCode,
                    request.expirationDate(),
                    reason.name(),
                    reason,
                    request.notes()
                )),
                null,
                userId
            );
            StockLedgerEngine.InboundResult res = resList.getFirst();
            return new StockAdjustmentResponseDto(
                branchId,
                item.getId(),
                item.getCode(),
                item.getName(),
                item.getUnit(),
                reason,
                reason.name(),
                qty,
                res.newBalance(),
                res.newAverageUnitCost(),
                List.of(res.kardexMovementId()),
                res.lotId() != null ? List.of(res.lotId()) : List.of(),
                List.of()
            );
        }

        boolean allowExpiredExplicitly = reason == MovementReason.EXPIRED_WRITE_OFF || request.lotId() != null;
        List<StockLedgerEngine.OutboundResult> outList = stockLedgerEngine.processOutboundBatch(
            tenantId,
            branchId,
            request.warehouseId(),
            List.of(new StockLedgerEngine.OutboundCommand(
                item.getId(),
                qty,
                request.lotId(),
                reason.name(),
                reason,
                request.notes(),
                false,
                allowExpiredExplicitly
            )),
            null,
            userId
        );
        StockLedgerEngine.OutboundResult out = outList.getFirst();
        return new StockAdjustmentResponseDto(
            branchId,
            item.getId(),
            item.getCode(),
            item.getName(),
            item.getUnit(),
            reason,
            reason.name(),
            qty.negate(),
            out.newBalance(),
            out.newAverageUnitCost(),
            out.kardexMovementIds(),
            out.affectedLotIds(),
            out.warnings()
        );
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
}
