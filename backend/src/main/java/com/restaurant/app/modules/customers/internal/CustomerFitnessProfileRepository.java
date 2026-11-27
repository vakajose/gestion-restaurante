package com.restaurant.app.modules.customers.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface CustomerFitnessProfileRepository extends JpaRepository<CustomerFitnessProfile, UUID> {

    Optional<CustomerFitnessProfile> findByCustomerIdAndTenantId(UUID customerId, UUID tenantId);

    List<CustomerFitnessProfile> findByTenantIdAndCustomerIdIn(UUID tenantId, Collection<UUID> customerIds);
}
