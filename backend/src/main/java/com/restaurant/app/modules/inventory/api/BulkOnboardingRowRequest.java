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
    String packagingBarcode,
    Boolean publishToCatalog,
    String catalogCategory,
    BigDecimal catalogSalePrice
) {
    public BulkOnboardingRowRequest(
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
        this(
            rowNumber, code, barcode, name, categoryCode, itemNature, unit,
            trackLots, trackExpiration, expiryAlertDays, minStock, initialStock,
            unitCost, lotCode, expirationDate, packagingName, packagingFactor,
            packagingBarcode, false, null, null
        );
    }
}
