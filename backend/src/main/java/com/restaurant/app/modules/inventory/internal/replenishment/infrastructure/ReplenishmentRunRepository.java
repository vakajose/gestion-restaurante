package com.restaurant.app.modules.inventory.internal.replenishment.infrastructure;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface ReplenishmentRunRepository extends JpaRepository<ReplenishmentRunEntity, UUID> {

    Optional<ReplenishmentRunEntity> findByServiceSessionIdAndTenantId(UUID serviceSessionId, UUID tenantId);
}
