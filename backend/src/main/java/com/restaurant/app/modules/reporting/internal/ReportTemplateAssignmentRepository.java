package com.restaurant.app.modules.reporting.internal;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
interface ReportTemplateAssignmentRepository extends JpaRepository<ReportTemplateAssignmentEntity, UUID> {

    Optional<ReportTemplateAssignmentEntity> findByTenantIdAndBranchIdAndModuleCodeAndReportType(
        UUID tenantId,
        UUID branchId,
        String moduleCode,
        String reportType
    );

    Optional<ReportTemplateAssignmentEntity> findByTenantIdAndBranchIdIsNullAndModuleCodeAndReportType(
        UUID tenantId,
        String moduleCode,
        String reportType
    );

    @Query("""
        SELECT a FROM ReportTemplateAssignmentEntity a
        WHERE a.tenantId = :tenantId
          AND a.template.deletedAt IS NULL
          AND (:branchId IS NULL OR a.branchId = :branchId OR a.branchId IS NULL)
        ORDER BY a.updatedAt DESC
    """)
    List<ReportTemplateAssignmentEntity> findAssignments(
        @Param("tenantId") UUID tenantId,
        @Param("branchId") UUID branchId
    );

    @Query("""
        SELECT a FROM ReportTemplateAssignmentEntity a
        WHERE a.tenantId = :tenantId
          AND a.template.id = :templateId
        ORDER BY a.updatedAt DESC
    """)
    List<ReportTemplateAssignmentEntity> findByTenantIdAndTemplateId(
        @Param("tenantId") UUID tenantId,
        @Param("templateId") UUID templateId
    );
}
