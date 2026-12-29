package com.restaurant.app.modules.reporting.internal;

import com.restaurant.app.core.lifecycle.api.LifecycleEntityType;
import com.restaurant.app.core.lifecycle.api.RecycleBinContributor;
import com.restaurant.app.core.lifecycle.api.RecycleBinItemDto;
import com.restaurant.app.core.lifecycle.api.RecycleBinModule;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Component
class ReportingRecycleBinContributor implements RecycleBinContributor {

    private static final Set<LifecycleEntityType> SUPPORTED_TYPES = EnumSet.of(LifecycleEntityType.REPORT_TEMPLATE);

    private final ReportingServiceImpl reportingService;

    ReportingRecycleBinContributor(ReportingServiceImpl reportingService) {
        this.reportingService = reportingService;
    }

    @Override
    public RecycleBinModule module() {
        return RecycleBinModule.REPORTING;
    }

    @Override
    public Set<LifecycleEntityType> supportedTypes() {
        return SUPPORTED_TYPES;
    }

    @Override
    @Transactional(readOnly = true)
    public List<RecycleBinItemDto> listArchived(UUID tenantId, LifecycleEntityType typeFilter, String query) {
        if (typeFilter != null && !SUPPORTED_TYPES.contains(typeFilter)) {
            return List.of();
        }
        String q = query != null ? query.trim().toLowerCase(Locale.ROOT) : "";
        return reportingService.listArchivedTemplates(tenantId).stream()
            .filter(t -> q.isEmpty()
                || (t.getName() != null && t.getName().toLowerCase(Locale.ROOT).contains(q))
                || (t.getCode() != null && t.getCode().toLowerCase(Locale.ROOT).contains(q)))
            .map(t -> {
                Optional<String> conflict = reportingService.findTemplateRestoreConflictReason(tenantId, t.getId());
                return new RecycleBinItemDto(
                    RecycleBinModule.REPORTING,
                    RecycleBinModule.REPORTING.displayName(),
                    LifecycleEntityType.REPORT_TEMPLATE,
                    "Plantilla de Impresión",
                    t.getId(),
                    t.getCode(),
                    t.getName(),
                    t.getModuleCode() + " / " + t.getReportType(),
                    t.getDeletedAt(),
                    t.getDeletedBy(),
                    null,
                    conflict.isEmpty(),
                    conflict.orElse(null)
                );
            })
            .toList();
    }

    @Override
    @Transactional
    public void restore(UUID tenantId, UUID actorId, String actorUsername, LifecycleEntityType entityType, UUID entityId) {
        if (entityType != LifecycleEntityType.REPORT_TEMPLATE) {
            throw new IllegalArgumentException("Tipo no soportado en Papelera de Reportería: " + entityType);
        }
        reportingService.restoreTemplate(tenantId, entityId);
    }
}
