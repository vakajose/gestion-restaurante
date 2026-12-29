package com.restaurant.app.modules.subscriptions.internal;

import com.restaurant.app.modules.subscriptions.api.AccessCredentialType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface AccessCredentialRepository extends JpaRepository<AccessCredential, UUID> {

    List<AccessCredential> findByTenantIdAndCustomerIdOrderByIsActiveDescIssuedAtDesc(UUID tenantId, UUID customerId);

    List<AccessCredential> findByTenantIdAndCustomerIdAndCredentialTypeAndIsActiveTrue(
        UUID tenantId,
        UUID customerId,
        AccessCredentialType credentialType
    );

    Optional<AccessCredential> findByTenantIdAndCredentialValueAndIsActiveTrue(UUID tenantId, String credentialValue);

    boolean existsByTenantIdAndCredentialValueAndIsActiveTrue(UUID tenantId, String credentialValue);

    List<AccessCredential> findByTenantIdAndCustomerIdAndIsActiveTrue(UUID tenantId, UUID customerId);

    long countByTenantIdAndCustomerIdAndIsActiveTrue(UUID tenantId, UUID customerId);
}
