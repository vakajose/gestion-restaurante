package com.restaurant.app.modules.inventory.internal.countercount.domain;

import com.restaurant.app.core.common.exception.BusinessRuleException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.UnaryOperator;

/**
 * Conteo del mostrador de un turno: verificación al abrir, conteo ciego al cerrar y ajuste al consolidar.
 */
public final class CounterCount {

    /** Estado completo, para guardar el conteo y volver a cargarlo. */
    public record Snapshot(
        UUID id,
        UUID tenantId,
        UUID branchId,
        UUID warehouseId,
        UUID shiftId,
        CounterCountStatus status,
        Instant openedAt,
        Instant verifiedAt,
        UUID verifiedBy,
        Instant confirmedAt,
        List<CounterLine> lines
    ) {
        public Snapshot {
            lines = List.copyOf(lines);
        }
    }

    private final UUID id;
    private final UUID tenantId;
    private final UUID branchId;
    private final UUID warehouseId;
    private final UUID shiftId;
    private final Instant openedAt;
    private CounterCountStatus status;
    private Instant verifiedAt;
    private UUID verifiedBy;
    private Instant confirmedAt;
    private final Map<UUID, CounterLine> lines = new LinkedHashMap<>();

    private CounterCount(Snapshot state) {
        this.id = state.id();
        this.tenantId = state.tenantId();
        this.branchId = state.branchId();
        this.warehouseId = state.warehouseId();
        this.shiftId = state.shiftId();
        this.status = state.status();
        this.openedAt = state.openedAt();
        this.verifiedAt = state.verifiedAt();
        this.verifiedBy = state.verifiedBy();
        this.confirmedAt = state.confirmedAt();
        state.lines().forEach(line -> lines.put(line.itemId(), line));
    }

    /**
     * @param stock   lo registrado en el mostrador al abrir
     * @param pending correcciones de un conteo anterior sin consolidar
     */
    public static CounterCount open(
        UUID tenantId,
        UUID branchId,
        UUID warehouseId,
        UUID shiftId,
        Instant now,
        Map<UUID, BigDecimal> stock,
        Map<UUID, BigDecimal> pending
    ) {
        CounterCount count = new CounterCount(new Snapshot(
            null, tenantId, branchId, warehouseId, shiftId, CounterCountStatus.OPEN, now, null, null, null,
            List.of()));
        stock.forEach((itemId, quantity) -> count.lines.put(
            itemId, CounterLine.opened(itemId, quantity, pending.getOrDefault(itemId, BigDecimal.ZERO))));
        return count;
    }

    public static CounterCount restore(Snapshot state) {
        return new CounterCount(state);
    }

    public Snapshot snapshot() {
        return new Snapshot(
            id, tenantId, branchId, warehouseId, shiftId, status, openedAt, verifiedAt, verifiedBy, confirmedAt,
            lines());
    }

    /** Producto que llegó al mostrador después de abrir. */
    public void include(UUID itemId) {
        if (status == CounterCountStatus.OPEN) {
            lines.putIfAbsent(itemId, CounterLine.opened(itemId, BigDecimal.ZERO, BigDecimal.ZERO));
        }
    }

    /**
     * Una sola vez: volver a verificar permitiría tapar faltantes del turno.
     *
     * @param systemNow stock registrado al verificar; lo movido desde la apertura se descuenta de lo anotado
     */
    public void verify(Map<UUID, BigDecimal> counted, Map<UUID, BigDecimal> systemNow, UUID userId, Instant now) {
        if (status != CounterCountStatus.OPEN || verifiedAt != null) {
            throw new BusinessRuleException("El mostrador de este turno ya se verificó");
        }
        counted.forEach((itemId, quantity) -> {
            requireQuantity(quantity);
            change(itemId, line -> line.verified(
                quantity.subtract(systemNow.getOrDefault(itemId, BigDecimal.ZERO).subtract(line.systemAtOpen()))));
        });
        verifiedAt = now;
        verifiedBy = userId;
    }

    /** Guarda el avance o la corrección; los productos no incluidos conservan lo anotado. */
    public void saveCount(Map<UUID, BigDecimal> counted, Map<UUID, String> zeroReasons) {
        if (status != CounterCountStatus.OPEN && status != CounterCountStatus.RETURNED) {
            throw new BusinessRuleException("El conteo del mostrador ya está confirmado");
        }
        counted.forEach((itemId, quantity) -> {
            if (quantity != null) {
                requireQuantity(quantity);
            }
            String reason = zeroReasons.get(itemId);
            boolean zero = quantity != null && quantity.signum() == 0;
            change(itemId, line -> line.counted(quantity, zero && reason != null && !reason.isBlank()
                ? reason.trim()
                : null));
        });
    }

    /** Fija lo esperado la primera vez; una corrección posterior no vuelve a calcularlo. */
    public void confirm(Map<UUID, BigDecimal> systemNow, Instant now) {
        if (status != CounterCountStatus.OPEN && status != CounterCountStatus.RETURNED) {
            throw new BusinessRuleException("El conteo del mostrador ya está confirmado");
        }
        long missing = lines.values().stream().filter(line -> line.closingCounted() == null).count();
        if (missing > 0) {
            throw new BusinessRuleException(
                "Faltan " + missing + " productos del mostrador por contar");
        }
        boolean unexplainedZero = lines.values().stream()
            .anyMatch(line -> line.closingCounted().signum() == 0 && line.zeroReason() == null);
        if (unexplainedZero) {
            throw new BusinessRuleException("Explica por qué anotaste 0 en cada producto del mostrador");
        }
        if (confirmedAt == null) {
            lines.replaceAll((itemId, line) ->
                line.expecting(systemNow.getOrDefault(itemId, BigDecimal.ZERO)));
            confirmedAt = now;
        }
        status = CounterCountStatus.CONFIRMED;
    }

    public void discardClosingCount() {
        if (status == CounterCountStatus.OPEN) {
            lines.replaceAll((itemId, line) -> line.counted(null, null));
        }
    }

    public void returnForCorrection() {
        if (status != CounterCountStatus.CONFIRMED && status != CounterCountStatus.SETTLED) {
            throw new BusinessRuleException("Solo se puede devolver un conteo confirmado");
        }
        status = CounterCountStatus.RETURNED;
    }

    /** Venta de este turno que se descontó después de confirmar el conteo. */
    public void recordLateSale(UUID itemId, BigDecimal quantity) {
        if (confirmedAt != null && status != CounterCountStatus.SETTLED && lines.containsKey(itemId)) {
            change(itemId, line -> line.sold(quantity));
        }
    }

    /** Devuelve lo que hay que sumar al inventario, por producto, y lo deja anotado como aplicado. */
    public Map<UUID, BigDecimal> settle() {
        if (status != CounterCountStatus.CONFIRMED && status != CounterCountStatus.SETTLED) {
            throw new BusinessRuleException("El conteo del mostrador no está confirmado");
        }
        Map<UUID, BigDecimal> adjustments = pendingCorrections();
        adjustments.forEach((itemId, delta) -> change(itemId, line -> line.applied(delta)));
        status = CounterCountStatus.SETTLED;
        return adjustments;
    }

    /** Correcciones todavía sin aplicar al inventario. */
    public Map<UUID, BigDecimal> pendingCorrections() {
        Map<UUID, BigDecimal> pending = new LinkedHashMap<>();
        lines.values().forEach(line -> {
            BigDecimal correction = line.pendingCorrection();
            if (correction.signum() != 0) {
                pending.put(line.itemId(), correction);
            }
        });
        return pending;
    }

    /** Otro turno ajustó el inventario del mismo mostrador. */
    public void absorbAdjustment(UUID itemId, BigDecimal delta) {
        if (lines.containsKey(itemId)) {
            change(itemId, line -> line.absorbed(delta));
        }
    }

    /** Un conteo posterior ya dejó el stock de este producto como está en la realidad. */
    public void cover(UUID itemId) {
        if (lines.containsKey(itemId)) {
            change(itemId, CounterLine::coveredByLaterCount);
        }
    }

    public int productsWithDifference() {
        return (int) lines.values().stream()
            .map(CounterLine::difference)
            .filter(difference -> difference != null && difference.signum() != 0)
            .count();
    }

    private void change(UUID itemId, UnaryOperator<CounterLine> change) {
        CounterLine line = lines.get(itemId);
        if (line == null) {
            throw new BusinessRuleException("El producto no está en el mostrador de este turno");
        }
        lines.put(itemId, change.apply(line));
    }

    private static void requireQuantity(BigDecimal quantity) {
        if (quantity == null || quantity.signum() < 0) {
            throw new BusinessRuleException("La cantidad contada no puede ser negativa");
        }
    }

    public CounterLine line(UUID itemId) {
        return lines.get(itemId);
    }

    public List<CounterLine> lines() {
        return List.copyOf(lines.values());
    }

    public UUID id() {
        return id;
    }

    public UUID tenantId() {
        return tenantId;
    }

    public UUID branchId() {
        return branchId;
    }

    public UUID warehouseId() {
        return warehouseId;
    }

    public UUID shiftId() {
        return shiftId;
    }

    public CounterCountStatus status() {
        return status;
    }

    public Instant openedAt() {
        return openedAt;
    }

    public Instant verifiedAt() {
        return verifiedAt;
    }

    public Instant confirmedAt() {
        return confirmedAt;
    }
}
