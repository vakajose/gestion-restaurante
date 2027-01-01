package com.restaurant.app.modules.finance.internal.infrastructure;

import com.restaurant.app.modules.catalog.api.BranchServiceSessionDto;
import com.restaurant.app.modules.catalog.api.ConfigureServiceSessionRequest;
import com.restaurant.app.modules.catalog.api.DailyMenuPublicApi;
import com.restaurant.app.modules.finance.api.OpenShiftRequest;
import com.restaurant.app.modules.finance.api.ServiceSessionAccess;
import com.restaurant.app.modules.finance.internal.application.ServiceSessions;
import com.restaurant.app.modules.finance.internal.domain.CashShift;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
class CatalogServiceSessions implements ServiceSessions, ServiceSessionAccess {

    private final DailyMenuPublicApi dailyMenu;

    CatalogServiceSessions(DailyMenuPublicApi dailyMenu) {
        this.dailyMenu = dailyMenu;
    }

    @Override
    public boolean isOpen(UUID tenantId, UUID branchId, UUID serviceSessionId) {
        return dailyMenu.findServiceSession(tenantId, serviceSessionId)
            .filter(session -> session.branchId().equals(branchId) && session.closedAt() == null)
            .isPresent();
    }

    @Override
    public Optional<UUID> attach(CashShift shift, OpenShiftRequest request, boolean fullCatalogByDefault) {
        return Optional.ofNullable(dailyMenu.attachCashShiftToServiceSession(
            shift.tenantId(),
            shift.branchId(),
            shift.id(),
            request.menuTemplateId(),
            request.customQuotas(),
            shift.openedBy(),
            fullCatalogByDefault
        )).map(BranchServiceSessionDto::id);
    }

    @Override
    public List<BranchServiceSessionDto> list(UUID tenantId, UUID branchId, int limit) {
        return dailyMenu.listServiceSessions(tenantId, branchId, limit);
    }

    @Override
    public Optional<BranchServiceSessionDto> find(UUID tenantId, UUID sessionId) {
        return dailyMenu.findServiceSession(tenantId, sessionId);
    }

    @Override
    public BranchServiceSessionDto configure(UUID tenantId, UUID userId, ConfigureServiceSessionRequest request) {
        return dailyMenu.configureServiceSession(tenantId, userId, request);
    }

    @Override
    public BranchServiceSessionDto close(UUID tenantId, UUID sessionId) {
        return dailyMenu.closeServiceSession(tenantId, sessionId);
    }
}
