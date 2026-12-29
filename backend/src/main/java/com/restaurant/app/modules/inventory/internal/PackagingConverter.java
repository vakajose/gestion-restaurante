package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.common.exception.ValidationException;

import java.math.BigDecimal;
import java.math.RoundingMode;

final class PackagingConverter {

    private PackagingConverter() {
    }

    record ConversionResult(
        BigDecimal baseQuantity,
        BigDecimal baseUnitCost,
        BigDecimal totalCost,
        BigDecimal exactLineValue
    ) {
    }

    static ConversionResult toBaseUnits(
        BigDecimal enteredQuantity,
        BigDecimal enteredUnitCost,
        BigDecimal enteredTotalCost,
        BigDecimal factorToBase
    ) {
        if (factorToBase == null || factorToBase.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ValidationException("El factor de conversión de la presentación debe ser mayor a 0");
        }
        if (enteredQuantity == null || enteredQuantity.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ValidationException("La cantidad ingresada debe ser mayor a 0");
        }
        if (enteredTotalCost == null && enteredUnitCost == null) {
            throw new ValidationException("Debe indicar el costo unitario o el costo total de la línea");
        }
        if (enteredTotalCost != null && enteredTotalCost.compareTo(BigDecimal.ZERO) < 0) {
            throw new ValidationException("El costo total no puede ser negativo");
        }
        if (enteredUnitCost != null && enteredUnitCost.compareTo(BigDecimal.ZERO) < 0) {
            throw new ValidationException("El costo unitario no puede ser negativo");
        }

        BigDecimal baseQuantity = enteredQuantity.multiply(factorToBase).setScale(4, RoundingMode.HALF_UP);
        if (baseQuantity.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ValidationException("La cantidad convertida a unidades base debe ser mayor a 0");
        }

        boolean useTotalCost = enteredTotalCost != null
            && (enteredUnitCost == null
                || (enteredUnitCost.compareTo(BigDecimal.ZERO) == 0 && enteredTotalCost.compareTo(BigDecimal.ZERO) > 0));

        if (useTotalCost) {
            BigDecimal exactLineValue = enteredTotalCost;
            BigDecimal totalCost = enteredTotalCost.setScale(2, RoundingMode.HALF_UP);
            BigDecimal baseUnitCost = exactLineValue.divide(baseQuantity, 4, RoundingMode.HALF_UP);
            return new ConversionResult(baseQuantity, baseUnitCost, totalCost, exactLineValue);
        }

        BigDecimal exactLineValue = enteredUnitCost.multiply(enteredQuantity);
        BigDecimal totalCost = exactLineValue.setScale(2, RoundingMode.HALF_UP);
        BigDecimal baseUnitCost = enteredUnitCost.divide(factorToBase, 4, RoundingMode.HALF_UP);
        return new ConversionResult(baseQuantity, baseUnitCost, totalCost, exactLineValue);
    }
}
