package com.restaurant.app.modules.inventory.internal.replenishment.infrastructure;

import com.restaurant.app.modules.finance.api.ServiceSessionAccess;
import com.restaurant.app.modules.inventory.internal.replenishment.application.SessionDirectory;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
class FinanceSessionDirectory implements SessionDirectory {

    private final ServiceSessionAccess sessions;

    FinanceSessionDirectory(ServiceSessionAccess sessions) {
        this.sessions = sessions;
    }

    @Override
    public boolean isOpen(UUID tenantId, UUID branchId, UUID serviceSessionId) {
        return sessions.isOpen(tenantId, branchId, serviceSessionId);
    }
}
