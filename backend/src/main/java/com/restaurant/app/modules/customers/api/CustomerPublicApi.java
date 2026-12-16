package com.restaurant.app.modules.customers.api;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CustomerPublicApi {

    Optional<CustomerDto> findById(UUID tenantId, UUID customerId);

    default Optional<CustomerDto> findActiveById(UUID tenantId, UUID customerId) {
        return findById(tenantId, customerId);
    }

    Optional<CustomerDto> findByDocumentNumber(UUID tenantId, String documentNumber);

    List<CustomerDto> findAllByIds(UUID tenantId, Collection<UUID> customerIds);

    List<CustomerDirectoryItemDto> listActiveDirectory(UUID tenantId);
}
