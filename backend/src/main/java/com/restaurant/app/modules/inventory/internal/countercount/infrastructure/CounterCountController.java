package com.restaurant.app.modules.inventory.internal.countercount.infrastructure;

import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.UnauthorizedOperationException;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.finance.api.ShiftAuthorizationDto;
import com.restaurant.app.modules.finance.api.ShiftCounterAccess;
import com.restaurant.app.modules.finance.api.ShiftForCounterDto;
import com.restaurant.app.modules.inventory.internal.countercount.application.CounterCountService;
import com.restaurant.app.modules.inventory.internal.countercount.application.CounterStock;
import com.restaurant.app.modules.inventory.internal.countercount.domain.CounterCount;
import com.restaurant.app.modules.inventory.internal.countercount.domain.CounterLine;
import com.restaurant.app.modules.inventory.internal.warehouse.application.WarehouseService;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** El mostrador de un turno, para quien lo atiende y para quien lo revisa. */
@RestController
@RequestMapping("/api/v1/inventory/counter-counts")
class CounterCountController {

    private static final String MAY_SEE = "hasAnyAuthority('inventory:counter_count', 'finance:shifts_supervisor', 'finance:reports') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')";
    private static final String MAY_COUNT = "hasAnyAuthority('inventory:counter_count', 'finance:shifts_supervisor') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')";

    private final CounterCountService counts;
    private final WarehouseService warehouses;
    private final ShiftCounterAccess shifts;

    CounterCountController(CounterCountService counts, WarehouseService warehouses, ShiftCounterAccess shifts) {
        this.counts = counts;
        this.warehouses = warehouses;
        this.shifts = shifts;
    }

    @GetMapping("/{shiftId}")
    @PreAuthorize(MAY_SEE)
    CounterCountResponse get(@PathVariable UUID shiftId) {
        return toResponse(shifts.accessTo(shiftId));
    }

    @PutMapping("/{shiftId}/verification")
    @PreAuthorize(MAY_COUNT)
    CounterCountResponse verify(@PathVariable UUID shiftId, @Valid @RequestBody CounterCountRequest request) {
        ShiftForCounterDto shift = operable(shiftId);
        if (!"OPEN".equals(shift.status())) {
            throw new BusinessRuleException("El mostrador se verifica con el turno abierto");
        }
        counts.verify(tenant(), shiftId, quantities(request), TenantContextHolder.getUserId());
        return toResponse(shift);
    }

    /** Avance del conteo de cierre, o su corrección cuando el mostrador se devolvió. */
    @PutMapping("/{shiftId}/count")
    @PreAuthorize(MAY_COUNT)
    CounterCountResponse saveCount(@PathVariable UUID shiftId, @Valid @RequestBody CounterCountRequest request) {
        ShiftForCounterDto shift = operable(shiftId);
        boolean correcting = "RETURNED".equals(shift.status()) && "RETURNED".equals(shift.counterStatus());
        if (!"CLOSING".equals(shift.status()) && !correcting) {
            throw new BusinessRuleException("Inicia el cierre del turno para contar el mostrador");
        }
        Map<UUID, String> reasons = new LinkedHashMap<>();
        request.lines().stream()
            .filter(line -> line.zeroReason() != null)
            .forEach(line -> reasons.put(line.itemId(), line.zeroReason()));
        counts.saveCount(tenant(), shiftId, quantities(request), reasons);
        return toResponse(shift);
    }

    private ShiftForCounterDto operable(UUID shiftId) {
        ShiftForCounterDto shift = shifts.accessTo(shiftId);
        if (!shift.mayOperate()) {
            throw new UnauthorizedOperationException("No puedes contar el mostrador de este turno");
        }
        return shift;
    }

    private static Map<UUID, BigDecimal> quantities(CounterCountRequest request) {
        Map<UUID, BigDecimal> quantities = new LinkedHashMap<>();
        request.lines().forEach(line -> quantities.put(line.itemId(), line.quantity()));
        return quantities;
    }

    private static UUID tenant() {
        return TenantContextHolder.getRequiredTenantId();
    }

    /**
     * Conteo ciego: durante el cierre no se envían las cantidades de apertura ni lo esperado, que aparecen al
     * confirmar.
     */
    private CounterCountResponse toResponse(ShiftForCounterDto shift) {
        CounterCount count = counts.current(tenant(), shift.shiftId());
        boolean open = "OPEN".equals(shift.status());
        boolean counted = count.confirmedAt() != null && !open && !"CLOSING".equals(shift.status());
        Map<UUID, BigDecimal> onHand = open ? counts.onHand(count) : Map.of();
        Map<UUID, CounterStock.Product> products = counts.products(count);

        return new CounterCountResponse(
            shift.shiftId(),
            warehouses.get(count.tenantId(), count.warehouseId()).name(),
            shift.status(),
            count.verifiedAt(),
            count.lines().stream()
                .filter(line -> products.containsKey(line.itemId()))
                .map(line -> toLine(line, products.get(line.itemId()), count, open, counted, onHand))
                .sorted(Comparator.comparing(CounterCountResponse.Line::name, String.CASE_INSENSITIVE_ORDER))
                .toList(),
            shifts.requestsOf(shift.shiftId(), "WAREHOUSE_EXTRACTION").stream()
                .map(CounterCountController::toExtraction)
                .toList());
    }

    private static CounterCountResponse.Extraction toExtraction(ShiftAuthorizationDto request) {
        Object lines = request.payload() == null ? null : request.payload().get("lines");
        return new CounterCountResponse.Extraction(
            request.id(),
            request.status(),
            request.requestedByName(),
            request.decidedByName(),
            request.createdAt(),
            request.justification(),
            lines instanceof List<?> list ? list : List.of());
    }

    private static CounterCountResponse.Line toLine(
        CounterLine line,
        CounterStock.Product product,
        CounterCount count,
        boolean open,
        boolean counted,
        Map<UUID, BigDecimal> onHand
    ) {
        BigDecimal opening = null;
        if (counted || (open && count.verifiedAt() != null)) {
            opening = line.opening();
        } else if (open) {
            // Por verificar: lo que debería haber ahora.
            opening = line.baseline()
                .add(onHand.getOrDefault(line.itemId(), BigDecimal.ZERO))
                .subtract(line.systemAtOpen());
        }
        return new CounterCountResponse.Line(
            line.itemId(),
            product.code(),
            product.name(),
            product.unit(),
            opening,
            count.verifiedAt() != null && (open || counted) ? line.openingDifference() : null,
            open ? null : line.closingCounted(),
            open ? null : line.zeroReason(),
            counted ? line.expected() : null,
            counted ? line.difference() : null);
    }
}
