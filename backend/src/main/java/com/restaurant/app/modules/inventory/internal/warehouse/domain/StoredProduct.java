package com.restaurant.app.modules.inventory.internal.warehouse.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Lo que hay de un producto en un lugar, con sus lotes si los controla. */
public record StoredProduct(
    UUID inventoryItemId,
    String itemCode,
    String itemName,
    String unit,
    BigDecimal quantity,
    List<Lot> lots
) {
    public record Lot(String lotCode, LocalDate expirationDate, BigDecimal quantity) {
    }
}
