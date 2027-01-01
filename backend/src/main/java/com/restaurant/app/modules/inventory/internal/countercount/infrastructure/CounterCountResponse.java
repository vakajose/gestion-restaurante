package com.restaurant.app.modules.inventory.internal.countercount.infrastructure;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Conteo del mostrador, sin costos. Lo que el conteo ciego no deja ver llega vacío.
 *
 * @param shiftStatus estado del turno
 * @param verifiedAt  cuándo se verificó al abrir
 */
record CounterCountResponse(
    UUID shiftId,
    String counterName,
    String shiftStatus,
    Instant verifiedAt,
    List<Line> lines,
    List<Extraction> extractions
) {
    /** Extracción pedida en el turno; solo las aprobadas suman a lo esperado. */
    record Extraction(
        UUID id,
        String status,
        String requestedByName,
        String decidedByName,
        Instant createdAt,
        String justification,
        List<?> lines
    ) {}

    record Line(
        UUID itemId,
        String code,
        String name,
        String unit,
        BigDecimal openingQuantity,
        BigDecimal openingDifference,
        BigDecimal countedQuantity,
        String zeroReason,
        BigDecimal expectedQuantity,
        BigDecimal difference
    ) {}
}
