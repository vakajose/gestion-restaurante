package com.restaurant.app.modules.inventory.internal.countercount.domain;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Un producto del mostrador durante un turno.
 *
 * @param systemAtOpen   stock registrado al abrir
 * @param pendingAtOpen  corrección de un conteo anterior todavía sin consolidar
 * @param openingCounted lo verificado al abrir, llevado a ese momento
 * @param expected       lo esperado al confirmar el cierre
 * @param systemAtClose  stock registrado al confirmar el cierre
 * @param adjusted       ajuste ya aplicado al inventario
 * @param covered        un conteo posterior ya corrigió el stock
 */
public record CounterLine(
    UUID itemId,
    BigDecimal systemAtOpen,
    BigDecimal pendingAtOpen,
    BigDecimal openingCounted,
    BigDecimal closingCounted,
    String zeroReason,
    BigDecimal expected,
    BigDecimal systemAtClose,
    BigDecimal adjusted,
    boolean covered
) {

    static CounterLine opened(UUID itemId, BigDecimal systemAtOpen, BigDecimal pendingAtOpen) {
        return new CounterLine(
            itemId, systemAtOpen, pendingAtOpen, null, null, null, null, null, BigDecimal.ZERO, false);
    }

    /** Lo que debería haber en el mostrador al abrir. */
    public BigDecimal baseline() {
        return systemAtOpen.add(pendingAtOpen);
    }

    public BigDecimal opening() {
        return openingCounted != null ? openingCounted : baseline();
    }

    /** Se anota desde el inicio y no se carga al turno. */
    public BigDecimal openingDifference() {
        return openingCounted == null ? BigDecimal.ZERO : openingCounted.subtract(baseline());
    }

    /** Vacía hasta confirmar el cierre: el conteo es ciego. */
    public BigDecimal difference() {
        return expected == null || closingCounted == null ? null : closingCounted.subtract(expected);
    }

    /** Lo que falta sumar al inventario para que coincida con lo contado. */
    public BigDecimal pendingCorrection() {
        return covered || systemAtClose == null || closingCounted == null
            ? BigDecimal.ZERO
            : closingCounted.subtract(systemAtClose).subtract(adjusted);
    }

    CounterLine verified(BigDecimal atOpening) {
        return new CounterLine(
            itemId, systemAtOpen, pendingAtOpen, atOpening, closingCounted, zeroReason, expected, systemAtClose,
            adjusted, covered);
    }

    CounterLine counted(BigDecimal quantity, String reason) {
        return new CounterLine(
            itemId, systemAtOpen, pendingAtOpen, openingCounted, quantity, reason, expected, systemAtClose,
            adjusted, covered);
    }

    CounterLine expecting(BigDecimal systemNow) {
        return withTotals(opening().add(systemNow).subtract(systemAtOpen), systemNow);
    }

    CounterLine sold(BigDecimal quantity) {
        return withTotals(expected.subtract(quantity), systemAtClose.subtract(quantity));
    }

    /** Un ajuste de otro conteo pasa de pendiente a registrado: ni se vendió ni entró mercadería. */
    CounterLine absorbed(BigDecimal delta) {
        return new CounterLine(
            itemId, systemAtOpen.add(delta), pendingAtOpen.subtract(delta), openingCounted, closingCounted,
            zeroReason, expected, systemAtClose == null ? null : systemAtClose.add(delta), adjusted, covered);
    }

    CounterLine applied(BigDecimal delta) {
        return new CounterLine(
            itemId, systemAtOpen, pendingAtOpen, openingCounted, closingCounted, zeroReason, expected,
            systemAtClose, adjusted.add(delta), covered);
    }

    CounterLine coveredByLaterCount() {
        return new CounterLine(
            itemId, systemAtOpen, pendingAtOpen, openingCounted, closingCounted, zeroReason, expected,
            systemAtClose, adjusted, true);
    }

    private CounterLine withTotals(BigDecimal newExpected, BigDecimal newSystemAtClose) {
        return new CounterLine(
            itemId, systemAtOpen, pendingAtOpen, openingCounted, closingCounted, zeroReason, newExpected,
            newSystemAtClose, adjusted, covered);
    }
}
