package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.common.exception.InsufficientStockException;
import com.restaurant.app.modules.inventory.api.RotationPolicy;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Component
class FefoLotAllocationStrategy implements LotAllocationStrategy {

    private static final Comparator<InventoryLot> FEFO_COMPARATOR = Comparator
        .comparing(InventoryLot::getExpirationDate, Comparator.nullsLast(Comparator.naturalOrder()))
        .thenComparing(InventoryLot::getReceivedDate, Comparator.nullsLast(Comparator.naturalOrder()))
        .thenComparing(InventoryLot::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder()));

    @Override
    public boolean supports(RotationPolicy policy) {
        return policy == RotationPolicy.FEFO;
    }

    @Override
    public LotAllocationResult allocate(LotAllocationContext context) {
        return allocateOrdered(context, FEFO_COMPARATOR);
    }

    static LotAllocationResult allocateOrdered(
        LotAllocationContext context,
        Comparator<InventoryLot> comparator
    ) {
        InventoryItem item = context.item();
        BigDecimal needed = context.quantity().setScale(4, RoundingMode.HALF_UP);
        LocalDate branchToday = context.branchToday();
        boolean checkExpiry = item.isTrackExpiration() || item.getRotationPolicy() == RotationPolicy.FEFO;
        boolean blockExpired = checkExpiry
            && !context.allowExpiredExplicitly()
            && context.expiredLotPolicy() == ExpiredLotPolicy.BLOCK_AUTO_DISPATCH;

        List<InventoryLot> sorted = new ArrayList<>();
        BigDecimal expiredQty = BigDecimal.ZERO;
        BigDecimal eligibleQty = BigDecimal.ZERO;

        for (InventoryLot lot : context.activeLots()) {
            if (lot.getCurrentQuantity() == null || lot.getCurrentQuantity().compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            boolean isExpired = lot.getExpirationDate() != null && lot.getExpirationDate().isBefore(branchToday);
            if (isExpired) {
                expiredQty = expiredQty.add(lot.getCurrentQuantity());
                if (blockExpired) {
                    continue;
                }
            }
            eligibleQty = eligibleQty.add(lot.getCurrentQuantity());
            sorted.add(lot);
        }

        sorted.sort(comparator);

        if (eligibleQty.compareTo(needed) < 0 && !context.allowNegative()) {
            if (blockExpired && expiredQty.compareTo(BigDecimal.ZERO) > 0) {
                throw new InsufficientStockException(
                    "Stock vigente insuficiente para '" + item.getName() + "'. Requerido: " + needed
                    + ", disponible vigente: " + eligibleQty
                    + " (existen " + expiredQty + " en lotes vencidos bloqueados por política)."
                );
            }
            throw new InsufficientStockException(
                "Stock insuficiente en lotes para '" + item.getName() + "'. Requerido: " + needed
                + ", disponible: " + eligibleQty
            );
        }

        List<LotSlice> slices = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        BigDecimal remaining = needed;

        for (InventoryLot lot : sorted) {
            if (remaining.compareTo(BigDecimal.ZERO) <= 0) {
                break;
            }
            BigDecimal available = lot.getCurrentQuantity();
            BigDecimal take = available.min(remaining).setScale(4, RoundingMode.HALF_UP);
            if (take.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            boolean isExpired = lot.getExpirationDate() != null && lot.getExpirationDate().isBefore(branchToday);
            if (isExpired && !context.allowExpiredExplicitly()) {
                warnings.add(
                    "Despacho con advertencia de lote vencido '" + lot.getLotCode()
                    + "' (venció el " + lot.getExpirationDate() + ") para '" + item.getName() + "'."
                );
            }
            slices.add(new LotSlice(
                lot.getId(),
                lot.getLotCode(),
                take,
                lot.getUnitCost(),
                false,
                isExpired
            ));
            remaining = remaining.subtract(take).setScale(4, RoundingMode.HALF_UP);
        }

        if (remaining.compareTo(BigDecimal.ZERO) > 0) {
            // allowNegative == true
            slices.add(new LotSlice(null, null, remaining, null, true, false));
            warnings.add(
                "Déficit de stock para '" + item.getName() + "': " + remaining
                + " unidades descargadas en saldo negativo de sucursal."
            );
        }

        return new LotAllocationResult(slices, warnings);
    }
}
