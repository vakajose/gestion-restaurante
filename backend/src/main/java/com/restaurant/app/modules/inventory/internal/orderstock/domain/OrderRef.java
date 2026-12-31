package com.restaurant.app.modules.inventory.internal.orderstock.domain;

import java.util.UUID;

public record OrderRef(UUID tenantId, UUID branchId, UUID orderId, String ticketNumber) {
}
