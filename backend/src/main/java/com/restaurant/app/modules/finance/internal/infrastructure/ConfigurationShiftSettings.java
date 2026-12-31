package com.restaurant.app.modules.finance.internal.infrastructure;

import com.restaurant.app.modules.company.api.BranchPublicApi;
import com.restaurant.app.modules.configuration.api.ConfigurationPublicApi;
import com.restaurant.app.modules.configuration.api.SystemParameter;
import com.restaurant.app.modules.finance.internal.application.ShiftSettings;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.ZoneId;
import java.util.UUID;
import java.util.function.Supplier;

@Component
class ConfigurationShiftSettings implements ShiftSettings {

    private static final Logger log = LoggerFactory.getLogger(ConfigurationShiftSettings.class);
    private static final String DEFAULT_TIMEZONE = "America/La_Paz";

    private final ConfigurationPublicApi configuration;
    private final BranchPublicApi branches;

    ConfigurationShiftSettings(ConfigurationPublicApi configuration, BranchPublicApi branches) {
        this.configuration = configuration;
        this.branches = branches;
    }

    @Override
    public boolean onlySupervisorsOpen(UUID tenantId, UUID branchId) {
        return "SUPERVISOR_ONLY".equalsIgnoreCase(readOr("ALL_AUTHORIZED", () ->
            configuration.getString(SystemParameter.FINANCE_SHIFT_OPENING_POLICY, branchId, tenantId)));
    }

    @Override
    public boolean oneShiftPerCashier(UUID tenantId, UUID branchId) {
        return "INDIVIDUAL_PER_CASHIER".equalsIgnoreCase(readOr("SINGLE_PER_BRANCH", () ->
            configuration.getString(SystemParameter.FINANCE_SHIFT_CONCURRENCY_MODE, branchId, tenantId)));
    }

    @Override
    public boolean opensFullCatalogByDefault(UUID tenantId, UUID branchId) {
        return readOr(true, () ->
            configuration.getBoolean(SystemParameter.FINANCE_AUTO_OPEN_FULL_CATALOG_SESSION, branchId, tenantId));
    }

    @Override
    public boolean allowsSelfApproval(UUID tenantId, UUID branchId) {
        return readOr(false, () ->
            configuration.getBoolean(SystemParameter.FINANCE_EXPENSE_ALLOW_SELF_APPROVAL, branchId, tenantId));
    }

    @Override
    public ZoneId timezoneOf(UUID branchId) {
        String timezone = branchId == null ? null : readOr(null, () -> branches.getBranchTimezone(branchId));
        return ZoneId.of(timezone == null || timezone.isBlank() ? DEFAULT_TIMEZONE : timezone);
    }

    private static <T> T readOr(T fallback, Supplier<T> setting) {
        try {
            return setting.get();
        } catch (RuntimeException e) {
            log.warn("No se pudo leer la configuración de caja; se usa el valor por defecto", e);
            return fallback;
        }
    }
}
