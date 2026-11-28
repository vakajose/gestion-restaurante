package com.restaurant.app.modules.subscriptions.api;

import java.util.List;
import java.util.UUID;

public interface SubscriptionPublicApi {

    List<CustomerSubscriptionDto> listCustomerSubscriptions(UUID tenantId, UUID customerId);
}
