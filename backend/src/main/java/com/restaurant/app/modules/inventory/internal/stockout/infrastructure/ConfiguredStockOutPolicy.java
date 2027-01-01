package com.restaurant.app.modules.inventory.internal.stockout.infrastructure;

import com.restaurant.app.modules.configuration.api.ConfigurationPublicApi;
import com.restaurant.app.modules.configuration.api.SystemParameter;
import com.restaurant.app.modules.inventory.internal.stockout.application.StockOutPolicySource;
import com.restaurant.app.modules.inventory.internal.stockout.domain.StockOutPolicy;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
class ConfiguredStockOutPolicy implements StockOutPolicySource {

    private final ConfigurationPublicApi configuration;

    ConfiguredStockOutPolicy(ConfigurationPublicApi configuration) {
        this.configuration = configuration;
    }

    @Override
    public StockOutPolicy generalPolicy(UUID tenantId, UUID branchId) {
        return StockOutPolicy.parse(
            configuration.getString(SystemParameter.INVENTORY_STOCKOUT_POLICY, branchId, tenantId));
    }
}
