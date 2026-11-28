package com.restaurant.app.modules.company.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

interface SystemProgramRepository extends JpaRepository<SystemProgram, String> {

    List<SystemProgram> findAllByOrderBySortOrderAscCodeAsc();
}
