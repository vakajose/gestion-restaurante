package com.restaurant.app.modules.reporting.internal;

import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.common.exception.ResourceConflictException;
import com.restaurant.app.modules.reporting.api.CreateReportTemplateRequest;
import com.restaurant.app.modules.reporting.api.ReportDocumentDefinitionDto;
import com.restaurant.app.modules.reporting.api.ReportTemplateAssignmentDto;
import com.restaurant.app.modules.reporting.api.ReportTemplateDto;
import com.restaurant.app.modules.reporting.api.SetTemplateAssignmentRequest;
import com.restaurant.app.modules.reporting.api.UpdateReportTemplateRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
@Transactional
class ReportingServiceImpl implements ReportingService {

    private final ReportTemplateRepository templateRepository;
    private final ReportTemplateAssignmentRepository assignmentRepository;

    ReportingServiceImpl(
        ReportTemplateRepository templateRepository,
        ReportTemplateAssignmentRepository assignmentRepository
    ) {
        this.templateRepository = templateRepository;
        this.assignmentRepository = assignmentRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public ReportTemplateDto resolveTemplate(UUID tenantId, UUID branchId, String moduleCode, String reportType) {
        String modCode = moduleCode != null ? moduleCode.trim().toUpperCase() : null;
        String repType = reportType != null ? reportType.trim().toUpperCase() : null;

        // 1. Intento 1: Asignación por sucursal específica
        if (branchId != null) {
            var branchAssignment = assignmentRepository
                .findByTenantIdAndBranchIdAndModuleCodeAndReportType(tenantId, branchId, modCode, repType);
            if (branchAssignment.isPresent() && branchAssignment.get().getTemplate().isActive()) {
                return toDto(branchAssignment.get().getTemplate());
            }
        }

        // 2. Intento 2: Asignación por defecto de empresa (branchId es NULL)
        var companyAssignment = assignmentRepository
            .findByTenantIdAndBranchIdIsNullAndModuleCodeAndReportType(tenantId, modCode, repType);
        if (companyAssignment.isPresent() && companyAssignment.get().getTemplate().isActive()) {
            return toDto(companyAssignment.get().getTemplate());
        }

        // 3. Intento 3: Preset de sistema activo para el reporte y módulo específico
        var systemPreset = templateRepository
            .findFirstByIsSystemPresetTrueAndModuleCodeAndReportTypeAndIsActiveTrueOrderByCodeAsc(modCode, repType);
        if (systemPreset.isPresent()) {
            return toDto(systemPreset.get());
        }

        // 4. Intento 4: Preset fallback de sistema para el módulo
        var moduleFallback = templateRepository
            .findFirstByIsSystemPresetTrueAndModuleCodeAndIsActiveTrueOrderByCodeAsc(modCode);
        if (moduleFallback.isPresent()) {
            return toDto(moduleFallback.get());
        }

        throw new EntityNotFoundException(
            "No se encontró ninguna plantilla configurada ni preset de sistema para el módulo "
                + modCode + " y tipo " + repType
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReportTemplateDto> getTemplates(UUID tenantId, String moduleCode, String reportType) {
        String mod = (moduleCode != null && !moduleCode.isBlank()) ? moduleCode.trim().toUpperCase() : null;
        String rep = (reportType != null && !reportType.isBlank()) ? reportType.trim().toUpperCase() : null;
        return templateRepository.findAvailableTemplates(tenantId, mod, rep)
            .stream()
            .map(this::toDto)
            .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ReportTemplateDto getTemplateById(UUID tenantId, UUID templateId) {
        ReportTemplateEntity entity = templateRepository.findById(templateId)
            .orElseThrow(() -> new EntityNotFoundException("Plantilla no encontrada con ID: " + templateId));

        if (!entity.isSystemPreset() && !Objects.equals(entity.getTenantId(), tenantId)) {
            throw new EntityNotFoundException("Plantilla no encontrada con ID: " + templateId);
        }

        return toDto(entity);
    }

    @Override
    public ReportTemplateDto createTemplate(UUID tenantId, CreateReportTemplateRequest request) {
        String cleanCode = request.code().trim().toUpperCase();
        if (templateRepository.existsByTenantIdAndCode(tenantId, cleanCode)) {
            throw new ResourceConflictException("Ya existe una plantilla con el código: " + cleanCode);
        }

        String sanitizedHtml = TemplateSanitizer.sanitizeHtml(request.htmlTemplate());
        String sanitizedCss = TemplateSanitizer.sanitizeCss(request.cssStyles());

        ReportTemplateEntity entity = new ReportTemplateEntity();
        entity.setTenantId(tenantId);
        entity.setCode(cleanCode);
        entity.setName(request.name().trim());
        entity.setModuleCode(request.moduleCode().trim().toUpperCase());
        entity.setReportType(request.reportType().trim().toUpperCase());
        entity.setPaperFormat(request.paperFormat());
        entity.setStylePreset(request.stylePreset());
        entity.setHtmlTemplate(sanitizedHtml);
        entity.setCssStyles(sanitizedCss);
        entity.setVisualConfig(trimOrNull(request.visualConfig()));
        entity.setSystemPreset(false);
        entity.setActive(true);

        ReportTemplateEntity saved = templateRepository.save(entity);
        return toDto(saved);
    }

    @Override
    public ReportTemplateDto updateTemplate(UUID tenantId, UUID templateId, UpdateReportTemplateRequest request) {
        ReportTemplateEntity entity = templateRepository.findById(templateId)
            .orElseThrow(() -> new EntityNotFoundException("Plantilla no encontrada con ID: " + templateId));

        if (entity.isSystemPreset() || entity.getTenantId() == null) {
            throw new BusinessRuleException("Los presets del sistema no pueden modificarse.");
        }

        if (!Objects.equals(entity.getTenantId(), tenantId)) {
            throw new EntityNotFoundException("Plantilla no encontrada con ID: " + templateId);
        }

        entity.setName(request.name().trim());
        entity.setPaperFormat(request.paperFormat());
        entity.setStylePreset(request.stylePreset());
        entity.setHtmlTemplate(TemplateSanitizer.sanitizeHtml(request.htmlTemplate()));
        entity.setCssStyles(TemplateSanitizer.sanitizeCss(request.cssStyles()));
        if (request.visualConfig() != null) {
            entity.setVisualConfig(trimOrNull(request.visualConfig()));
        }
        if (request.isActive() != null) {
            entity.setActive(request.isActive());
        }

        ReportTemplateEntity updated = templateRepository.save(entity);
        return toDto(updated);
    }

    @Override
    public void deleteTemplate(UUID tenantId, UUID templateId) {
        ReportTemplateEntity entity = templateRepository.findById(templateId)
            .orElseThrow(() -> new EntityNotFoundException("Plantilla no encontrada con ID: " + templateId));

        if (entity.isSystemPreset() || entity.getTenantId() == null) {
            throw new BusinessRuleException("Los presets del sistema no pueden eliminarse.");
        }

        if (!Objects.equals(entity.getTenantId(), tenantId)) {
            throw new EntityNotFoundException("Plantilla no encontrada con ID: " + templateId);
        }

        templateRepository.delete(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReportTemplateAssignmentDto> getAssignments(UUID tenantId, UUID branchId) {
        return assignmentRepository.findAssignments(tenantId, branchId)
            .stream()
            .map(this::toAssignmentDto)
            .toList();
    }

    @Override
    public ReportTemplateAssignmentDto setAssignment(UUID tenantId, SetTemplateAssignmentRequest request) {
        ReportTemplateEntity template = templateRepository.findById(request.templateId())
            .orElseThrow(() -> new EntityNotFoundException("Plantilla no encontrada con ID: " + request.templateId()));

        if (!template.isSystemPreset() && !Objects.equals(template.getTenantId(), tenantId)) {
            throw new EntityNotFoundException("Plantilla no encontrada con ID: " + request.templateId());
        }

        String modCode = request.moduleCode().trim().toUpperCase();
        String repType = request.reportType().trim().toUpperCase();

        ReportTemplateAssignmentEntity assignment;
        if (request.branchId() != null) {
            assignment = assignmentRepository
                .findByTenantIdAndBranchIdAndModuleCodeAndReportType(tenantId, request.branchId(), modCode, repType)
                .orElseGet(() -> {
                    ReportTemplateAssignmentEntity a = new ReportTemplateAssignmentEntity();
                    a.setTenantId(tenantId);
                    a.setBranchId(request.branchId());
                    a.setModuleCode(modCode);
                    a.setReportType(repType);
                    return a;
                });
        } else {
            assignment = assignmentRepository
                .findByTenantIdAndBranchIdIsNullAndModuleCodeAndReportType(tenantId, modCode, repType)
                .orElseGet(() -> {
                    ReportTemplateAssignmentEntity a = new ReportTemplateAssignmentEntity();
                    a.setTenantId(tenantId);
                    a.setBranchId(null);
                    a.setModuleCode(modCode);
                    a.setReportType(repType);
                    return a;
                });
        }

        assignment.setTemplate(template);
        assignment.setDefault(true);

        ReportTemplateAssignmentEntity saved = assignmentRepository.save(assignment);
        return toAssignmentDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReportDocumentDefinitionDto> getDocumentCatalog() {
        return ReportDocumentCatalog.all();
    }

    private String trimOrNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private ReportTemplateDto toDto(ReportTemplateEntity entity) {
        return new ReportTemplateDto(
            entity.getId(),
            entity.getTenantId(),
            entity.getCode(),
            entity.getName(),
            entity.getModuleCode(),
            entity.getReportType(),
            entity.getPaperFormat(),
            entity.getStylePreset(),
            entity.getHtmlTemplate(),
            entity.getCssStyles(),
            entity.getVisualConfig(),
            entity.isSystemPreset(),
            entity.isActive(),
            entity.getCreatedAt(),
            entity.getUpdatedAt(),
            entity.getVersion()
        );
    }

    private ReportTemplateAssignmentDto toAssignmentDto(ReportTemplateAssignmentEntity entity) {
        return new ReportTemplateAssignmentDto(
            entity.getId(),
            entity.getTenantId(),
            entity.getBranchId(),
            entity.getModuleCode(),
            entity.getReportType(),
            entity.getTemplate().getId(),
            entity.getTemplate().getCode(),
            entity.getTemplate().getName(),
            entity.getTemplate().getPaperFormat(),
            entity.isDefault(),
            entity.getUpdatedAt()
        );
    }
}
