package com.restaurant.app.modules.company.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

interface VerticalProfileConfigRepository extends JpaRepository<VerticalProfileConfig, String> {

    List<VerticalProfileConfig> findAllByOrderBySortOrderAsc();
}
