package com.restaurant.app.modules.inventory.internal.replenishment.domain;

import java.util.List;
import java.util.UUID;

/** Foto de la sucursal al abrir la jornada; los almacenes se usan en el orden dado. */
public record StockSnapshot(UUID salesCounterId, List<CounterStockLevels> counters, List<SourceStock> sources) {}
