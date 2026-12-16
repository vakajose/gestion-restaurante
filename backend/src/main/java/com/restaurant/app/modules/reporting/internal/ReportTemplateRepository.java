package com.restaurant.app.modules.reporting.internal;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
interface ReportTemplateRepository extends JpaRepository<ReportTemplateEntity, UUID> {

    @Query("""
        SELECT t FROM ReportTemplateEntity t
        WHERE t.deletedAt IS NULL
          AND (t.tenantId = :tenantId OR (t.tenantId IS NULL AND t.isSystemPreset = true))
          AND (:moduleCode IS NULL OR t.moduleCode = :moduleCode)
          AND (:reportType IS NULL OR t.reportType = :reportType)
        ORDER BY t.isSystemPreset DESC, t.name ASC
    """)
    List<ReportTemplateEntity> findAvailableTemplates(
        @Param("tenantId") UUID tenantId,
        @Param("moduleCode") String moduleCode,
        @Param("reportType") String reportType
    );

    Optional<ReportTemplateEntity> findFirstByIsSystemPresetTrueAndModuleCodeAndReportTypeAndIsActiveTrueAndDeletedAtIsNullOrderByCodeAsc(
        String moduleCode,
        String reportType
    );

    Optional<ReportTemplateEntity> findFirstByIsSystemPresetTrueAndModuleCodeAndIsActiveTrueAndDeletedAtIsNullOrderByCodeAsc(
        String moduleCode
    );

    boolean existsByTenantIdAndCodeAndDeletedAtIsNull(UUID tenantId, String code);

    Optional<ReportTemplateEntity> findByIdAndTenantIdAndDeletedAtIsNull(UUID id, UUID tenantId);

    List<ReportTemplateEntity> findByTenantIdAndDeletedAtIsNotNullOrderByDeletedAtDesc(UUID tenantId);

    Optional<ReportTemplateEntity> findByIdAndTenantIdAndDeletedAtIsNotNull(UUID id, UUID tenantId);
}
