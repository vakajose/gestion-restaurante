package com.restaurant.app.modules.inventory.internal.warehouse.domain;

import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.ValidationException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Traslado entre dos lugares de la misma sucursal. {@code requestId} lo identifica para que repetir
 * la solicitud no mueva el stock dos veces.
 */
public record TransferOrder(UUID requestId, Warehouse source, Warehouse destination, List<TransferLine> lines) {

    public TransferOrder {
        if (source.id().equals(destination.id())) {
            throw new ValidationException("El origen y el destino deben ser distintos");
        }
        if (!source.branchId().equals(destination.branchId())) {
            throw new BusinessRuleException("No se traslada stock entre sucursales");
        }
        if (!source.active() || !destination.active()) {
            throw new BusinessRuleException("El origen y el destino deben estar activos");
        }
        lines = merge(lines);
    }

    private static List<TransferLine> merge(List<TransferLine> lines) {
        if (lines == null || lines.isEmpty()) {
            throw new ValidationException("Indica al menos un producto");
        }
        Map<UUID, BigDecimal> quantities = new TreeMap<>();
        for (TransferLine line : lines) {
            if (line.inventoryItemId() == null || line.quantity() == null || line.quantity().signum() <= 0) {
                throw new ValidationException("Cada producto necesita una cantidad mayor que cero");
            }
            quantities.merge(line.inventoryItemId(), line.quantity().setScale(4, RoundingMode.HALF_UP), BigDecimal::add);
        }
        return quantities.entrySet().stream().map(e -> new TransferLine(e.getKey(), e.getValue())).toList();
    }
}
