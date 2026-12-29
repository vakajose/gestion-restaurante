package com.restaurant.app.modules.company.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

interface ProgramPermissionRepository extends JpaRepository<ProgramPermission, ProgramPermission.Pk> {

    List<ProgramPermission> findByProgramCodeIn(Collection<String> programCodes);
}
