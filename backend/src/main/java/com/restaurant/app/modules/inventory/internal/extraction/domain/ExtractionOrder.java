package com.restaurant.app.modules.inventory.internal.extraction.domain;

import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.ValidationException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Lo que se pide sacar de un almacén hacia el mostrador: nunca más de lo que hay. */
public record ExtractionOrder(UUID sourceWarehouseId, String sourceName, List<Line> lines) {

    public record Line(UUID itemId, String name, String unit, BigDecimal quantity) {}

    /** Lo que el almacén tiene de un producto. */
    public record Available(String name, String unit, BigDecimal quantity) {}

    public static ExtractionOrder request(
        UUID sourceWarehouseId, String sourceName, Map<UUID, BigDecimal> wanted, Map<UUID, Available> stored
    ) {
        if (wanted.isEmpty()) {
            throw new ValidationException("Indica al menos un producto");
        }
        List<Line> lines = new ArrayList<>();
        wanted.forEach((itemId, quantity) -> {
            if (quantity == null || quantity.signum() <= 0) {
                throw new ValidationException("Cada producto necesita una cantidad mayor que cero");
            }
            Available available = stored.get(itemId);
            if (available == null || available.quantity().compareTo(quantity) < 0) {
                String product = available == null ? "ese producto" : available.name();
                throw new BusinessRuleException("No hay suficiente " + product + " en " + sourceName);
            }
            lines.add(new Line(itemId, available.name(), available.unit(), quantity));
        });
        return new ExtractionOrder(sourceWarehouseId, sourceName, lines);
    }

    public static ExtractionOrder fromData(Map<String, Object> data) {
        List<Line> lines = new ArrayList<>();
        for (Object entry : (List<?>) data.getOrDefault("lines", List.of())) {
            Map<?, ?> line = (Map<?, ?>) entry;
            lines.add(new Line(
                UUID.fromString(String.valueOf(line.get("itemId"))),
                String.valueOf(line.get("name")),
                String.valueOf(line.get("unit")),
                new BigDecimal(String.valueOf(line.get("quantity")))));
        }
        return new ExtractionOrder(
            UUID.fromString(String.valueOf(data.get("sourceWarehouseId"))),
            String.valueOf(data.get("sourceName")),
            lines);
    }

    public Map<String, Object> toData() {
        List<Map<String, Object>> entries = lines.stream()
            .map(line -> {
                Map<String, Object> entry = new LinkedHashMap<>();
                entry.put("itemId", line.itemId().toString());
                entry.put("name", line.name());
                entry.put("unit", line.unit());
                entry.put("quantity", line.quantity());
                return entry;
            })
            .toList();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("sourceWarehouseId", sourceWarehouseId.toString());
        data.put("sourceName", sourceName);
        data.put("lines", entries);
        return data;
    }
}
