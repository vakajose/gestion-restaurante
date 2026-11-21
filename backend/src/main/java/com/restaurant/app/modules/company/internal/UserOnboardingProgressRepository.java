package com.restaurant.app.modules.company.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

interface UserOnboardingProgressRepository extends JpaRepository<UserOnboardingProgress, UUID> {

    Optional<UserOnboardingProgress> findByTenantIdAndUserId(UUID tenantId, UUID userId);
}
