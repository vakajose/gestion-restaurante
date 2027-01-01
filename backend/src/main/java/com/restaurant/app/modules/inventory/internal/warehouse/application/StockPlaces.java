package com.restaurant.app.modules.inventory.internal.warehouse.application;

import com.restaurant.app.modules.inventory.internal.warehouse.domain.StoredProduct;
import com.restaurant.app.modules.inventory.internal.warehouse.domain.TransferOrder;

import java.util.List;
import java.util.UUID;

/** Lo que el inventario sabe del stock de cada lugar. */
public interface StockPlaces {

    List<StoredProduct> productsIn(UUID tenantId, UUID branchId, UUID warehouseId);

    /** Reserva el stock que tocará el traslado, antes de comprobar si ya se hizo. */
    void reserve(TransferOrder order);

    boolean alreadyMoved(UUID tenantId, UUID requestId);

    void move(TransferOrder order, String notes, UUID userId);

    /** Deja en los movimientos del traslado el turno y la autorización que lo originaron. */
    void linkToShift(UUID tenantId, UUID requestId, UUID shiftId, UUID authorizationId);

    /** Distingue los movimientos que nadie pidió a mano: la reposición. */
    void markAutomatic(UUID tenantId, UUID requestId);
}
