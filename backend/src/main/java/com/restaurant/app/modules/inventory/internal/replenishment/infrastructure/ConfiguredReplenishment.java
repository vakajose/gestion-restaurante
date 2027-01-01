package com.restaurant.app.modules.inventory.internal.replenishment.infrastructure;

import com.restaurant.app.modules.configuration.api.ConfigurationPublicApi;
import com.restaurant.app.modules.configuration.api.SystemParameter;
import com.restaurant.app.modules.inventory.internal.replenishment.application.ReplenishmentSettings;
import com.restaurant.app.modules.inventory.internal.replenishment.domain.InitialStockMode;
import java.util.Arrays;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
class ConfiguredReplenishment implements ReplenishmentSettings {

    private final ConfigurationPublicApi configuration;

    ConfiguredReplenishment(ConfigurationPublicApi configuration) {
        this.configuration = configuration;
    }

    @Override
    public InitialStockMode mode(UUID tenantId, UUID branchId) {
        String value = configuration.getString(SystemParameter.INVENTORY_COUNTER_INITIAL_STOCK, branchId, tenantId);
        return Arrays.stream(InitialStockMode.values())
            .filter(mode -> mode.name().equalsIgnoreCase(value))
            .findFirst()
            .orElse(InitialStockMode.LAST_CLOSE);
    }

    @Override
    public int summaryThreshold(UUID tenantId, UUID branchId) {
        return configuration.getInt(
            SystemParameter.INVENTORY_REPLENISHMENT_SUMMARY_THRESHOLD, branchId, tenantId);
    }
}
