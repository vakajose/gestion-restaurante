package com.restaurant.app.modules.inventory.internal.warehouse.domain;

import java.math.BigDecimal;
import java.util.UUID;

public record TransferLine(UUID inventoryItemId, BigDecimal quantity) {
}
