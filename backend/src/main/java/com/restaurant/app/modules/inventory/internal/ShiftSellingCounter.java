package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.finance.api.SellingCounters;
import java.util.UUID;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/** El puesto propio desde el que vende un turno; nulo si se vende desde el principal. */
@Component
class ShiftSellingCounter {

    private final ObjectProvider<SellingCounters> sellers;

    ShiftSellingCounter(ObjectProvider<SellingCounters> sellers) {
        this.sellers = sellers;
    }

    UUID ofShift(UUID tenantId, UUID shiftId) {
        SellingCounters port = sellers.getIfAvailable();
        return port == null || shiftId == null ? null : port.ofShift(tenantId, shiftId).orElse(null);
    }

    UUID ofCurrentUser(UUID tenantId, UUID branchId) {
        SellingCounters port = sellers.getIfAvailable();
        UUID userId = TenantContextHolder.getUserId();
        return port == null || userId == null ? null : port.ofSeller(tenantId, branchId, userId).orElse(null);
    }
}
