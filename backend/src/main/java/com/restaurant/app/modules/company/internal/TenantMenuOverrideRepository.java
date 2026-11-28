package com.restaurant.app.modules.company.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

interface TenantMenuOverrideRepository extends JpaRepository<TenantMenuOverride, UUID> {
}
