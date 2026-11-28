package com.restaurant.app.modules.company.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

interface VerticalProgramRepository extends JpaRepository<VerticalProgram, VerticalProgram.Pk> {

    List<VerticalProgram> findByVerticalCode(String verticalCode);

    void deleteByVerticalCode(String verticalCode);
}
