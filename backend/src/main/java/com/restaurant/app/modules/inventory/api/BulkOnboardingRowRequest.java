package com.restaurant.app.modules.inventory.api;

import java.math.BigDecimal;
import java.time.LocalDate;

public record BulkOnboardingRowRequest(
    int rowNumber,
    String code,
    String barcode,
    String name,
    String categoryCode,
    String itemNature,
    String unit,
    Boolean trackLots,
    Boolean trackExpiration,
    Integer expiryAlertDays,
    BigDecimal minStock,
    BigDecimal initialStock,
    BigDecimal unitCost,
    String lotCode,
    LocalDate expirationDate,
    String packagingName,
    BigDecimal packagingFactor,
    String packagingBarcode
) {
}
